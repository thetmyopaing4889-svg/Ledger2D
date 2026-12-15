import test from 'node:test';
import assert from 'node:assert/strict';
import {createStructuredSyntheticCoordinator} from './structured-coordinator.mjs';
import {SecurityGate} from '../cherry-cloud-gateway/security.mjs';
import {MODELS} from '../cherry-cloud-gateway/protocol.mjs';
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT} from '../cherry-cloud-gateway/c1f/dev-auto.mjs';
const T='structured-task-0001',R='structured-req-0001',E='structured-exp-0001',C='structured-chat-001';
const facts={aStatus:'pending',bValue:0},arithmetic={actualTotal:200,reportedTotal:210,difference:10};
const request=content=>({version:1,requestId:R,taskId:T,messages:[{role:'user',content}],effort:'complex',maxTokens:4096});
const response=(value=facts)=>new Response(JSON.stringify({id:'fixture-completion',object:'chat.completion',model:MODELS.groq,
 choices:[{index:0,message:{role:'assistant',content:JSON.stringify(value)},finish_reason:'stop'}],
 usage:{prompt_tokens:50,completion_tokens:30,total_tokens:80}}),{headers:{'content-type':'application/json',
 'x-ratelimit-limit-tokens':'8000','x-ratelimit-remaining-tokens':'7000','x-ratelimit-reset-tokens':'10s'}});
