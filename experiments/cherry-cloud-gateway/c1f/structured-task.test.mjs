import test from 'node:test';
import assert from 'node:assert/strict';
import {buildGroqStructuredTaskPayload,buildStructuredTaskPayloads,structuredTaskSchema,normalizeGroqStructuredCompletion,readGroqStructuredResponse} from './structured-task.mjs';
import {buildPayload,MODELS,ProtocolError} from '../protocol.mjs';
import {SecurityGate} from '../security.mjs';
import {planStructuredTaskEnvelope} from '../c1c/quality-envelope.mjs';
import {COMMUNICATION_GUIDE_V12} from '../c1c/communication-guide.mjs';
import {groqRateHeaders} from '../gateway.mjs';
import {openGroqStructuredTask} from '../../cherry-hybrid-collaboration/groq-structured-adapter.mjs';
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT} from './dev-auto.mjs';
const T='strict-task-000001',R='strict-request-0001';
const request=(content=SYNTHETIC_TASK_PROMPT)=>({version:1,taskId:T,requestId:R,effort:'complex',maxTokens:4096,messages:[{role:'user',content}]});
const arithmetic={actualTotal:200,reportedTotal:210,difference:10},pending={aStatus:'pending',bValue:0};
const response=(content=JSON.stringify(arithmetic),over={})=>({id:'chatcmpl-test-001',object:'chat.completion',model:MODELS.groq,
 choices:[{index:0,message:{role:'assistant',content},finish_reason:'stop'}],
 usage:{prompt_tokens:55,completion_tokens:19,total_tokens:74},...over});
