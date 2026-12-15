import test from 'node:test';
import assert from 'node:assert/strict';
import {SecurityGate,durableAtomic,randomSecret,LIMITS,reserveEstimateForPayload} from '../security.mjs';
import {MODELS} from '../protocol.mjs';
import {createHandler} from '../gateway.mjs';
import {CherryGatewayState} from '../gateway.c1g-dev.mjs';
import {planStructuredTaskEnvelope} from '../c1c/quality-envelope.mjs';
import {structuredTaskFixture} from './structured-task.mjs';
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT} from './task-fixtures.mjs';
const T='runtime-task-000001',R='runtime-req-0000001',E='runtime-exp-0000001';
const request=content=>({version:1,taskId:T,requestId:R,messages:[{role:'user',content}],maxTokens:4096,effort:'complex'});
const consent={version:1,cloudflare:true,groq:true,scope:'synthetic-development-only'};
function storage(){
 const values=new Map();
 return {kv:{get:k=>structuredClone(values.get(k)),put:(k,v)=>values.set(k,structuredClone(v))},
  transactionSync:fn=>fn()};
}
async function setup(){
 const db=storage(),clock=()=>1000000000,gate=new SecurityGate(durableAtomic(db),clock);
 const d=await gate.enroll(await gate.issuePairing(true));
 return {db,clock,gate,d};
}
const send=(handle,d,r=request(SYNTHETIC_KNOWLEDGE_PROMPT),c=consent,extra={})=>handle(new Request('https://dev.example/v1/structured-task',{
 method:'POST',headers:{'Content-Type':'application/json',Authorization:'Bearer '+d.credential,'X-Cherry-Device':d.deviceId},
 body:JSON.stringify({request:r,consent:c,...extra})}));
