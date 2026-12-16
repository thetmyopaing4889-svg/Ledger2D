import test from "node:test";
import assert from "node:assert/strict";
import {SecurityGate,reserveEstimate,reserveEstimateForPayload,randomSecret,durableAtomic,LIMITS} from "./security.mjs";
import {buildPayload} from "./protocol.mjs";
const base={version:1,requestId:"request_test_0001",taskId:"task_test_0000001",messages:[{role:"user",content:"ချယ်ရီ"}],maxTokens:512,effort:"simple"};
function fixture(start=1000000000){
 let state,now=start;
 // Transactional fake: clone and commit only on success, no async interleaving.
 const atomic=cb=>{const r=cb(structuredClone(state));state=structuredClone(r.state);return r.value;};
 return {gate:new SecurityGate(atomic,()=>now),state:()=>state,advance:n=>now+=n};
}
async function device(f,secondary=true){return f.gate.enroll(await f.gate.issuePairing(secondary));}
const rejects=(fn,code)=>assert.rejects(fn,e=>e.code===code);
test("pairing expires, is single-use and secrets not persisted",async()=>{
 const f=fixture(),p=await f.gate.issuePairing(true);
 const d=await f.gate.enroll(p);
 assert.equal(d.credential.length,64);
 await rejects(()=>f.gate.enroll(p),"unauthorized");
 const state=JSON.stringify(f.state());
 assert.equal(state.includes(p),false);assert.equal(state.includes(d.credential),false);
 const expired=await f.gate.issuePairing(false);f.advance(300001);
 await rejects(()=>f.gate.enroll(expired),"unauthorized");
});
test("simultaneous redemption only once and device cap",async()=>{
 const f=fixture(),p=await f.gate.issuePairing(true);
 const res=await Promise.allSettled([f.gate.enroll(p),f.gate.enroll(p)]);
 assert.equal(res.filter(x=>x.status==="fulfilled").length,1);
 const first=res.find(x=>x.status==="fulfilled").value,second=await device(f);
 const prior=f.gate.listDevices();
 assert.equal(prior.length,2);
 for(let count=3;count<=5;count++){
  await device(f);
  assert.equal(f.gate.listDevices().length,count);
 }
 await rejects(()=>f.gate.issuePairing(true),"device_limit");
 assert.deepEqual(f.gate.listDevices().slice(0,2),prior);
 for(const d of [first,second])await f.gate.admissionSnapshot(d.deviceId,d.credential);
 assert.equal(f.state().attempts.length,0);
});
test("unauthorized request cannot reserve and owner revocation denies",async()=>{
 const f=fixture(),d=await device(f);
 await rejects(()=>f.gate.begin(d.deviceId,randomSecret(),base),"unauthorized");
 assert.equal(f.state().attempts.length,0);
 f.gate.revoke(d.deviceId);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,base),"unauthorized");
});
test("atomic concurrency and replay prevention",async()=>{
 const f=fixture(),d=await device(f);
 const res=await Promise.allSettled([f.gate.begin(d.deviceId,d.credential,base),
 f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_test_0002"})]);
 const ok=res.filter(x=>x.status==="fulfilled");assert.equal(ok.length,1);
 assert.equal(f.state().attempts.length,1);
 const l=ok[0].value;
 const requestId=f.state().lease.requestId;
 f.gate.finish(l.leaseId,l.provider,null);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...base,requestId}),"duplicate_request");
});
test("fallback requires permission, server pre-output status and new reservation, once only",async()=>{
 const f=fixture(),d=await device(f);
 const l=await f.gate.begin(d.deviceId,d.credential,base);
 const a={code:"upstream_unavailable",visible:false,toolStarted:false,canceled:false};
 for(const extra of [{visible:true},{toolStarted:true},{canceled:true},{code:"rate_limited"}]){
   assert.throws(()=>f.gate.fallback(l.leaseId,{...a,...extra}),e=>e.code==="fallback_denied");
 }
 assert.equal(f.gate.fallback(l.leaseId,a).provider,"groq");
 assert.equal(f.state().attempts.length,2);
 assert.throws(()=>f.gate.fallback(l.leaseId,a),e=>e.code==="fallback_denied");
 f.gate.finish(l.leaseId,"groq",null);
});
test("secondary disabled stays disabled and revoked device cannot fallback",async()=>{
 const f=fixture(),d=await device(f,false);
 const l=await f.gate.begin(d.deviceId,d.credential,base);
 const a={code:"upstream_unavailable",visible:false,toolStarted:false,canceled:false};
 assert.throws(()=>f.gate.fallback(l.leaseId,a),e=>e.code==="unauthorized");
 f.gate.finish(l.leaseId,l.provider,null);
 const e=await device(f,true);
 const m=await f.gate.begin(e.deviceId,e.credential,base);f.gate.revoke(e.deviceId);
 assert.throws(()=>f.gate.fallback(m.leaseId,a),x=>x.code==="unauthorized");
});
test("expired lease cannot release replacement; unknown usage remains charged",async()=>{
 const f=fixture(),d=await device(f);
 const a=await f.gate.begin(d.deviceId,d.credential,base);
 f.advance(120001);
 const b=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_test_0002"});
 assert.throws(()=>f.gate.finish(a.leaseId,a.provider,null),e=>e.code==="stale_lease");
 assert.equal(f.gate.finish(b.leaseId,b.provider,null).chargedUnits,b.estimatedUnits);
 assert.equal(f.state().attempts.length,2);
});
test("actual larger usage charged; primary budget exhaustion routes only allowed secondary",async()=>{
 const f=fixture(),d=await device(f,true);
 const a=await f.gate.begin(d.deviceId,d.credential,base);
 const settled=f.gate.finish(a.leaseId,a.provider,{inputTokens:1000000,outputTokens:0});
 assert.ok(settled.chargedUnits>LIMITS.cloudflareDay);
 const b=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_test_0002"});
 assert.equal(b.provider,"groq");
 f.gate.finish(b.leaseId,b.provider,null);
});
test("daily attempts cap, rolling expiry, no reset on process recreation",async()=>{
 const f=fixture(),d=await device(f,false);
 for(let i=0;i<LIMITS.deviceDay;i++){
   const a=await f.gate.begin(d.deviceId,d.credential,{...base,maxTokens:64,requestId:"request_test_"+String(i).padStart(4,"0")});
   f.gate.finish(a.leaseId,a.provider,null);
 }
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_test_9999"}),"quota_exhausted");
 f.advance(86400001);
 assert.equal((await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_test_9999"})).provider,"cloudflare");
});
test("Groq rolling request cap stays conservative and releases after one minute",()=>{
 assert.equal(LIMITS.groqRpm,8);assert.equal(LIMITS.attemptsDay,80);
 const f=fixture(),now=1000000000;
 const recent=Array.from({length:LIMITS.groqRpm},(_,i)=>({at:now,device:"device_groq",provider:"groq",units:0}));
 const full={attempts:recent,groqRate:null};
 assert.equal(f.gate.available(full,now,"device_groq","groq",1),false);
 const below={attempts:recent.slice(1),groqRate:null};
 assert.equal(f.gate.available(below,now,"device_groq","groq",1),true);
 assert.equal(f.gate.available(full,now+60001,"device_groq","groq",1),true);
});

test("storage failure fails closed; durable adapter transaction contract",async()=>{
 let writes=0,state;
 const storage={transactionSync:fn=>fn(),kv:{get:()=>structuredClone(state),put:(_,s)=>{writes++;state=structuredClone(s);}}};
 const g=new SecurityGate(durableAtomic(storage),()=>1000000000);
 const d=await g.enroll(await g.issuePairing(false));assert.equal(writes,2);
 storage.transactionSync=()=>{throw new Error("unavailable");};
 await assert.rejects(()=>g.begin(d.deviceId,d.credential,base),/unavailable/);
 assert.equal(writes,2);
});
test("quota estimate counts Burmese UTF8 and output cap",()=>{
 const s=reserveEstimate("cloudflare",base),g=reserveEstimate("groq",base);
 assert.equal(g.units,g.inputEstimate+base.maxTokens);
 assert.ok(s.units>0);
 assert.ok(reserveEstimate("groq",{...base,messages:[{role:"user",content:"က".repeat(100)}]}).units>g.units);
});

test("lease returns effective fallback permission from owner policy and request consent",async()=>{
 for(const [secondaryAllowed,mode,consent,expected] of [[true,"auto",true,true],[true,"auto",false,false],[false,"auto",true,false],[true,"cloudflare",true,false],[false,"cloudflare",true,false]]){
  const f=fixture(),d=await f.gate.enroll(await f.gate.issuePairing(secondaryAllowed,mode));
  const l=await f.gate.begin(d.deviceId,d.credential,base,consent);
  assert.equal(l.secondaryAllowed,expected);assert.equal(f.state().lease.secondaryAllowed,expected);
  f.gate.finish(l.leaseId,l.provider,null);
 }
});

test("confirmed Cloudflare daily exhaustion persists until UTC midnight, including no secondary consent",async()=>{
 const day=86400000,f=fixture(day*100+day-60000),d=await device(f,true);
 const l=await f.gate.begin(d.deviceId,d.credential,base,false);
 assert.equal(f.gate.noteCloudflareQuota(l.leaseId).blockedUntil,day*101);
 f.gate.finish(l.leaseId,"cloudflare",null);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_no_groq_0001"},false),"quota_exhausted");
 const a=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_groq_0001"},true);
 assert.equal(a.provider,"groq");f.gate.finish(a.leaseId,"groq",null);
 f.advance(60000);
 const b=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_new_day_0001"},true);
 assert.equal(b.provider,"cloudflare");assert.equal(f.state().cloudflareBlockedUntil,undefined);
 f.gate.finish(b.leaseId,"cloudflare",null);
});
test("Cloudflare estimated quota resets on UTC day, but cross-midnight inference is charged conservatively",async()=>{
 const day=86400000,f=fixture(day*100+day-180000),d=await device(f,true);
 const a=await f.gate.begin(d.deviceId,d.credential,base);
 f.gate.finish(a.leaseId,"cloudflare",{inputTokens:1000000,outputTokens:0});
 const b=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_before_reset"});
 assert.equal(b.provider,"groq");f.gate.finish(b.leaseId,"groq",null);
 f.advance(179999);
 const c=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_last_second"});
 assert.equal(c.provider,"groq");f.gate.finish(c.leaseId,"groq",null);
 f.advance(1);
 const e=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_after_reset"});
 assert.equal(e.provider,"cloudflare");f.gate.finish(e.leaseId,"cloudflare",null);
 const q=fixture(day*100+day-1000),dev=await device(q,true);
 const x=await q.gate.begin(dev.deviceId,dev.credential,base);
 q.advance(2000);
 q.gate.finish(x.leaseId,"cloudflare",{inputTokens:1000000,outputTokens:0});
 const y=await q.gate.begin(dev.deviceId,dev.credential,{...base,requestId:"request_cross_midnight"});
 assert.equal(y.provider,"groq");q.gate.finish(y.leaseId,"groq",null);
});
test("uncertain previous-day lease is not erased or used to bypass day cap",async()=>{
 const day=86400000,f=fixture(day*100+day-1000),d=await device(f,true);
 const l=await f.gate.begin(d.deviceId,d.credential,base);
 f.advance(2000);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_midnight_busy"}),"busy");
 f.advance(120000);
 const a=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_after_expire"});
 assert.equal(a.provider,"cloudflare");assert.equal(f.state().attempts.length,2);
 assert.throws(()=>f.gate.noteCloudflareQuota(l.leaseId),e=>e.code==="stale_lease");
 f.gate.finish(a.leaseId,"cloudflare",null);
});

test("account analytics augments local quota, throttles refresh and honors UTC reset",async()=>{
 const day=86400000,f=fixture(day*100+100000),d=await device(f,true);
 let reads=0;const reader=async()=>{reads++;return {neurons:7999.5};};
 await rejects(()=>f.gate.refreshCloudflareUsage(d.deviceId,randomSecret(),base,reader),"unauthorized");assert.equal(reads,0);
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,base,reader);
 assert.equal(f.gate.cloudflareUsageStatus().observedNeurons,7999.5);
 const a=await f.gate.begin(d.deviceId,d.credential,base,true);
 assert.equal(a.provider,"groq");f.gate.finish(a.leaseId,"groq",null);
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,{...base,requestId:"request_analytics_002"},reader);assert.equal(reads,1);
 f.advance(60001);
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,{...base,requestId:"request_analytics_002"},async()=>({neurons:1}));
 assert.equal(f.gate.cloudflareUsageStatus().observedNeurons,7999.5);
 f.advance(day);
 assert.equal(f.gate.cloudflareUsageStatus().observedNeurons,null);
 const b=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_analytics_003"},true);
 assert.equal(b.provider,"cloudflare");
});
test("failed analytics refresh retains prior usage and local reservation safety",async()=>{
 const f=fixture(),d=await device(f,true);
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,base,async()=>({neurons:50.5}));
 const a=await f.gate.begin(d.deviceId,d.credential,base);f.gate.finish(a.leaseId,"cloudflare",null);
 const status=f.gate.cloudflareUsageStatus();assert.equal(status.routingEstimate,51+a.estimatedUnits);
 f.advance(61000);
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,{...base,requestId:"request_analytics_004"},async()=>{throw Error("offline");});
 assert.equal(f.gate.cloudflareUsageStatus().observedNeurons,50.5);
 assert.equal(f.gate.cloudflareUsageStatus().routingEstimate,status.routingEstimate);
 assert.equal(f.gate.cloudflareUsageStatus().analyticsReadStatus,"analytics_transport_error");
});

