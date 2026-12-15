import test from 'node:test';
import assert from 'node:assert/strict';
import {SecurityGate,durableAtomic,randomSecret} from '../security.mjs';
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
  const onEnv={...env,CHERRY_STRUCTURED_TASK_ENABLED:'true'},on=new CherryGatewayState({storage:db},onEnv);
  const res=await send(r=>on.fetch(r),d),out=await res.json();
  assert.equal(res.status,200,JSON.stringify(out));assert.equal(out.status,'task_unverified');assert.equal(out.reason,'budget_insufficient');assert.equal(fetches,0);
  assert.equal(db.kv.get('security-v1').attempts.length,0);
  assert.equal(db.kv.get('security-v1').structuredTasks[0].status,'task_unverified');
  const recreated=new CherryGatewayState({storage:db},onEnv),again=await (await send(r=>recreated.fetch(r),d)).json();
  assert.equal(again.reason,'duplicate_request');assert.equal(fetches,0);
 }finally{globalThis.fetch=original;}
});
