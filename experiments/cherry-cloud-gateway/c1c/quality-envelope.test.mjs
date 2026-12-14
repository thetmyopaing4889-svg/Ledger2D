import test from "node:test";
import assert from "node:assert/strict";
import {planQualityEnvelope,prepareQualityEnvelope} from "./quality-envelope.mjs";
import {SecurityGate,LIMITS,reserveEstimateForPayload} from "../security.mjs";
const now=1000000000,day=Math.floor(now/86400000)*86400000;
const timing={remainingMs:100000,firstMs:45000,idleMs:25000,leaseMs:120000};
const policy={minimumCompletionTokens:2048,timing,requestConsent:true};
const request=(content="API ဆိုတာ ဘာလဲ",overrides={})=>({version:1,requestId:"quality_test_req_0001",taskId:"quality_test_task_0001",messages:[{role:"user",content}],effort:"deep",maxTokens:8192,...overrides});
const snapshot=()=>({now,accountAttempts:0,deviceAttempts:0,leaseActive:false,secondaryAllowed:true,diagnosticProvider:"auto",
 cloudflare:{reservedUnits:20,blockedUntil:0,analyticsReadStatus:"ok",analyticsReadAt:now,observedDay:day,observedNeurons:12},
 groq:{dayReservedTokens:0,minuteReservedTokens:0,minuteRequests:0,retryAt:0,minuteTokens:null,dayRequests:null}});
const rejects=(fn,code)=>assert.throws(fn,e=>e.code===code);

test("quality envelope uses the trusted ceiling, not query keywords or response-length tiers",()=>{
 for(const q of ["API ဆိုတာ ဘာလဲ","တိုတိုပြောပါ","ဆက်လုပ်ကွာ","Explain the difference between Backup and Sync"]){
  const r=request(q),p=planQualityEnvelope(r,snapshot(),policy);
  assert.equal(p.meta.grantedCeiling,8192);assert.equal(p.request.effort,"deep");
  assert.equal(p.meta.preferredProvider,"cloudflare");assert.deepEqual(p.meta.eligibleProviders,["cloudflare"]);
  assert.deepEqual(p.request.messages,r.messages);
  assert.match(p.payloads.cloudflare.messages[0].content,/maximum, not a target/);
  assert.equal(p.payloads.cloudflare.chat_template_kwargs.enable_thinking,true);
  assert.equal(p.payloads.groq.reasoning_effort,"high");
  assert.equal(p.meta.actualUsage,null);assert.equal(p.meta.advisory,true);
 }
});

test("quality envelope preserves all bounded caller context and reserves exact final skill payload",()=>{
 const r=request("အဲဒါ ဆက်လုပ်ကွာ",{messages:[{role:"user",content:"Keep the prior confirmed constraints."},{role:"assistant",content:"Understood."},{role:"user",content:"အဲဒါ ဆက်လုပ်ကွာ"}]});
 const p=planQualityEnvelope(r,snapshot(),policy);
 assert.deepEqual(p.request.messages,r.messages);
 assert.ok(p.meta.skillIds.includes("context-resolution"));
 for(const provider of ["cloudflare","groq"]){
  assert.deepEqual(p.payloads[provider].messages.slice(1),r.messages);
  assert.deepEqual(p.meta.estimated[provider],reserveEstimateForPayload(provider,p.payloads[provider],p.request.maxTokens));
 }
});

test("Groq ceiling is exact feasible bound under active header and local reservation; no reasoning downgrade",()=>{
 const s=snapshot();s.diagnosticProvider="groq";s.groq.minuteTokens={remaining:5200,resetAt:now+50000};
 const p=planQualityEnvelope(request(),s,policy);
 assert.equal(p.meta.preferredProvider,"groq");assert.equal(p.request.effort,"deep");
 assert.equal(p.meta.ceilingReduced,true);assert.ok(p.request.maxTokens>=2048&&p.request.maxTokens<6000);
 assert.ok(p.meta.estimated.groq.units<=5200);
 const higher=p.request.maxTokens+1;
 const next={...p.payloads.groq,max_completion_tokens:higher};
 assert.ok(reserveEstimateForPayload("groq",next,higher).units>5200);
 s.groq.minuteTokens.resetAt=now;
 const expired=planQualityEnvelope(request(),s,policy);
 assert.ok(expired.request.maxTokens>=p.request.maxTokens);
 assert.ok(expired.meta.estimated.groq.units<=LIMITS.groqMinute);
});

test("Cloudflare primary remains preferred; Groq only when eligible and consented",()=>{
 const s=snapshot();s.cloudflare.reservedUnits=LIMITS.cloudflareDay;
 const p=planQualityEnvelope(request(),s,policy);
 assert.equal(p.meta.preferredProvider,"groq");
 rejects(()=>planQualityEnvelope(request(),s,{...policy,requestConsent:false}),"budget_insufficient");
 s.diagnosticProvider="groq";
 rejects(()=>planQualityEnvelope(request(),s,{...policy,requestConsent:false}),"consent_required");
 s.groq.dayRequests={remaining:0,resetAt:now+1000};
 rejects(()=>planQualityEnvelope(request(),s,policy),"budget_insufficient");
});