test("Groq header allowances and retry cooldown are persisted, independent from daily token estimate",async()=>{
 const f=fixture(),d=await f.gate.enroll(await f.gate.issuePairing(true,"groq"));
 const l=await f.gate.begin(d.deviceId,d.credential,base,true);
 f.gate.noteGroqRate(l.leaseId,{minuteTokens:{limit:8000,remaining:100,resetMs:5000},dayRequests:{limit:1000,remaining:900,resetMs:3600000},retryMs:10000});
 f.gate.finish(l.leaseId,"groq",null);
 const a=f.gate.groqUsageStatus();assert.equal(a.providerMinuteTokens.remaining,100);assert.equal(a.providerDayRequests.remaining,900);assert.equal(a.dayReservedTokens,l.estimatedUnits);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...base,requestId:"groq_cooldown_test_1"},true),"quota_exhausted");
 f.advance(10001);
 const m=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"groq_cooldown_test_2"},true);
 assert.equal(m.provider,"groq");assert.equal(f.gate.groqUsageStatus().providerDayRequests.remaining,899);
 assert.throws(()=>f.gate.noteGroqRate(l.leaseId,{retryMs:1000}),e=>e.code==="stale_lease");
 f.gate.finish(m.leaseId,"groq",null);
});
test("provider daily request exhaustion is not confused with daily token cap",async()=>{
 const f=fixture(),d=await f.gate.enroll(await f.gate.issuePairing(true,"groq"));
 const l=await f.gate.begin(d.deviceId,d.credential,base,true);
 f.gate.noteGroqRate(l.leaseId,{dayRequests:{limit:1000,remaining:0,resetMs:120000}});
 f.gate.finish(l.leaseId,"groq",null);
 assert.ok(f.gate.groqUsageStatus().dayReservedTokens<LIMITS.groqDay);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...base,requestId:"groq_day_requests_01"},true),"quota_exhausted");
 f.advance(120001);
 assert.equal((await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"groq_day_requests_02"},true)).provider,"groq");
});

