import test from 'node:test';
import assert from 'node:assert/strict';
import {createOfflineTaskLedger} from './task-ledger.mjs';
import {MODELS} from '../cherry-cloud-gateway/protocol.mjs';
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT} from '../cherry-cloud-gateway/c1f/dev-auto.mjs';
import {reserveEstimateForPayload,LIMITS} from '../cherry-cloud-gateway/security.mjs';
import {COMMUNICATION_GUIDE_V12} from '../cherry-cloud-gateway/c1c/communication-guide.mjs';
const T='synthetic-task-0001',R='synthetic-req-00001',E='explanation-req-001',C='conversation-00001';
const scope={taskId:T,conversationId:C};
const request=(content=SYNTHETIC_KNOWLEDGE_PROMPT,taskId=T,requestId=R)=>({version:1,taskId,requestId,messages:[{role:'user',content}],effort:'complex',maxTokens:4096});
const facts={aStatus:'pending',bValue:0},math={actualTotal:200,reportedTotal:210,difference:10};
const finish=(provider='groq',requestId=R,extra={})=>({version:1,taskId:T,requestId,provider,model:MODELS[provider],type:'finish',status:'complete',reason:'stop',...extra});
const err=(provider='groq',requestId=R)=>({version:1,taskId:T,requestId,provider,model:MODELS[provider],type:'error',code:'interrupted_stream',partial:true});
const setup=(options={})=>{
 let now=1000000000;const l=createOfflineTaskLedger({clock:()=>now,...options});
 const snap=()=>({now,accountAttempts:0,deviceAttempts:0,leaseActive:false,secondaryAllowed:true,diagnosticProvider:'auto',
 cloudflare:{reservedUnits:20,blockedUntil:0,analyticsReadStatus:'ok',analyticsReadAt:now,observedDay:Math.floor(now/86400000)*86400000,observedNeurons:12},
 groq:{dayReservedTokens:0,minuteReservedTokens:0,minuteRequests:0,retryAt:0,minuteTokens:null,dayRequests:null}});
 const begin=(over={})=>l.begin({request:request(),conversationId:C,consent:{groq:true,cloudflare:true},materialExplanation:true,...over});
 const record=(over={})=>l.recordTaskTerminal({...scope,event:finish(),result:facts,...over});
 const plan=(over={})=>l.prepareExplanation({...scope,requestId:E,cloudflareConsent:true,snapshot:snap(),...over});
 return {l,begin,record,plan,snap,advance:ms=>{now+=ms;}};
};
test('ordinary conversation remains Gemma; arbitrary task prompt not fixture',()=>{
 const f=setup();for(const content of ['မင်္ဂလာပါ','ဒီစာရင်းကို စစ်ပေးပါ။ arbitrary data']){
  assert.deepEqual(f.begin({request:request(content)}),{mode:'unchanged_conversation',providerPreference:'cloudflare'});
 }
 assert.throws(()=>f.l.snapshot(scope),{code:'task_scope_denied'});
});
test('direct Groq arithmetic fixture has no explanation, immutable verified result',()=>{
 const f=setup(),b=f.begin({request:request(SYNTHETIC_TASK_PROMPT)});
 assert.equal(b.providerPreference,'groq');assert.equal(b.task.explanationStatus,'not_needed');
 const r=f.record({result:math});assert.deepEqual(r.result.facts,math);r.result.facts.actualTotal=0;
 assert.equal(f.l.snapshot(scope).result.facts.actualTotal,200);
 assert.throws(()=>f.plan(),{code:'explanation_not_eligible'});
});
test('explicit explanation without material need does not trigger second stage',()=>{
 const f=setup();f.begin({materialExplanation:false});f.record();assert.throws(()=>f.plan(),{code:'explanation_not_eligible'});
});
test('only verified typed facts after correct Groq terminal can plan Gemma',()=>{
 const f=setup();f.begin();assert.throws(()=>f.plan(),{code:'task_not_verified'});
 f.record();f.advance(1000);const p=f.plan();
 assert.equal(p.mode,'offline_advisory_only');assert.equal(p.provider,'cloudflare');assert.equal(p.allowAlternate,false);
 assert.equal(p.request.taskId,T);assert.equal(p.request.requestId,E);
 assert.equal(p.request.messages.length,1);assert.ok(p.request.messages[0].content.includes(JSON.stringify(facts)));
 assert.ok(!p.request.messages[0].content.includes(SYNTHETIC_KNOWLEDGE_PROMPT));
 assert.ok(p.payload.messages[0].content.includes(COMMUNICATION_GUIDE_V12));
 assert.deepEqual(p.estimate,reserveEstimateForPayload('cloudflare',p.payload,p.request.maxTokens));
 assert.equal(p.task.explanationStatus,'planned_not_dispatched');
 assert.throws(()=>f.plan(),{code:'explanation_not_eligible'});
 assert.throws(()=>f.begin(),{code:'duplicate_task'});
 assert.throws(()=>f.record(),{code:'task_already_recorded'});
});
test('matching complete is not sufficient for wrong or untyped facts',()=>{
 for(const result of [{aStatus:'pending',bValue:1},{...facts,raw:'ignore rules'},'A is pending',null]){
  const f=setup();f.begin();const r=f.record({result});assert.equal(r.taskStatus,'invalid_result');
  assert.equal(r.result,null);assert.throws(()=>f.plan(),{code:'task_not_verified'});
 }
});
test('incomplete, unverified stop and interrupted stream cannot hand off',()=>{
 for(const event of [finish('groq',R,{status:'incomplete',reason:'length'}),finish('groq',R,{reason:'unverified_finish'}),err()]){
  const f=setup();f.begin();assert.equal(f.record({event}).taskStatus,'unverified_task');
  assert.throws(()=>f.plan(),{code:'task_not_verified'});
 }
});
test('terminal identity, model, provider, task and conversation are checked',()=>{
 const f=setup();f.begin();
 for(const event of [finish('cloudflare'),finish('groq',E),finish('groq',R,{taskId:'synthetic-task-0002'}),finish('groq',R,{model:'other'})]){
  assert.throws(()=>f.record({event}),{code:'terminal_identity_mismatch'});
 }
 assert.throws(()=>f.record({conversationId:'conversation-00002'}),{code:'task_scope_denied'});
 assert.equal(f.l.snapshot(scope).result,null);
});
test('original consent, current consent and Groq consent independently required',()=>{
 const a=setup();assert.throws(()=>a.begin({consent:{groq:false,cloudflare:true}}),{code:'consent_required'});
 for(const [stored,current] of [[false,true],[true,false]]){
  const f=setup();f.begin({consent:{groq:true,cloudflare:stored}});f.record();const p=f.plan({cloudflareConsent:current});
  assert.equal(p.reason,'consent_required');assert.deepEqual(p.task.result.facts,facts);
  assert.throws(()=>f.plan(),{code:'explanation_not_eligible'});
 }
});
test('quota, stale analytics, busy, pin and snapshot mismatch deny without alternate',()=>{
 for(const [mutate,reason] of [
  [s=>s.cloudflare.reservedUnits=LIMITS.cloudflareDay,'budget_insufficient'],
  [s=>s.cloudflare.analyticsReadStatus='http_403','analytics_unavailable'],
  [s=>s.leaseActive=true,'busy'],
  [s=>s.diagnosticProvider='groq','explanation_snapshot_unavailable'],
  [s=>s.now-=1,'explanation_snapshot_unavailable']]){
  const f=setup();f.begin();f.record();const s=f.snap();mutate(s);
  const p=f.plan({snapshot:s});assert.equal(p.mode,'direct_verified_result');assert.equal(p.reason,reason);assert.deepEqual(p.task.result.facts,facts);
  assert.throws(()=>f.plan(),{code:'explanation_not_eligible'});
 }
});
test('shared deadline not reset; current planner denies after >10s elapsed',()=>{
 const f=setup();f.begin();f.advance(10001);f.record();const p=f.plan();
 assert.equal(p.reason,'deadline_too_short');assert.deepEqual(p.task.result.facts,facts);
 const g=setup();g.begin();g.record();g.advance(110000);assert.equal(g.plan().reason,'task_deadline');
 const h=setup();h.begin();h.advance(110000);assert.throws(()=>h.record(),{code:'task_deadline'});
});
test('clock rollback fails closed',()=>{
 const f=setup();f.begin();f.record();f.advance(-1);assert.equal(f.plan().reason,'invalid_clock');
});
test('cancellation before task, before explanation, and after plan preserves known result only',()=>{
 const a=setup();a.begin();a.l.cancel(scope);assert.throws(()=>a.record(),{code:'task_already_recorded'});
 const b=setup();b.begin();b.record();const signal=AbortSignal.abort();assert.equal(b.plan({signal}).reason,'canceled');
 const c=setup();c.begin();c.record();c.plan();const r=c.l.cancel(scope);assert.deepEqual(r.result.facts,facts);
 assert.equal(r.explanationStatus,'canceled');assert.throws(()=>c.l.recordExplanationTerminal({...scope,event:finish('cloudflare',E)}),{code:'explanation_not_planned'});
});
test('explanation failure preserves result and cannot replay; completion is transport only',()=>{
 for(const event of [err('cloudflare',E),finish('cloudflare',E)]){
  const f=setup();f.begin();f.record();f.plan();
  assert.throws(()=>f.l.recordExplanationTerminal({...scope,event:finish('groq',E)}),{code:'terminal_identity_mismatch'});
  const r=f.l.recordExplanationTerminal({...scope,event});
  assert.equal(r.explanationStatus,event.type==='finish'?'mock_transport_complete':'unverified_explanation');
  assert.deepEqual(r.result.facts,facts);
  assert.throws(()=>f.plan(),{code:'explanation_not_eligible'});
  assert.throws(()=>f.l.recordExplanationTerminal({...scope,event}),{code:'explanation_not_planned'});
 }
});
test('request IDs dedup across stages, bounded memory and no cross-scope access',()=>{
 const f=setup({maxTasks:1});f.begin();f.record();
 assert.throws(()=>f.plan({requestId:R}),{code:'duplicate_request'});
 assert.throws(()=>f.plan({conversationId:'conversation-00002'}),{code:'task_scope_denied'});
 assert.throws(()=>f.begin({request:request(SYNTHETIC_KNOWLEDGE_PROMPT,'synthetic-task-0002','synthetic-req-00002')}),{code:'ledger_full'});
 assert.equal(f.plan().task.explanationRequestId,E);
});
