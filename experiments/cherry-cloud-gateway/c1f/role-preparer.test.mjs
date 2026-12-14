import test from "node:test";
import assert from "node:assert/strict";
import {ProtocolError} from "../protocol.mjs";
import {createValidatedTaskEvidence} from "../c1e/role-router.mjs";
import {createRoleAwarePreparer} from "./role-preparer.mjs";

const request=(content,overrides={})=>({
 version:1,requestId:"role_prep_request_0001",taskId:"role_prep_task_0001",
 messages:[{role:"user",content}],maxTokens:512,effort:"simple",...overrides
});
const evidence=()=>createValidatedTaskEvidence({kind:"validated_records",itemCount:2,byteLength:640});
const rejectsCode=async(fn,code)=>assert.rejects(fn,e=>e instanceof ProtocolError&&e.code===code);

test("role-aware preparer passes an explicit evidence-backed task directly to Groq policy",async()=>{
 const preparer=createRoleAwarePreparer({mode:"fixed",resolveEvidence:async()=>evidence()});
 const r=request("ဒီစာရင်းကို စစ်ပေးပါ");
 const prepared=await preparer(r,{requestConsent:true});
 assert.equal(prepared.mode,"fixed");
 assert.deepEqual(prepared.request,r);
 assert.equal(prepared.routePolicy.preferredProvider,"groq");
 assert.equal(prepared.routePolicy.allowAlternate,true);
 assert.ok(prepared.payloads.cloudflare);
 assert.ok(prepared.payloads.groq);
 assert.deepEqual(prepared.payloads.groq.messages.slice(1),r.messages);
});

test("ordinary conversation stays on Gemma even if validated data happens to be present",async()=>{
 const preparer=createRoleAwarePreparer({mode:"fixed",resolveEvidence:async()=>evidence()});
 const prepared=await preparer(request("ဒီဖိုင်အကြောင်း မင်းဘယ်လိုထင်လဲ"),{requestConsent:true});
 assert.equal(prepared.routePolicy.preferredProvider,"cloudflare");
 assert.equal(prepared.routePolicy.allowAlternate,true);
});

test("task request without evidence stays on Gemma so it can ask for the missing input",async()=>{
 const preparer=createRoleAwarePreparer({mode:"fixed",resolveEvidence:async()=>null});
 const prepared=await preparer(request("ဒီစာရင်းကို စစ်ပေးပါ"),{requestConsent:true});
 assert.equal(prepared.routePolicy.preferredProvider,"cloudflare");
});

test("unbranded evidence returned by resolver fails closed",async()=>{
 const preparer=createRoleAwarePreparer({mode:"fixed",resolveEvidence:async()=>({
  kind:"validated_records",itemCount:2,byteLength:640
 })});
 await rejectsCode(()=>preparer(request("ဒီစာရင်းကို စစ်ပေးပါ"),{requestConsent:true}),"untrusted_task_evidence");
});

test("preparer checks cancellation before resolving task evidence",async()=>{
 let calls=0;const controller=new AbortController();controller.abort();
 const preparer=createRoleAwarePreparer({mode:"fixed",resolveEvidence:async()=>{calls++;return null;}});
 await rejectsCode(()=>preparer(request("hello"),{signal:controller.signal}),"canceled");
 assert.equal(calls,0);
});

test("preparer requires an explicit server-side evidence resolver and known mode",()=>{
 assert.throws(()=>createRoleAwarePreparer({mode:"adaptive"}),e=>e.code==="invalid_request");
 assert.throws(()=>createRoleAwarePreparer({mode:"automatic",resolveEvidence:async()=>null}),e=>e.code==="invalid_request");
});