test('guarded structured route rejects disabled, invalid auth, missing consent, arbitrary fixture and extra client controls',async()=>{
 const f=await setup();let calls=0;
 const make=structuredTask=>createHandler({gate:f.gate,enabled:true,ownerSecret:randomSecret(),open:()=>{throw Error('unexpected provider');},structuredTask,resolveStructuredFixture:structuredTaskFixture});
 const off=make(null),on=make(async()=>{calls++;return {status:'injected'};});
 assert.equal((await send(off,f.d)).status,503);
 assert.equal((await send(on,{...f.d,credential:randomSecret()})).status,401);
 assert.equal((await send(on,f.d,request(SYNTHETIC_KNOWLEDGE_PROMPT),{...consent,groq:false})).status,403);
 assert.equal((await send(on,f.d,request('arbitrary data'))).status,400);
 assert.equal((await send(on,f.d,request(SYNTHETIC_KNOWLEDGE_PROMPT),consent,{materialExplanation:false})).status,400);
 assert.equal(calls,0);
 assert.equal((await send(on,f.d)).status,200);assert.equal(calls,1);
});
test('durable claim rejects same task or request after reconstruction and binds exact synthetic fixture',async()=>{
 const f=await setup(),r=request(SYNTHETIC_TASK_PROMPT),{deviceId,credential}=f.d;
 await assert.rejects(()=>f.gate.claimStructuredTask(deviceId,credential,r,'pendingZero',E),{code:'invalid_request'});
 const claim=await f.gate.claimStructuredTask(deviceId,credential,r,'arithmetic',E);
 assert.equal(typeof claim,'string');
 const recreated=new SecurityGate(durableAtomic(f.db),f.clock);
 await assert.rejects(()=>recreated.claimStructuredTask(deviceId,credential,{...r,requestId:'runtime-req-0000002'},'arithmetic',E),{code:'duplicate_request'});
 assert.equal(f.db.kv.get('security-v1').structuredTasks.length,1);
});
test('durable dispatch binds current lease, device and request, stores only bounded verified facts and receipt',async()=>{
 const f=await setup(),r=request(SYNTHETIC_TASK_PROMPT),{deviceId,credential}=f.d;
 const claim=await f.gate.claimStructuredTask(deviceId,credential,r,'arithmetic',E);
 const snap=await f.gate.admissionSnapshot(deviceId,credential);
 // Existing isolated diagnostic floor, not available through the runtime route.
 const plan=planStructuredTaskEnvelope(r,snap,{minimumCompletionTokens:512,timing:{remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000},requestConsent:true,communicationRevision:'v1.2'});
 const lease=await f.gate.beginStructuredTask(deviceId,credential,plan,true);
 await assert.rejects(()=>f.gate.markStructuredDispatch(deviceId,credential,claim,randomSecret(),'groq'),{code:'stale_lease'});
 await f.gate.markStructuredDispatch(deviceId,credential,claim,lease.leaseId,'groq');
 await assert.rejects(()=>f.gate.markStructuredDispatch(deviceId,credential,claim,lease.leaseId,'groq'),{code:'duplicate_request'});
 const usage={inputTokens:55,outputTokens:19},done=await f.gate.finish(lease.leaseId,'groq',usage,'complete');
 const receipt={taskId:T,requestId:R,provider:'groq',status:'complete',reservation:{units:lease.estimatedUnits},reconciledLocal:{units:done.chargedUnits},providerTokens:usage,raw:'never persist'};
 const facts={actualTotal:200,reportedTotal:210,difference:10};
 await assert.rejects(async()=>f.gate.saveStructuredOutcome(deviceId,claim,{status:'verified',facts:{...facts,difference:9},receipts:[receipt]}),{code:'invalid_result'});
 await f.gate.saveStructuredOutcome(deviceId,claim,{status:'verified',facts,receipts:[receipt]});
 const recreated=new SecurityGate(durableAtomic(f.db),f.clock);
 await recreated.saveStructuredOutcome(deviceId,claim,{status:'direct_verified_result',facts,receipts:[receipt]});
 const stored=f.db.kv.get('security-v1').structuredTasks[0];
 assert.deepEqual(stored.facts,facts);assert.equal(stored.status,'direct_verified_result');
 assert.equal(stored.receipts[0].input,55);assert.equal(stored.receipts[0].output,19);
 const json=JSON.stringify(stored);assert.ok(!json.includes('never persist'));assert.ok(!json.includes(SYNTHETIC_TASK_PROMPT));assert.ok(!json.includes(credential));
 await assert.rejects(async()=>recreated.saveStructuredOutcome(deviceId,claim,{status:'direct_verified_result',facts,receipts:[receipt]}),{code:'duplicate_request'});
});
test('revoked device cannot mark structured provider dispatch',async()=>{
 const f=await setup(),r=request(SYNTHETIC_TASK_PROMPT),{deviceId,credential}=f.d;
 const claim=await f.gate.claimStructuredTask(deviceId,credential,r,'arithmetic',E);
 const plan=planStructuredTaskEnvelope(r,await f.gate.admissionSnapshot(deviceId,credential),{minimumCompletionTokens:512,timing:{remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000},requestConsent:true,communicationRevision:'v1.2'});
 const lease=await f.gate.beginStructuredTask(deviceId,credential,plan,true);
 await f.gate.revoke(deviceId);
 await assert.rejects(()=>f.gate.markStructuredDispatch(deviceId,credential,claim,lease.leaseId,'groq'),{code:'unauthorized'});
 assert.equal(f.db.kv.get('security-v1').structuredTasks[0].stages.length,0);
});
test('actual Dev entry defaults off; explicitly enabled candidate denies unaffordable knowledge request without provider spend and blocks replay',async()=>{
 const db=storage(),gate=new SecurityGate(durableAtomic(db)),d=await gate.enroll(await gate.issuePairing(true));
 const env={DEV_GATEWAY_ENABLED:'true',FREE_ACCOUNTS_CONFIRMED:'true',C1G_AUTO_CHAT_ENABLED:'true',
 CHERRY_COMMUNICATION_V11_ENABLED:'true',CHERRY_COMMUNICATION_V12_ENABLED:'true',GROQ_API_KEY:'synthetic-secret-only',
 OWNER_ADMIN_SECRET:'synthetic-owner-secret-only',AI:{run:()=>{throw Error('unexpected AI binding');}}};
 let fetches=0;const original=globalThis.fetch;globalThis.fetch=async()=>{fetches++;throw Error('unexpected network');};
 try{
  const off=new CherryGatewayState({storage:db},env);
  assert.equal((await send(r=>off.fetch(r),d)).status,503);
  await gate.change((s,now)=>{s.attempts.push({at:now,device:d.deviceId,provider:'groq',units:LIMITS.groqMinute,leaseId:'prior-reservation',finishedAt:now});});
  const onEnv={...env,CHERRY_STRUCTURED_TASK_ENABLED:'true'},on=new CherryGatewayState({storage:db},onEnv);
  const res=await send(r=>on.fetch(r),d),out=await res.json();
  assert.equal(res.status,200,JSON.stringify(out));assert.equal(out.status,'task_unverified');assert.equal(out.reason,'budget_insufficient');assert.equal(fetches,0);
  assert.equal(db.kv.get('security-v1').attempts.length,1);
  assert.equal(db.kv.get('security-v1').structuredTasks[0].status,'task_unverified');
  const recreated=new CherryGatewayState({storage:db},onEnv),again=await (await send(r=>recreated.fetch(r),d)).json();
  assert.equal(again.reason,'duplicate_request');assert.equal(fetches,0);
 }finally{globalThis.fetch=original;}
});