test("expired Groq observation remains visible but cannot block a subsequent request",async()=>{
 const f=fixture(),d=await f.gate.enroll(await f.gate.issuePairing(true,"groq"));
 const l=await f.gate.begin(d.deviceId,d.credential,base,true);
 f.gate.noteGroqRate(l.leaseId,{minuteTokens:{limit:8000,remaining:0,resetMs:2000},headerStatus:{minuteTokens:"valid",dayRequests:"missing"}});f.gate.finish(l.leaseId,"groq",null);
 assert.equal(f.gate.groqUsageStatus().providerMinuteTokens.expired,false);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...base,requestId:"groq_snapshot_test_01"},true),"quota_exhausted");
 f.advance(2001);const q=f.gate.groqUsageStatus();assert.equal(q.providerMinuteTokens.expired,true);assert.equal(q.providerMinuteTokens.remaining,0);assert.equal(q.headerStatus.minuteTokens,"valid");
 const m=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"groq_snapshot_test_02"},true);assert.equal(m.provider,"groq");
 f.gate.noteGroqRate(m.leaseId,{headerStatus:{minuteTokens:"missing",dayRequests:"invalid"}});f.gate.finish(m.leaseId,"groq",null);
 const z=f.gate.groqUsageStatus();assert.equal(z.providerMinuteTokens.expired,true);assert.equal(z.headerStatus.minuteTokens,"missing");
});