async function planFor(gate,device,requestInput=request()){
 const snapshot=await gate.admissionSnapshot(device.deviceId,device.credential);
 // 512 is a diagnostic-only floor for these tiny synthetic schemas, not a production policy.
 return planStructuredTaskEnvelope(requestInput,snapshot,{minimumCompletionTokens:512,
  timing:{remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000},
  requestConsent:true,communicationRevision:'v1.2'});
}
function gateFixture(pin='auto'){
 let state,now=1000000000;const gate=new SecurityGate(cb=>{const r=cb(structuredClone(state));state=structuredClone(r.state);return r.value;},()=>now);
 return {gate,state:()=>structuredClone(state),enroll:async()=>{const pairing=await gate.issuePairing(true,pin);return gate.enroll(pairing);}};
}
test('Groq strict schema task payload is non-streaming; ordinary Gemma payload is unchanged',()=>{
 const r=request(),p=buildGroqStructuredTaskPayload(r),base=buildPayload('groq',r),pair=buildStructuredTaskPayloads(r);
 assert.equal(p.model,MODELS.groq);assert.equal(p.stream,false);assert.equal(Object.hasOwn(p,'stream_options'),false);
 assert.deepEqual(p.response_format,{type:'json_schema',json_schema:{name:'cherry_task_result_v1',strict:true,schema:structuredTaskSchema(r)}});
 assert.equal(p.include_reasoning,false);assert.equal(p.reasoning_effort,'medium');
 assert.equal(base.stream,true);assert.ok(base.stream_options.include_usage);
 assert.deepEqual(pair.cloudflare,buildPayload('cloudflare',r));assert.equal(pair.cloudflare.stream,true);
 assert.equal(pair.groq.stream,false);
 const s=structuredTaskSchema(request(SYNTHETIC_KNOWLEDGE_PROMPT));
 assert.deepEqual(s.required,['aStatus','bValue']);assert.equal(s.additionalProperties,false);
 assert.deepEqual(s.properties.aStatus.enum,['pending']);assert.deepEqual(s.properties.bValue.enum,[0]);
});
test('only exact server-owned fixtures can request structured task schema',()=>{
 for(const r of [request('calculate 120+80'),request(SYNTHETIC_TASK_PROMPT+' altered'),request('မင်္ဂလာပါ')]){
  assert.throws(()=>buildGroqStructuredTaskPayload(r),{code:'unsupported_fixture'});
 }
});
test('non-stream completion binds model, request and task and validates exact ground truth',()=>{
 const a=normalizeGroqStructuredCompletion(response(),request());
 assert.deepEqual(a.facts,arithmetic);assert.deepEqual(a.usage,{inputTokens:55,outputTokens:19});
 assert.deepEqual(a.event,{version:1,requestId:R,taskId:T,provider:'groq',model:MODELS.groq,type:'finish',status:'complete',reason:'stop'});
 assert.equal(a.provenance.kind,'strict_json_schema_plus_synthetic_ground_truth');
 const b=normalizeGroqStructuredCompletion(response(JSON.stringify(pending)),request(SYNTHETIC_KNOWLEDGE_PROMPT));
 assert.deepEqual(b.facts,pending);
});
test('rejects wrong model, object, choice count, role, finish, refusal and tools',()=>{
 const cases=[
  response(JSON.stringify(arithmetic),{model:'other'}),
  response(JSON.stringify(arithmetic),{object:'chat.completion.chunk'}),
  response(JSON.stringify(arithmetic),{choices:[]}),
  response(JSON.stringify(arithmetic),{choices:[{index:0,message:{role:'user',content:'{}'},finish_reason:'stop'}]}),
  response(JSON.stringify(arithmetic),{choices:[{index:0,message:{role:'assistant',content:'{}'},finish_reason:'length'}]}),
  response(JSON.stringify(arithmetic),{choices:[{index:0,message:{role:'assistant',content:'{}',refusal:'no'},finish_reason:'stop'}]}),
  response(JSON.stringify(arithmetic),{choices:[{index:0,message:{role:'assistant',content:'{}',tool_calls:[]},finish_reason:'stop'}]}),
  response(JSON.stringify(arithmetic),{choices:[{index:0,message:{role:'assistant',content:'{}'},finish_reason:'stop'},{index:1,message:{role:'assistant',content:'{}'},finish_reason:'stop'}]})
 ];
 for(const r of cases)assert.throws(()=>normalizeGroqStructuredCompletion(r,request()));
});
test('rejects malformed, duplicate-key, extra, missing, wrong-type and wrong-value JSON',()=>{
 const cases=['not json','{"actualTotal":200,"actualTotal":200,"reportedTotal":210,"difference":10}',
  '{"actualTotal":200,"reportedTotal":210,"difference":10,"extra":1}',
  '{"actualTotal":200,"reportedTotal":210}',
  '{"actualTotal":"200","reportedTotal":210,"difference":10}',
  '{"actualTotal":199,"reportedTotal":210,"difference":11}'];
 for(const content of cases)assert.throws(()=>normalizeGroqStructuredCompletion(response(content),request()));
});
test('rejects missing, malformed and inconsistent actual usage',()=>{
 for(const usage of [null,{}, {prompt_tokens:-1,completion_tokens:1},
  {prompt_tokens:1,completion_tokens:2,total_tokens:99},{prompt_tokens:1.5,completion_tokens:2}]){
  assert.throws(()=>normalizeGroqStructuredCompletion(response(JSON.stringify(arithmetic),{usage}),request()),{code:'invalid_usage'});
 }
});
test('bounded HTTP reader accepts application/json only and rejects SSE, redirect, error and oversized bodies',async()=>{
 const valid=()=>new Response(JSON.stringify(response()),{status:200,headers:{'content-type':'application/json; charset=utf-8'}});
 assert.deepEqual((await readGroqStructuredResponse(valid(),request())).facts,arithmetic);
 await assert.rejects(()=>readGroqStructuredResponse(new Response('data: {}\n\n',{status:200,headers:{'content-type':'text/event-stream'}}),request()),{code:'unsupported_response'});
 await assert.rejects(()=>readGroqStructuredResponse(new Response('redirect',{status:302,headers:{location:'https://elsewhere.invalid'}}),request()),{code:'upstream_redirect_blocked'});
 await assert.rejects(()=>readGroqStructuredResponse(new Response('busy',{status:429}),request()),{code:'rate_limited'});
 await assert.rejects(()=>readGroqStructuredResponse(new Response('x'.repeat(5000),{status:200,headers:{'content-type':'application/json'}}),request(),{maxBytes:1024}),{code:'response_too_large'});
});
test('quality planner preserves v1.2 guide and required task skills in exact structured payload',async()=>{
 const f=gateFixture(),d=await f.enroll(),r=request(SYNTHETIC_KNOWLEDGE_PROMPT),plan=await planFor(f.gate,d,r);
 assert.equal(plan.meta.preferredProvider,'groq');assert.equal(plan.meta.allowAlternate,false);
 assert.ok(plan.meta.skillIds.includes('response-reasoning'));assert.ok(plan.meta.skillIds.includes('verified-results'));
 assert.ok(plan.payloads.groq.messages[0].content.includes(COMMUNICATION_GUIDE_V12));
 assert.ok(plan.payloads.cloudflare.messages[0].content.includes(COMMUNICATION_GUIDE_V12));
 assert.equal(plan.payloads.groq.stream,false);assert.equal(plan.payloads.cloudflare.stream,true);
 assert.deepEqual(plan.payloads.groq.response_format.json_schema.schema.required,['actualTotal','reportedTotal','difference']);
 assert.ok(plan.meta.estimated.groq.units>0);
});
test('quality planner refuses the 2048 floor when exact v1.2 plus skills cannot fit the current Groq minute cap',async()=>{
 const f=gateFixture(),d=await f.enroll(),snapshot=await f.gate.admissionSnapshot(d.deviceId,d.credential);
 assert.throws(()=>planStructuredTaskEnvelope(request(SYNTHETIC_KNOWLEDGE_PROMPT),snapshot,{minimumCompletionTokens:2048,
  timing:{remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000},requestConsent:true,communicationRevision:'v1.2'}),{code:'budget_insufficient'});
 assert.equal(f.state().attempts.length,0);assert.equal(f.state().lease,null);
});
test('SecurityGate server-only structured admission reserves exact quality-enriched final payload once',async()=>{
 const f=gateFixture(),d=await f.enroll(),r=request(),plan=await planFor(f.gate,d,r);
 const lease=await f.gate.beginStructuredTask(d.deviceId,d.credential,plan,true);
 assert.equal(lease.provider,'groq');assert.equal(lease.fallbackProvider,null);
 assert.equal(lease.estimatedUnits,plan.meta.estimated.groq.units);
 assert.equal(f.state().attempts.length,1);assert.equal(f.state().attempts[0].provider,'groq');
 await assert.rejects(()=>f.gate.beginStructuredTask(d.deviceId,d.credential,plan,true),{code:'duplicate_request'});
 assert.equal(f.state().attempts.length,1);
});
test('ordinary begin and forged structured plans cannot bypass exact payload admission',async()=>{
 const f=gateFixture(),d=await f.enroll(),r=request(),plan=await planFor(f.gate,d,r);
 await assert.rejects(()=>f.gate.begin(d.deviceId,d.credential,r,true,plan,{preferredProvider:'groq',allowAlternate:false},false),{code:'invalid_request'});
 const forged=structuredClone(plan);forged.payloads.groq.response_format.json_schema.strict=false;
 await assert.rejects(()=>f.gate.beginStructuredTask(d.deviceId,d.credential,forged,true),{code:'invalid_request'});
 assert.equal(f.state().attempts.length,0);assert.equal(f.state().lease,null);
});
test('owner Cloudflare pin blocks a planned Groq task atomically before charge',async()=>{
 const f=gateFixture(),d=await f.enroll(),r=request(),plan=await planFor(f.gate,d,r);
 await f.gate.change(s=>{s.devices.find(x=>x.id===d.deviceId).diagnosticProvider='cloudflare';});
 await assert.rejects(()=>f.gate.beginStructuredTask(d.deviceId,d.credential,plan,true),{code:'provider_pinned'});
 assert.equal(f.state().attempts.length,0);assert.equal(f.state().lease,null);assert.equal(f.state().seen.length,0);
});
test('Groq consent is required at planning and rechecked at atomic admission',async()=>{
 const f=gateFixture(),d=await f.enroll(),r=request(),snapshot=await f.gate.admissionSnapshot(d.deviceId,d.credential);
 assert.throws(()=>planStructuredTaskEnvelope(r,snapshot,{minimumCompletionTokens:2048,
  timing:{remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000},requestConsent:false,communicationRevision:'v1.2'}),{code:'consent_required'});
 const plan=await planFor(f.gate,d,r);
 await assert.rejects(()=>f.gate.beginStructuredTask(d.deviceId,d.credential,plan,false),{code:'consent_required'});
 assert.equal(f.state().attempts.length,0);assert.equal(f.state().lease,null);
});
test('Groq structured adapter reuses auth, manual redirects, rate headers and bounded non-stream parsing',async()=>{
 const f=gateFixture(),d=await f.enroll(),r=request(),plan=await planFor(f.gate,d,r);let sent=null,rate=null,calls=0;
 const result=await openGroqStructuredTask({authorization:'Bearer synthetic-secret-only',plan,
  fetcher:async(url,init)=>{calls++;sent={url,init};return new Response(JSON.stringify(response()),{status:200,headers:{
   'content-type':'application/json','x-ratelimit-limit-tokens':'8000','x-ratelimit-remaining-tokens':'7000',
   'x-ratelimit-reset-tokens':'10s','x-ratelimit-limit-requests':'1000','x-ratelimit-remaining-requests':'999',
   'x-ratelimit-reset-requests':'1h'}});},
  wait:async p=>await p,onGroqRate:async value=>{rate=value;},rateHeaders:groqRateHeaders
 });
 assert.deepEqual(result.facts,arithmetic);assert.equal(calls,1);assert.equal(sent.url,'https://api.groq.com/openai/v1/chat/completions');
 assert.equal(sent.init.method,'POST');assert.equal(sent.init.redirect,'manual');assert.equal(sent.init.headers.Authorization,'Bearer synthetic-secret-only');
 assert.deepEqual(JSON.parse(sent.init.body),plan.payloads.groq);assert.equal(rate.minuteTokens.remaining,7000);assert.equal(rate.dayRequests.remaining,999);
});
test('Groq structured adapter does not follow redirects or retry transport, quota, or timeout failures',async()=>{
 const f=gateFixture(),d=await f.enroll(),r=request(),plan=await planFor(f.gate,d,r);let calls=0;
 const call=opts=>openGroqStructuredTask({authorization:'Bearer synthetic-secret-only',plan,
  fetcher:async()=>{calls++;return opts.response;},wait:opts.wait??(async p=>await p),
  onGroqRate:async()=>{},rateHeaders:groqRateHeaders});
 await assert.rejects(()=>call({response:new Response('redirect',{status:302,headers:{location:'https://elsewhere.invalid'}})}),{code:'upstream_redirect_blocked'});
 await assert.rejects(()=>call({response:new Response('quota',{status:429})}),{code:'rate_limited'});
 assert.equal(calls,2);
 calls=0;await assert.rejects(()=>openGroqStructuredTask({authorization:'Bearer synthetic-secret-only',plan,
  fetcher:async()=>{calls++;throw new Error('network failed');},wait:async p=>await p,
  onGroqRate:async()=>{},rateHeaders:groqRateHeaders}),{code:'upstream_transport_unknown'});
 assert.equal(calls,1);
 calls=0;await assert.rejects(()=>openGroqStructuredTask({authorization:'Bearer synthetic-secret-only',plan,
  fetcher:async()=>{calls++;return new Response(JSON.stringify(response()),{status:200,headers:{'content-type':'application/json'}});},
  wait:async()=>{throw new ProtocolError('upstream_timeout');},onGroqRate:async()=>{},rateHeaders:groqRateHeaders}),{code:'upstream_timeout'});
 assert.equal(calls,1);
});
test('Groq structured adapter requires a sealed quality plan before network dispatch',async()=>{
 const f=gateFixture(),d=await f.enroll(),r=request(),plan=await planFor(f.gate,d,r),forged=structuredClone(plan);let calls=0;
 await assert.rejects(()=>openGroqStructuredTask({authorization:'Bearer synthetic-secret-only',plan:forged,
  fetcher:async()=>{calls++;return new Response('{}');},wait:async p=>await p,
  onGroqRate:async()=>{},rateHeaders:groqRateHeaders}),{code:'invalid_request'});
 assert.equal(calls,0);
});