test('guarded actual Dev handler retains adaptive floor and independently admits material explanation after 40s',async t=>{
 let now=1000000000;
 t.mock.method(Date,'now',()=>now);
 const db=storage(),gate=new SecurityGate(durableAtomic(db)),d=await gate.enroll(await gate.issuePairing(true));
 const calls=[],payloads=[];
 const env={DEV_GATEWAY_ENABLED:'true',FREE_ACCOUNTS_CONFIRMED:'true',C1G_AUTO_CHAT_ENABLED:'true',
  CHERRY_COMMUNICATION_V11_ENABLED:'true',CHERRY_COMMUNICATION_V12_ENABLED:'true',CHERRY_STRUCTURED_TASK_ENABLED:'true',
  GROQ_API_KEY:'synthetic-secret-only',OWNER_ADMIN_SECRET:'synthetic-owner-secret-only',
  CF_ANALYTICS_ACCOUNT_ID:'a'.repeat(32),CF_ANALYTICS_READ_TOKEN:'synthetic-analytics-only',
  AI:{run:async(model,payload)=>{
   assert.equal(model,MODELS.cloudflare);calls.push('cloudflare');
   payloads.push(payload);now+=35000;
   const enc=new TextEncoder(),chunks=[{choices:[{index:0,delta:{content:'Synthetic explanation.'},finish_reason:null}]},
     {choices:[{index:0,delta:{},finish_reason:'stop'}],usage:{prompt_tokens:50,completion_tokens:30}}];
   return new ReadableStream({start(c){for(const chunk of chunks)c.enqueue(enc.encode('data: '+JSON.stringify(chunk)+'\n\n'));c.enqueue(enc.encode('data: [DONE]\n\n'));c.close();}});
  }}};
 t.mock.method(globalThis,'fetch',async(url,init)=>{
  if(url==='https://api.groq.com/openai/v1/chat/completions'){
   calls.push('groq');payloads.push(JSON.parse(init.body));now+=40000;
   return new Response(JSON.stringify({id:'fixture-completion',object:'chat.completion',model:MODELS.groq,
    choices:[{index:0,message:{role:'assistant',content:'{"aStatus":"pending","bValue":0}'},finish_reason:'stop'}],
    usage:{prompt_tokens:50,completion_tokens:30,total_tokens:80}}),{headers:{'content-type':'application/json'}});
  }
  assert.equal(url,'https://api.cloudflare.com/client/v4/graphql');calls.push('analytics');
  return Response.json({data:{viewer:{accounts:[{aiInferenceAdaptiveGroups:[{sum:{totalNeurons:12}}]}]}}});
 });
 const on=new CherryGatewayState({storage:db},env),res=await send(r=>on.fetch(r),d),out=await res.json();
 assert.equal(res.status,200,JSON.stringify(out));assert.equal(out.status,'verified_result_with_explanation',JSON.stringify(out));
 assert.deepEqual(out.result.facts,{aStatus:'pending',bValue:0});assert.equal(out.explanationAuthoritative,false);
 assert.deepEqual(calls,['groq','analytics','cloudflare']);
 assert.ok(payloads[0].max_completion_tokens>=2048&&payloads[0].max_completion_tokens<=4096);
 assert.equal(payloads[0].reasoning_effort,'medium');
 assert.equal(payloads[0].stream,false);
 assert.ok(payloads[0].messages[0].content.includes('structured task stage'));
 assert.ok(payloads[0].messages[0].content.includes('Skill: verified-results (v0.1.2)'));
 assert.ok(payloads[1].messages[0].content.includes('Skill: response-reasoning (v0.1.2)'));
 const state=db.kv.get('security-v1');
 assert.equal(state.attempts[0].units,reserveEstimateForPayload('groq',payloads[0],payloads[0].max_completion_tokens).units);
 assert.ok(state.attempts[0].units<=LIMITS.groqMinute);
 assert.deepEqual(state.attempts.map(x=>x.provider),['groq','cloudflare']);
 assert.equal(state.lease,null);assert.equal(state.structuredTasks[0].status,'verified_result_with_explanation');
 assert.equal(now,1000075000);
});