test("Cloudflare analytics failure categories are bounded and never overwrite a successful usage snapshot",async()=>{
 const f=fixture(),d=await device(f,true);
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,base,async()=>({neurons:48.5}));
 f.advance(61000);
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,{...base,requestId:"request_analytics_status_01"},async()=>({status:"graphql_forbidden",message:"private token detail"}));
 const q=f.gate.cloudflareUsageStatus();assert.equal(q.observedNeurons,48.5);assert.equal(q.analyticsReadStatus,"graphql_forbidden");
 assert.equal(JSON.stringify(q).includes("private token detail"),false);
});

test("deep quality retains full reservation and cannot silently shrink to Groq TPM",async()=>{
 const f=fixture(),d=await device(f,true),r={...base,effort:"deep",maxTokens:8192};
 const cf=reserveEstimate("cloudflare",r),gr=reserveEstimate("groq",r);
 assert.ok(gr.units>LIMITS.groqMinute);assert.equal(cf.outputCap,8192);
 const l=await f.gate.begin(d.deviceId,d.credential,r,true);
 assert.equal(l.provider,"cloudflare");assert.equal(l.estimatedUnits,cf.units);
 assert.throws(()=>f.gate.fallback(l.leaseId,{code:"upstream_unavailable",visible:false,toolStarted:false,canceled:false}),e=>e.code==="groq_budget_too_large");
 f.gate.noteCloudflareQuota(l.leaseId);f.gate.finish(l.leaseId,"cloudflare",null);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...r,requestId:"deep_budget_block_001"},true),"groq_budget_too_large");
});
test("complex request fits Groq only when conservative full prompt and output fit TPM",async()=>{
 const f=fixture(),d=await f.gate.enroll(await f.gate.issuePairing(true,"groq"));
 const r={...base,effort:"complex",maxTokens:4096};
 const l=await f.gate.begin(d.deviceId,d.credential,r,true);
 assert.equal(l.provider,"groq");assert.equal(l.estimatedUnits,reserveEstimate("groq",r).units);f.gate.finish(l.leaseId,"groq",null);
 f.advance(61000);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...r,requestId:"complex_long_input_001",messages:[{role:"user",content:"က".repeat(1000)}]},true),"groq_budget_too_large");
});