test("Cloudflare freshness, rate, attempts and lease fail closed; no hidden provider switch",()=>{
 for(const patch of [{analyticsReadStatus:"http_403"},{analyticsReadAt:now-60001},{observedDay:day-86400000},{observedNeurons:null}]){
  const s=snapshot();Object.assign(s.cloudflare,patch);
  rejects(()=>planQualityEnvelope(request(),s,policy),"analytics_unavailable");
 }
 const busy=snapshot();busy.leaseActive=true;rejects(()=>planQualityEnvelope(request(),busy,policy),"busy");
 const cap=snapshot();cap.accountAttempts=LIMITS.attemptsDay;rejects(()=>planQualityEnvelope(request(),cap,policy),"quota_exhausted");
 const bad=snapshot();bad.groq.minuteTokens={remaining:-1,resetAt:now};rejects(()=>planQualityEnvelope(request(),bad,policy),"state_unavailable");
 const floor=snapshot();floor.diagnosticProvider="groq";floor.groq.retryAt=now+1000;rejects(()=>planQualityEnvelope(request(),floor,policy),"budget_insufficient");
});

test("old gateway deadline is insufficient; abort and invalid floor cannot plan",()=>{
 rejects(()=>planQualityEnvelope(request(),snapshot(),{...policy,timing:{...timing,remainingMs:90000,firstMs:20000}}),"deadline_too_short");
 const abort=new AbortController();abort.abort();
 rejects(()=>planQualityEnvelope(request(),snapshot(),{...policy,signal:abort.signal}),"canceled");
 rejects(()=>planQualityEnvelope(request(),snapshot(),{...policy,minimumCompletionTokens:9000}),"invalid_request");
 rejects(()=>planQualityEnvelope(request("x",{effort:"standard",maxTokens:2048}),snapshot(),policy),"budget_insufficient");
});

test("real offline SecurityGate authenticates and atomically admits exact planned payload",async()=>{
 let state;
 const gate=new SecurityGate(cb=>{const r=cb(structuredClone(state));state=structuredClone(r.state);return r.value;},()=>now);
 const d=await gate.enroll(await gate.issuePairing(true,"cloudflare"));
 const r=request("Explain clearly",{effort:"complex",maxTokens:4096});
 await gate.refreshCloudflareUsage(d.deviceId,d.credential,{requestId:r.requestId},async()=>({neurons:12}));
 const p=await prepareQualityEnvelope(r,{gate,deviceId:d.deviceId,credential:d.credential,timing,requestConsent:true},{minimumCompletionTokens:2048});
 assert.equal(p.request.maxTokens,4096);
 const lease=await gate.begin(d.deviceId,d.credential,p.request,true,p.payloads);
 assert.equal(lease.provider,"cloudflare");assert.equal(lease.estimatedUnits,p.meta.estimated.cloudflare.units);
 const result=await gate.finish(lease.leaseId,"cloudflare",{inputTokens:50,outputTokens:30},"complete");
 assert.equal(result.chargedUnits,lease.estimatedUnits);
});

 
test("quality envelope honors a trusted Groq role preference while preserving the default Cloudflare-first policy",()=>{
 const groq=planQualityEnvelope(request(),snapshot(),{...policy,preferredProvider:"groq"});
 assert.equal(groq.meta.preferredProvider,"groq");
 assert.deepEqual(groq.meta.providerOrder,["groq","cloudflare"]);
 assert.deepEqual(groq.meta.eligibleProviders,["groq","cloudflare"]);
 const legacy=planQualityEnvelope(request(),snapshot(),policy);
 assert.equal(legacy.meta.preferredProvider,"cloudflare");
 assert.deepEqual(legacy.meta.providerOrder,["cloudflare","groq"]);
});

test("Groq-primary quality planning does not depend on stale Cloudflare analytics and disables that alternate",()=>{
 const s=snapshot();s.cloudflare.analyticsReadStatus="http_403";
 const p=planQualityEnvelope(request(),s,{...policy,preferredProvider:"groq"});
 assert.equal(p.meta.preferredProvider,"groq");
 assert.deepEqual(p.meta.eligibleProviders,["groq"]);
});

test("Cloudflare-primary quality planning fails closed on stale analytics instead of silently switching to Groq",()=>{
 const s=snapshot();s.cloudflare.analyticsReadStatus="http_403";
 rejects(()=>planQualityEnvelope(request(),s,{...policy,preferredProvider:"cloudflare"}),"analytics_unavailable");
});

test("owner diagnostic provider pin overrides the server role preference",()=>{
 const s=snapshot();s.diagnosticProvider="cloudflare";
 const p=planQualityEnvelope(request(),s,{...policy,preferredProvider:"groq"});
 assert.equal(p.meta.preferredProvider,"cloudflare");
 assert.deepEqual(p.meta.providerOrder,["cloudflare"]);
 assert.deepEqual(p.meta.eligibleProviders,["cloudflare"]);
});

test("a disabled alternate cannot be selected merely because it has capacity",()=>{
 const s=snapshot();s.cloudflare.reservedUnits=LIMITS.cloudflareDay;
 rejects(()=>planQualityEnvelope(request(),s,{...policy,preferredProvider:"cloudflare",allowAlternate:false}),"budget_insufficient");
});
