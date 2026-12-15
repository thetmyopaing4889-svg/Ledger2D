import test from 'node:test';
import assert from 'node:assert/strict';
import {createSyntheticCoordinator} from './stage-coordinator.mjs';
import {SecurityGate} from '../cherry-cloud-gateway/security.mjs';
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT} from '../cherry-cloud-gateway/c1f/dev-auto.mjs';
const T='coordinator-task-001',R='coordinator-req-0001',E='coordinator-exp-0001',C='coordinator-chat-001';
const facts={aStatus:'pending',bValue:0},arithmetic={actualTotal:200,reportedTotal:210,difference:10};
const request=content=>({version:1,requestId:R,taskId:T,messages:[{role:'user',content}],effort:'complex',maxTokens:4096});
function* sse(text,{done=true,finish='stop'}={}){
 const enc=new TextEncoder();
 for(const obj of [{choices:[{index:0,delta:{content:text},finish_reason:null}]},{choices:[{index:0,delta:{},finish_reason:finish}],usage:{prompt_tokens:50,completion_tokens:30}}])
  yield enc.encode('data: '+JSON.stringify(obj)+'\n\n');
 if(done)yield enc.encode('data: [DONE]\n\n');
}
async function fixture(options={}){
 let state,now=1000000000;const calls=[];
 const gate=new SecurityGate(cb=>{const r=cb(structuredClone(state));state=structuredClone(r.state);return r.value;},()=>now);
 const d=await gate.enroll(await gate.issuePairing(true,options.pin??'auto'));
 const consent={groq:true,cloudflare:true};
 const coordinator=createSyntheticCoordinator({gate,deviceId:d.deviceId,credential:d.credential,clock:()=>now,
  readConsent:p=>options.consent?options.consent(p,state,consent):consent[p],
  readAnalytics:async()=>options.analytics??{neurons:12},
  openFixture:async o=>{
   calls.push(o.provider);
   if(options.open)return options.open(o,{advance:ms=>now+=ms,consent,state:()=>state});
   if(o.provider==='groq'){now+=40000;return sse(JSON.stringify(options.facts??facts));}
   return sse('Synthetic explanation only.');
  }});
 const run=(over={})=>coordinator.run({request:request(SYNTHETIC_KNOWLEDGE_PROMPT),conversationId:C,explanationRequestId:E,materialExplanation:true,...over});
 return {run,calls,state:()=>structuredClone(state),consent};
}
test('trusted coordinator normalizes two mock streams and settles two actual isolated reservations',async()=>{
 const f=await fixture(),r=await f.run();
 assert.equal(r.status,'verified_result_with_mock_explanation');assert.deepEqual(r.result.facts,facts);
 assert.deepEqual(f.calls,['groq','cloudflare']);assert.equal(f.state().lease,null);assert.equal(f.state().attempts.length,2);
 assert.deepEqual(r.receipts.map(x=>[x.stage,x.provider,x.requestId,x.status]),[['task','groq',R,'complete'],['explanation','cloudflare',E,'complete']]);
 assert.ok(r.receipts.every(x=>x.taskId===T&&x.reconciledLocal.units>=x.reservation.units));
 assert.deepEqual(r.receipts.map(x=>x.reservation.unit),['token_estimate','neuron_estimate']);
 assert.deepEqual(r.receipts[0].providerTokens,{inputTokens:50,outputTokens:30});assert.equal(r.explanationAuthoritative,false);
 await assert.rejects(()=>f.run(),{code:'duplicate_task'});
});
test('direct arithmetic result never opens Gemma even when material explanation requested',async()=>{
 const f=await fixture({facts:arithmetic}),r=await f.run({request:request(SYNTHETIC_TASK_PROMPT)});
 assert.equal(r.status,'direct_verified_result');assert.deepEqual(r.result.facts,arithmetic);assert.deepEqual(f.calls,['groq']);
});
test('optional explanation without material need remains single call',async()=>{
 const f=await fixture(),r=await f.run({materialExplanation:false});
 assert.equal(r.status,'direct_verified_result');assert.deepEqual(f.calls,['groq']);
});
test('strict synthetic result validation rejects prose, wrong values, duplicate and extra keys',async()=>{
 for(const text of ['pending is not zero','{"aStatus":"pending","bValue":1}','{"aStatus":"pending","bValue":0,"bValue":0}','{"aStatus":"pending","bValue":0,"extra":true}']){
  const f=await fixture({open:()=>sse(text)}),r=await f.run();
  assert.equal(r.status,'task_unverified');assert.equal(r.result,null);assert.deepEqual(f.calls,['groq']);assert.equal(f.state().lease,null);
 }
});
test('interrupted mock stream retains uncertain lease and blocks explanation',async()=>{
 const f=await fixture({open:()=>sse(JSON.stringify(facts),{done:false})}),r=await f.run();
 assert.equal(r.status,'task_unverified');assert.equal(r.receipts[0].status,'unknown_terminal');assert.ok(f.state().lease);assert.deepEqual(f.calls,['groq']);
});
test('incomplete terminal cannot verify task or call Gemma',async()=>{
 const f=await fixture({open:()=>sse(JSON.stringify(facts),{finish:'length'})}),r=await f.run();
 assert.equal(r.status,'task_unverified');assert.equal(r.receipts[0].status,'incomplete');assert.equal(f.state().lease,null);assert.deepEqual(f.calls,['groq']);
});
test('owner pin cannot silently select another provider for a task',async()=>{
 const f=await fixture({pin:'cloudflare'}),r=await f.run();
 assert.equal(r.status,'task_unverified');assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);
});
test('revoked explanation consent retains original result; no second charge',async()=>{
 const f=await fixture({open:(o,x)=>{x.consent.cloudflare=false;return sse(JSON.stringify(facts));}}),r=await f.run();
 assert.equal(r.status,'direct_verified_result');assert.equal(r.reason,'consent_required');assert.deepEqual(r.result.facts,facts);
 assert.equal(f.state().attempts.length,1);assert.deepEqual(f.calls,['groq']);
});
test('consent rechecked after second admission; no stream opened, conservative reservation retained',async()=>{
 const f=await fixture({consent:(p,s)=>!(p==='cloudflare'&&s?.lease?.provider==='cloudflare')}),r=await f.run();
 assert.equal(r.status,'direct_verified_result');assert.equal(r.reason,'consent_required');assert.deepEqual(f.calls,['groq']);
 assert.equal(r.receipts[1].status,'not_opened');assert.ok(r.receipts[1].reconciledLocal.units>=r.receipts[1].reservation.units);
 assert.equal(f.state().lease,null);assert.equal(f.state().attempts.length,2);
});
test('late first-stage stream is uncertain, never grants handoff',async()=>{
 const f=await fixture({open:(o,x)=>{x.advance(110000);return sse(JSON.stringify(facts));}}),r=await f.run();
 assert.equal(r.status,'task_unverified');assert.equal(r.reason,'task_deadline');assert.ok(f.state().lease);assert.deepEqual(f.calls,['groq']);
});
test('unavailable analytics denies explanation without additional reservation',async()=>{
 const f=await fixture({analytics:{status:'http_403'}}),r=await f.run();
 assert.equal(r.status,'direct_verified_result');assert.equal(r.reason,'analytics_unavailable');assert.equal(f.state().attempts.length,1);
});
test('explanation interruption never removes verified result or reruns Groq',async()=>{
 const f=await fixture({open:o=>o.provider==='groq'?sse(JSON.stringify(facts)):sse('partial',{done:false})}),r=await f.run();
 assert.equal(r.status,'direct_verified_result');assert.deepEqual(r.result.facts,facts);assert.equal(r.explanationText,null);
 assert.deepEqual(f.calls,['groq','cloudflare']);assert.equal(r.receipts[1].status,'unknown_terminal');assert.ok(f.state().lease);
});
test('cancel before any stage does not reserve or open',async()=>{
 const f=await fixture(),r=await f.run({signal:AbortSignal.abort()});
 assert.equal(r.reason,'canceled');assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);
});
test('ordinary conversation remains outside this synthetic seam',async()=>{
 const f=await fixture(),r=await f.run({request:request('မင်္ဂလာပါ')});
 assert.equal(r.status,'outside_fixture');assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);
});