test("final provider payload reservation includes selected skill text and rejects provider mutation",async()=>{
 const f=fixture(),d=await device(f,true),skill="Cherry skill: မေးခွန်းအလိုက် အကြောင်းပြချက်နှင့် ရှင်းလင်းချက်ကို လိုအပ်သလို ရွေးပါ။";
 const payloads={};
 for(const provider of ["cloudflare","groq"]){
  const p=buildPayload(provider,base);
  payloads[provider]={...p,messages:[{...p.messages[0],content:p.messages[0].content+"\\n\\n"+skill},...p.messages.slice(1)]};
 }
 const baseline=reserveEstimate("groq",base),prepared=reserveEstimateForPayload("groq",payloads.groq,base.maxTokens);
 assert.ok(prepared.inputEstimate>baseline.inputEstimate);
 assert.equal(prepared.units,prepared.inputEstimate+base.maxTokens);
 const l=await f.gate.begin(d.deviceId,d.credential,base,true,payloads);
 assert.equal(l.estimatedUnits,reserveEstimateForPayload(l.provider,payloads[l.provider],base.maxTokens).units);
 f.gate.finish(l.leaseId,l.provider,null);
 const tampered={...payloads,groq:{...payloads.groq,model:"unapproved-model"}};
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,{...base,requestId:"request_payload_bad_01"},true,tampered),"invalid_request");
 assert.equal(f.state().attempts.length,1);
});

