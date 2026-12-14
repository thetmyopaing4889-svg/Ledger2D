import test from "node:test";
import assert from "node:assert/strict";
import {ProtocolError} from "../protocol.mjs";
import {LIMITS} from "../security.mjs";
import {createValidatedTaskEvidence} from "../c1e/role-router.mjs";
import {createRoleAwarePreparer} from "./role-preparer.mjs";

const now=1000000000,day=Math.floor(now/86400000)*86400000;
const request=(content,overrides={})=>({
 version:1,requestId:"role_prep_request_0001",taskId:"role_prep_task_0001",
 messages:[{role:"user",content}],maxTokens:4096,effort:"complex",...overrides
});
const evidence=()=>createValidatedTaskEvidence({kind:"validated_records",itemCount:2,byteLength:640});
const snapshot=()=>({now,accountAttempts:0,deviceAttempts:0,leaseActive:false,secondaryAllowed:true,diagnosticProvider:"auto",
 cloudflare:{reservedUnits:20,blockedUntil:0,analyticsReadStatus:"ok",analyticsReadAt:now,observedDay:day,observedNeurons:12},
 groq:{dayReservedTokens:0,minuteReservedTokens:0,minuteRequests:0,retryAt:0,minuteTokens:null,dayRequests:null}});
const context=(s=snapshot(),requestConsent=true,signal)=>({
 gate:{admissionSnapshot:async()=>s},deviceId:"a".repeat(64),credential:"synthetic-credential",
 requestConsent,now,remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000,signal
});
const preparer=(resolveEvidence=async()=>evidence())=>createRoleAwarePreparer({
 minimumCompletionTokens:2048,resolveEvidence,clock:()=>now
});
const rejectsCode=(fn,code)=>assert.rejects(fn,e=>e instanceof ProtocolError&&e.code===code);

test("evidence-backed explicit task uses the Groq-first quality envelope without a Gemma classifier call",async()=>{
 const r=request("ဒီစာရင်းကို စစ်ပေးပါ");
 const prepared=await preparer()(r,context());
 assert.equal(prepared.mode,"adaptive");
 assert.equal(prepared.request.version,r.version);
 assert.equal(prepared.request.requestId,r.requestId);
 assert.equal(prepared.request.taskId,r.taskId);
 assert.deepEqual(prepared.request.messages,r.messages);
 assert.equal(prepared.request.effort,r.effort);
 assert.equal(prepared.routePolicy.preferredProvider,"groq");
 assert.equal(prepared.routePolicy.allowAlternate,true);
 assert.ok(prepared.request.maxTokens>=2048&&prepared.request.maxTokens<=4096);
 assert.ok(prepared.payloads.cloudflare);
 assert.ok(prepared.payloads.groq);
 assert.deepEqual(prepared.payloads.groq.messages.slice(1),r.messages);
 assert.equal(prepared.payloads.groq.reasoning_effort,"medium");
});

test("ordinary conversation stays on Gemma even when validated data is available",async()=>{
 const r=request("ဒီဖိုင်အကြောင်း မင်းဘယ်လိုထင်လဲ");
 const prepared=await preparer()(r,context());
 assert.equal(prepared.routePolicy.preferredProvider,"cloudflare");
 assert.equal(prepared.routePolicy.allowAlternate,true);
});

test("explicit task without validated evidence stays on Gemma to request the missing input",async()=>{
 const prepared=await preparer(async()=>null)(request("ဒီစာရင်းကို စစ်ပေးပါ"),context());
 assert.equal(prepared.routePolicy.preferredProvider,"cloudflare");
});

test("Groq-primary task can proceed with stale Cloudflare analytics but cannot use Cloudflare as an alternate",async()=>{
 const s=snapshot();s.cloudflare.analyticsReadStatus="http_403";
 const prepared=await preparer()(request("ဒီစာရင်းကို စစ်ပေးပါ"),context(s));
 assert.equal(prepared.routePolicy.preferredProvider,"groq");
 assert.equal(prepared.routePolicy.allowAlternate,false);
});

test("Cloudflare-primary conversation fails closed when its required analytics are stale",async()=>{
 const s=snapshot();s.cloudflare.analyticsReadStatus="http_403";
 await rejectsCode(()=>preparer(async()=>null)(request("ဒီဖိုင်အကြောင်း မင်းဘယ်လိုထင်လဲ"),context(s)),"analytics_unavailable");
});

test("owner diagnostic pin overrides the role preference and disables alternate fallback",async()=>{
 const s=snapshot();s.diagnosticProvider="cloudflare";
 const prepared=await preparer()(request("ဒီစာရင်းကို စစ်ပေးပါ"),context(s));
 assert.equal(prepared.routePolicy.preferredProvider,"groq");
 assert.equal(prepared.routePolicy.allowAlternate,false);
});

test("fresh Cloudflare capacity failure may select a consented Groq alternate at the same quality floor",async()=>{
 const s=snapshot();s.cloudflare.reservedUnits=LIMITS.cloudflareDay;
 const prepared=await preparer(async()=>null)(request("ဒီဖိုင်အကြောင်း မင်းဘယ်လိုထင်လဲ"),context(s,true));
 assert.equal(prepared.routePolicy.preferredProvider,"cloudflare");
 assert.equal(prepared.routePolicy.allowAlternate,true);
 assert.ok(prepared.request.maxTokens>=2048);
});

test("unbranded evidence returned by resolver fails closed",async()=>{
 const bad=async()=>({kind:"validated_records",itemCount:2,byteLength:640});
 await rejectsCode(()=>preparer(bad)(request("ဒီစာရင်းကို စစ်ပေးပါ"),context()),"untrusted_task_evidence");
});

test("preparer checks cancellation before resolving task evidence",async()=>{
 let calls=0;const controller=new AbortController();controller.abort();
 const p=preparer(async()=>{calls++;return null;});
 await rejectsCode(()=>p(request("hello"),context(snapshot(),true,controller.signal)),"canceled");
 assert.equal(calls,0);
});

test("preparer requires an explicit resolver and trusted quality floor; legacy adaptive mode is rejected",()=>{
 assert.throws(()=>createRoleAwarePreparer(),e=>e.code==="invalid_request");
 assert.throws(()=>createRoleAwarePreparer({resolveEvidence:async()=>null}),e=>e.code==="invalid_request");
 assert.throws(()=>createRoleAwarePreparer({mode:"adaptive",minimumCompletionTokens:2048,resolveEvidence:async()=>null}),e=>e.code==="invalid_request");
});

test("the offline quality preparer does not silently route unsupported simple or standard profiles through keyword caps",async()=>{
 const p=preparer(async()=>null);
 await rejectsCode(()=>p(request("hello",{effort:"standard",maxTokens:2048}),context()),"budget_insufficient");
});