function* sse(done=true){
 const enc=new TextEncoder();
 for(const obj of [{choices:[{index:0,delta:{content:'Synthetic explanation only.'},finish_reason:null}]},{choices:[{index:0,delta:{},finish_reason:'stop'}],usage:{prompt_tokens:50,completion_tokens:30}}])
  yield enc.encode('data: '+JSON.stringify(obj)+'\n\n');
 if(done)yield enc.encode('data: [DONE]\n\n');
}
async function fixture(options={}){
 let state,now=1000000000;const calls=[],payloads=[],consent={groq:true,cloudflare:true};
 const gate=new SecurityGate(cb=>{const r=cb(structuredClone(state));state=structuredClone(r.state);return r.value;},()=>now);
 const d=await gate.enroll(await gate.issuePairing(true,options.pin??'auto'));
 const coordinator=createStructuredSyntheticCoordinator({gate,deviceId:d.deviceId,credential:d.credential,clock:()=>now,
  diagnosticFloor:options.diagnosticFloor??true,timingPolicy:options.timingPolicy??'staged-candidate',
  readConsent:p=>consent[p],readAnalytics:async()=>options.analytics??{neurons:12},
  fetchFixture:async(url,init)=>{
   calls.push('groq');payloads.push(JSON.parse(init.body));
   assert.equal(url,'https://api.groq.com/openai/v1/chat/completions');assert.equal(init.redirect,'manual');
   assert.equal(init.headers.Authorization,'Bearer synthetic-secret-only');
   if(options.fetch)return options.fetch({advance:ms=>now+=ms,consent,signal:init.signal});
   now+=options.advance??0;return response(options.facts??facts);
  },
  openFixture:async o=>{assert.equal(o.provider,'cloudflare');calls.push('cloudflare');return sse(options.explanationDone??true);}
 });
 return {run:over=>coordinator.run({request:request(SYNTHETIC_KNOWLEDGE_PROMPT),conversationId:C,explanationRequestId:E,
  materialExplanation:true,...over}),calls,payloads,state:()=>structuredClone(state)};
}
test('structured direct result uses exact nonstream payload and never opens Gemma without material need',async()=>{
 const f=await fixture(),r=await f.run({materialExplanation:false});
 assert.equal(r.status,'direct_verified_result');assert.deepEqual(r.result.facts,facts);assert.deepEqual(f.calls,['groq']);
 assert.equal(f.payloads[0].stream,false);assert.equal(f.payloads[0].response_format.json_schema.strict,true);
 assert.equal(r.receipts.length,1);assert.deepEqual(r.receipts[0].providerTokens,{inputTokens:50,outputTokens:30});
 assert.equal(f.state().attempts.length,1);assert.equal(f.state().lease,null);
 await assert.rejects(()=>f.run(),{code:'duplicate_task'});
});
test('structured arithmetic stays direct even when explanation flag is true',async()=>{
 const f=await fixture({facts:arithmetic}),r=await f.run({request:request(SYNTHETIC_TASK_PROMPT)});
 assert.equal(r.status,'direct_verified_result');assert.deepEqual(r.result.facts,arithmetic);assert.deepEqual(f.calls,['groq']);
});
test('material explanation is separate and admitted only after verified structured result',async()=>{
 const f=await fixture({advance:40000}),r=await f.run();
 assert.equal(r.status,'verified_result_with_mock_explanation');assert.deepEqual(r.result.facts,facts);
 assert.deepEqual(f.calls,['groq','cloudflare']);assert.equal(f.state().attempts.length,2);assert.equal(f.state().lease,null);
 assert.deepEqual(r.receipts.map(x=>[x.provider,x.requestId,x.status]),[['groq',R,'complete'],['cloudflare',E,'complete']]);
 assert.equal(r.explanationAuthoritative,false);
});
test('normal 2048 floor fails closed for knowledge fixture, never silently selects diagnostic floor',async()=>{
 const f=await fixture({diagnosticFloor:false}),r=await f.run();
 assert.equal(r.reason,'budget_insufficient');assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);
});
test('wrong structured facts block handoff and keep uncertain lease',async()=>{
 const f=await fixture({facts:{aStatus:'pending',bValue:1}}),r=await f.run();
 assert.equal(r.status,'task_unverified');assert.equal(r.result,null);assert.deepEqual(f.calls,['groq']);
 assert.equal(r.receipts[0].status,'unknown_terminal');assert.ok(f.state().lease);
});
test('late structured result cannot authorize Gemma',async()=>{
 const f=await fixture({advance:110000}),r=await f.run();
 assert.equal(r.status,'task_unverified');assert.deepEqual(f.calls,['groq']);assert.ok(f.state().lease);
});
test('default single-window timing retains verified result if second stage lacks time',async()=>{
 const f=await fixture({timingPolicy:'single-window',advance:40000}),r=await f.run();
 assert.equal(r.status,'direct_verified_result');assert.deepEqual(r.result.facts,facts);assert.deepEqual(f.calls,['groq']);
});
test('revoked explanation consent never sends second provider request',async()=>{
 const f=await fixture({fetch:x=>{x.consent.cloudflare=false;return response();}}),r=await f.run();
 assert.equal(r.status,'direct_verified_result');assert.deepEqual(r.result.facts,facts);assert.deepEqual(f.calls,['groq']);
 assert.equal(f.state().attempts.length,1);
});
test('explanation failure retains verified result without replay',async()=>{
 const f=await fixture({explanationDone:false}),r=await f.run();
 assert.equal(r.status,'direct_verified_result');assert.deepEqual(r.result.facts,facts);assert.deepEqual(f.calls,['groq','cloudflare']);
 assert.equal(r.explanationText,null);assert.ok(f.state().lease);
});
test('pre-cancel and non-task conversation dispatch nothing',async()=>{
 const f=await fixture(),r=await f.run({signal:AbortSignal.abort()});
 assert.equal(r.reason,'canceled');assert.deepEqual(f.calls,[]);
 const g=await fixture(),s=await g.run({request:request('hello')});
 assert.equal(s.status,'outside_fixture');assert.deepEqual(g.calls,[]);
});
test('transport failure never retries or opens Gemma',async()=>{
 const f=await fixture({fetch:()=>{throw Error('fixture network failure');}}),r=await f.run();
 assert.equal(r.status,'task_unverified');assert.deepEqual(f.calls,['groq']);assert.ok(f.state().lease);
});