test("admission snapshot is authenticated and reflects active reservation without exposing credentials",async()=>{
 const f=fixture(),d=await device(f,true);
 await rejects(()=>f.gate.admissionSnapshot(d.deviceId,randomSecret()),"unauthorized");
 const before=await f.gate.admissionSnapshot(d.deviceId,d.credential);
 assert.equal(before.leaseActive,false);assert.equal(before.accountAttempts,0);
 assert.equal(before.cloudflare.analyticsReadStatus,"not_attempted");
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,base,async()=>({neurons:42}));
 const refreshed=await f.gate.admissionSnapshot(d.deviceId,d.credential);
 assert.equal(refreshed.cloudflare.analyticsReadStatus,"ok");
 assert.equal(refreshed.cloudflare.observedDay,950400000);
 assert.equal(refreshed.cloudflare.observedNeurons,42);
 const l=await f.gate.begin(d.deviceId,d.credential,base,true);
 const during=await f.gate.admissionSnapshot(d.deviceId,d.credential);
 assert.equal(during.leaseActive,true);assert.equal(during.accountAttempts,1);assert.equal(during.deviceAttempts,1);
 assert.ok(during.cloudflare.reservedUnits>=l.estimatedUnits);
 f.gate.finish(l.leaseId,l.provider,null);
 const after=await f.gate.admissionSnapshot(d.deviceId,d.credential);
 assert.equal(after.leaseActive,false);assert.equal(after.accountAttempts,1);
 assert.equal(JSON.stringify(after).includes(d.credential),false);
});

test("server role preference selects Groq directly and reserves its exact provider units",async()=>{
 const f=fixture(),d=await device(f,true);
 const policy={preferredProvider:"groq",allowAlternate:true};
 const l=await f.gate.begin(d.deviceId,d.credential,base,true,null,policy);
 assert.equal(l.provider,"groq");
 assert.equal(l.estimatedUnits,reserveEstimate("groq",base).units);
 assert.equal(l.fallbackProvider,"cloudflare");
 assert.equal(l.primaryAllowed,true);
 assert.deepEqual(f.state().attempts.map(x=>({provider:x.provider,units:x.units})),
  [{provider:"groq",units:reserveEstimate("groq",base).units}]);
 f.gate.finish(l.leaseId,"groq",null);
});

test("preferred Groq uses Cloudflare only as the approved alternate when Groq headroom is exhausted",async()=>{
 const f=fixture(),d=await device(f,true),policy={preferredProvider:"groq",allowAlternate:true};
 const first=await f.gate.begin(d.deviceId,d.credential,base,true,null,policy);
 assert.equal(first.provider,"groq");
 f.gate.noteGroqRate(first.leaseId,{minuteTokens:{limit:8000,remaining:0,resetMs:60000}});
 f.gate.finish(first.leaseId,"groq",null);
 const second=await f.gate.begin(d.deviceId,d.credential,{...base,requestId:"role_route_req_0002"},true,null,policy);
 assert.equal(second.provider,"cloudflare");
 assert.equal(second.estimatedUnits,reserveEstimate("cloudflare",base).units);
 assert.equal(second.fallbackProvider,"groq");
 f.gate.finish(second.leaseId,"cloudflare",null);
});

test("owner diagnostic provider pins override server role preference and disable reciprocal fallback",async()=>{
 const cf=fixture(),cfDevice=await cf.gate.enroll(await cf.gate.issuePairing(true,"cloudflare"));
 const cfLease=await cf.gate.begin(cfDevice.deviceId,cfDevice.credential,base,true,null,
  {preferredProvider:"groq",allowAlternate:true});
 assert.equal(cfLease.provider,"cloudflare");assert.equal(cfLease.fallbackProvider,null);
 cf.gate.finish(cfLease.leaseId,"cloudflare",null);
 const gr=fixture(),grDevice=await gr.gate.enroll(await gr.gate.issuePairing(true,"groq"));
 const grLease=await gr.gate.begin(grDevice.deviceId,grDevice.credential,base,true,null,
  {preferredProvider:"cloudflare",allowAlternate:true});
 assert.equal(grLease.provider,"groq");assert.equal(grLease.fallbackProvider,null);
 gr.gate.finish(grLease.leaseId,"groq",null);
});

