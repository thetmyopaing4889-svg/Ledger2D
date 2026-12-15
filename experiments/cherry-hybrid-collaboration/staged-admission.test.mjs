import test from 'node:test';
import assert from 'node:assert/strict';
import {createOfflineTaskLedger} from './task-ledger.mjs';
import {SecurityGate,LIMITS,LEASE_MS,reserveEstimateForPayload} from '../cherry-cloud-gateway/security.mjs';
import {planQualityEnvelope} from '../cherry-cloud-gateway/c1c/quality-envelope.mjs';
import {SYNTHETIC_KNOWLEDGE_PROMPT,SYNTHETIC_TASK_PROMPT} from '../cherry-cloud-gateway/c1f/dev-auto.mjs';
import {MODELS} from '../cherry-cloud-gateway/protocol.mjs';
const T='staged-task-000001',R='staged-request-001',E='staged-explain-001',C='staged-conversation-001';
const scope={taskId:T,conversationId:C},facts={aStatus:'pending',bValue:0};
const request=(content=SYNTHETIC_KNOWLEDGE_PROMPT)=>({version:1,taskId:T,requestId:R,messages:[{role:'user',content}],effort:'complex',maxTokens:4096});
const finish=(provider,requestId)=>({version:1,taskId:T,requestId,provider,model:MODELS[provider],type:'finish',status:'complete',reason:'stop'});
const timing={remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:LEASE_MS};
async function fixture(content=SYNTHETIC_KNOWLEDGE_PROMPT){
 let now=1000000000,state;
 const gate=new SecurityGate(cb=>{const r=cb(structuredClone(state));state=structuredClone(r.state);return r.value;},()=>now);
 const d=await gate.enroll(await gate.issuePairing(true,'auto'));
 const l=createOfflineTaskLedger({clock:()=>now,timingPolicy:'staged-candidate'});
 const task=l.begin({request:request(content),conversationId:C,consent:{groq:true,cloudflare:true},materialExplanation:true}).task;
 const fresh=async()=>gate.refreshCloudflareUsage(d.deviceId,d.credential,{requestId:E},async()=>({neurons:12}));
 const snap=async()=>gate.admissionSnapshot(d.deviceId,d.credential);
 const begin=async()=>{
  const p=planQualityEnvelope(request(content),await snap(),{minimumCompletionTokens:2048,timing,preferredProvider:'groq',allowAlternate:false,requestConsent:true,communicationRevision:'v1.2'});
  const lease=await gate.begin(d.deviceId,d.credential,p.request,true,p.payloads,{preferredProvider:'groq',allowAlternate:false},true);
  assert.equal(lease.provider,'groq');assert.equal(lease.fallbackProvider,null);
  assert.equal(lease.estimatedUnits,p.meta.estimated.groq.units);
  return lease;
 };
 const record=()=>l.recordTaskTerminal({...scope,event:finish('groq',R),result:facts});
 const plan=async()=>l.prepareExplanation({...scope,requestId:E,cloudflareConsent:true,snapshot:await snap()});
 const admit=p=>gate.begin(d.deviceId,d.credential,p.request,false,p.preparedPayloads,{preferredProvider:'cloudflare',allowAlternate:false},true);
 return {gate,d,l,task,begin,record,plan,admit,fresh,snap,advance:ms=>{now+=ms;},state:()=>structuredClone(state)};
}
test('staged candidate two independent atomic reservations after a 40s task, same task distinct requests',async()=>{
 const f=await fixture(),a=await f.begin();
 f.advance(40000);await f.gate.finish(a.leaseId,'groq',{inputTokens:50,outputTokens:30},'complete');f.record();
 await f.fresh();const p=await f.plan();assert.equal(p.mode,'offline_advisory_only');
 assert.equal(p.task.deadline-f.task.createdAt,220000);assert.equal(p.task.explanationDeadline-f.task.createdAt,150000);
 assert.equal(p.request.taskId,T);assert.equal(p.request.requestId,E);
 const b=await f.admit(p);assert.equal(b.provider,'cloudflare');assert.equal(b.fallbackProvider,null);
 assert.equal(b.estimatedUnits,reserveEstimateForPayload('cloudflare',p.payload,p.request.maxTokens).units);
 assert.notEqual(a.leaseId,b.leaseId);assert.equal(f.state().attempts.length,2);
 assert.deepEqual(f.state().attempts.map(x=>x.provider),['groq','cloudflare']);
 await f.gate.finish(b.leaseId,'cloudflare',{inputTokens:50,outputTokens:30},'complete');
 const r=f.l.recordExplanationTerminal({...scope,event:finish('cloudflare',E)});
 assert.equal(r.explanationStatus,'mock_transport_complete');assert.deepEqual(r.result.facts,facts);
 await assert.rejects(()=>f.admit(p),{code:'duplicate_request'});
 assert.equal(f.state().attempts.length,2);
});
test('busy first lease denies second stage even if mock typed terminal supplied',async()=>{
 const f=await fixture();await f.fresh();await f.begin();f.record();
 await assert.rejects(()=>f.fresh(),{code:'busy'});
 const p=await f.plan();assert.equal(p.reason,'busy');assert.deepEqual(p.task.result.facts,facts);
 assert.equal(f.state().attempts.length,1);
});
test('stage one cannot use extended outer budget',async()=>{
 const f=await fixture();f.advance(110000);assert.throws(()=>f.record(),{code:'task_deadline'});
});
test('direct result has unchanged single-window deadline even with staged candidate',async()=>{
 const f=await fixture(SYNTHETIC_TASK_PROMPT);
 assert.equal(f.task.deadline-f.task.createdAt,110000);assert.equal(f.task.explanationStatus,'not_needed');
});
test('second stage window is bounded; late terminal cannot overwrite verified result',async()=>{
 const f=await fixture();const a=await f.begin();f.advance(100000);await f.gate.finish(a.leaseId,'groq',null,'complete');f.record();
 await f.fresh();const p=await f.plan();assert.equal(p.mode,'offline_advisory_only');
 assert.equal(p.task.explanationDeadline-f.task.createdAt,210000);
 f.advance(110000);assert.throws(()=>f.l.recordExplanationTerminal({...scope,event:finish('cloudflare',E)}),{code:'task_deadline'});
 assert.deepEqual(f.l.snapshot(scope).result.facts,facts);
});
test('atomic admission rechecks busy state after advisory plan; no additional charge',async()=>{
 const f=await fixture();const a=await f.begin();f.advance(40000);await f.gate.finish(a.leaseId,'groq',null,'complete');f.record();
 await f.fresh();const p=await f.plan();assert.equal(p.mode,'offline_advisory_only');
 const other={...request(),requestId:'different-request-01',maxTokens:64};
 const lease=await f.gate.begin(f.d.deviceId,f.d.credential,other,false,null,{preferredProvider:'cloudflare',allowAlternate:false},true);
 const count=f.state().attempts.length;await assert.rejects(()=>f.admit(p),{code:'busy'});
 assert.equal(f.state().attempts.length,count);await f.gate.finish(lease.leaseId,'cloudflare',null,'complete');
 assert.deepEqual(f.l.snapshot(scope).result.facts,facts);
});
test('stale analytics after task blocks planning without second reservation',async()=>{
 const f=await fixture();const a=await f.begin();f.advance(40000);await f.gate.finish(a.leaseId,'groq',null,'complete');f.record();
 const p=await f.plan();assert.equal(p.reason,'analytics_unavailable');assert.equal(f.state().attempts.length,1);
});