test("Groq to Cloudflare fallback is one-shot and charges the exact alternate reservation",async()=>{
 const f=fixture(),d=await device(f,true);
 const l=await f.gate.begin(d.deviceId,d.credential,base,true,null,
  {preferredProvider:"groq",allowAlternate:true});
 assert.equal(l.provider,"groq");
 const switched=f.gate.fallback(l.leaseId,{code:"upstream_unavailable",visible:false,
  toolStarted:false,canceled:false,targetProvider:"cloudflare"});
 assert.equal(switched.provider,"cloudflare");
 assert.equal(switched.estimatedUnits,reserveEstimate("cloudflare",base).units);
 assert.deepEqual(f.state().attempts.map(x=>x.provider),["groq","cloudflare"]);
 assert.equal(f.state().lease.fallbackProvider,null);
 assert.throws(()=>f.gate.fallback(l.leaseId,{code:"upstream_unavailable",visible:false,
  toolStarted:false,canceled:false,targetProvider:"cloudflare"}),e=>e.code==="fallback_denied");
 f.gate.finish(l.leaseId,"cloudflare",null);
});

test("role preference metadata is strict and cannot be used to bypass Groq consent",async()=>{
 const f=fixture(),d=await device(f,true);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,base,true,null,
  {preferredProvider:"groq",allowAlternate:true,provider:"groq"}),"invalid_request");
 const noGroq=fixture(),deviceNoGroq=await device(noGroq,false);
 await rejects(()=>noGroq.gate.begin(deviceNoGroq.deviceId,deviceNoGroq.credential,base,false,null,
  {preferredProvider:"groq",allowAlternate:false}),"consent_required");
});

test("direct Groq role with alternate disabled cannot switch providers",async()=>{
 const f=fixture(),d=await device(f,true);
 const l=await f.gate.begin(d.deviceId,d.credential,base,true,null,
  {preferredProvider:"groq",allowAlternate:false});
 assert.equal(l.provider,"groq");assert.equal(l.fallbackProvider,null);
 assert.throws(()=>f.gate.fallback(l.leaseId,{code:"upstream_unavailable",visible:false,
  toolStarted:false,canceled:false,targetProvider:"cloudflare"}),e=>e.code==="fallback_denied");
 f.gate.finish(l.leaseId,"groq",null);
});


test("automatic chat rechecks Cloudflare analytics atomically at admission",async()=>{
 const f=fixture(),d=await device(f,true);
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,base,async()=>({neurons:42}));
 f.advance(60001);
 await rejects(()=>f.gate.begin(d.deviceId,d.credential,base,true,null,
  {preferredProvider:"cloudflare",allowAlternate:true},true),"analytics_unavailable");
 assert.equal(f.state().attempts.length,0);
 assert.equal(f.state().lease,null);
});

test("automatic reciprocal fallback rejects analytics that expired during the Groq attempt",async()=>{
 const f=fixture(),d=await device(f,true);
 await f.gate.refreshCloudflareUsage(d.deviceId,d.credential,base,async()=>({neurons:42}));
 const l=await f.gate.begin(d.deviceId,d.credential,base,true,null,
  {preferredProvider:"groq",allowAlternate:true},true);
 assert.equal(l.provider,"groq");
 f.advance(60001);
 assert.throws(()=>f.gate.fallback(l.leaseId,{code:"upstream_unavailable",visible:false,
  toolStarted:false,canceled:false,targetProvider:"cloudflare"}),e=>e.code==="analytics_unavailable");
 assert.deepEqual(f.state().attempts.map(x=>x.provider),["groq"]);
 f.gate.finish(l.leaseId,"groq",null);
});
