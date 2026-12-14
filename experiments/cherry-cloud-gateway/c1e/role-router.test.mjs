import test from "node:test";
import assert from "node:assert/strict";
import {ProtocolError} from "../protocol.mjs";
import {routeRole,createValidatedTaskEvidence,createRegisteredNativeAction} from "./role-router.mjs";

const makeRequest=(query,overrides={})=>({
 version:1,requestId:"role_route_request_0001",taskId:"role_route_task_0001",
 messages:[{role:"user",content:query}],maxTokens:512,effort:"simple",...overrides
});
const evidence=(overrides={})=>createValidatedTaskEvidence({
 kind:"validated_records",itemCount:2,byteLength:640,...overrides
});
const route=(query,options={})=>routeRole({
 request:makeRequest(query),evidence:options.evidence??null,nativeAction:options.nativeAction??null
});
const rejectsCode=(fn,code)=>assert.throws(fn,e=>e instanceof ProtocolError&&e.code===code);

test("ordinary conversation, greeting, advice and complex reasoning stay with Gemma",()=>{
 for(const query of [
  "မင်္ဂလာပါ သူငယ်ချင်း",
  "မင်းဘယ်လိုထင်လဲ",
  "ငါတစ်ခု တိုင်ပင်ချင်တယ်",
  "ဒီပြဿနာကို ဘယ်လိုဖြေရှင်းသင့်လဲ",
  "Backup နဲ့ Sync ရဲ့ အားသာချက်၊ အားနည်းချက်၊ အန္တရာယ်တွေကို အသေးစိတ်နှိုင်းယှဉ်ရှင်းပြပါ",
  "စာရင်းစစ်တာ ဘယ်လိုလုပ်လဲ",
  "How do I compare two files?",
  "What is the difference between these two records?"
 ]){
  const r=route(query,{evidence:evidence()});
  assert.equal(r.lane,"conversation",query);
  assert.equal(r.providerPreference,"cloudflare",query);
  assert.equal(r.minimumModelCalls,1,query);
  assert.equal(r.maximumModelCalls,1,query);
 }
});

test("complexity, digits and a filename alone never force a Groq task",()=>{
 for(const query of [
  "ဒီအကြောင်းကို အဆင့်ဆင့်စဉ်းစားပြီး အကြံပေးပါ",
  "၁၂၃၄၅၆ ကို ဘယ်လိုတွက်ရမလဲ",
  "ledger.csv ဆိုတာ ဘာလဲ",
  "Please explain how CSV validation works"
 ]){
  const r=route(query,{evidence:evidence({kind:"attached_file"})});
  assert.equal(r.lane,"conversation",query);
 }
});

test("explicit data-check request with validated evidence routes directly to Groq",()=>{
 const r=route("ဒီစာရင်းကို စစ်ပေးပါ",{evidence:evidence()});
 assert.equal(r.lane,"task");
 assert.equal(r.providerPreference,"groq");
 assert.equal(r.reason,"explicit_task_with_validated_evidence");
 assert.equal(r.taskKind,"record_check");
 assert.equal(r.taskId,"role_route_task_0001");
 assert.equal(r.resultMode,"direct_result");
 assert.equal(r.gemmaFollowUp,"none");
 assert.equal(r.minimumModelCalls,1);
 assert.equal(r.maximumModelCalls,1);
 assert.equal(r.executionStatus,"not_dispatched_by_router");
 assert.equal(r.admissionAuthority,"SecurityGate.begin");
});

test("explicit record comparison routes directly to Groq with no Gemma rewrite",()=>{
 const r=route("ဒီစာရင်းနှစ်ခုကို တိုက်စစ်ပေးပါ",{evidence:evidence()});
 assert.equal(r.lane,"task");
 assert.equal(r.providerPreference,"groq");
 assert.equal(r.taskKind,"data_compare");
 assert.equal(r.resultMode,"direct_result");
 assert.equal(r.gemmaFollowUp,"none");
 assert.equal(r.minimumModelCalls,1);
 assert.equal(r.maximumModelCalls,1);
});

test("structured transformation and multi-step tasks route only with validated evidence",()=>{
 const transform=route("ဒီ CSV data ကို JSON ပြောင်းပေးပါ",{evidence:evidence({kind:"attached_file"})});
 assert.equal(transform.lane,"task");
 assert.equal(transform.taskKind,"data_transform");
 assert.equal(transform.maximumModelCalls,1);
 const multi=route("ဒီ records တွေကို အဆင့်ဆင့်လုပ်ဆောင်ပြီး အပြီးသတ်ပေးပါ",{evidence:evidence()});
 assert.equal(multi.lane,"task");
 assert.equal(multi.taskKind,"structured_multistep");
});

test("explicit task with requested explanation makes Gemma follow-up optional, never mandatory",()=>{
 const r=route("ဒီစာရင်းကို စစ်ပေးပြီး ဘာကြောင့်ကွာလဲ ရှင်းပြပါ",{evidence:evidence()});
 assert.equal(r.lane,"task");
 assert.equal(r.providerPreference,"groq");
 assert.equal(r.resultMode,"task_result_with_optional_explanation");
 assert.equal(r.gemmaFollowUp,"optional_only_after_success");
 assert.equal(r.minimumModelCalls,1);
 assert.equal(r.maximumModelCalls,2);
});

test("task-like command without validated evidence stays conversational and asks for evidence",()=>{
 const r=route("ဒီစာရင်းကို စစ်ပေးပါ");
 assert.equal(r.lane,"conversation");
 assert.equal(r.providerPreference,"cloudflare");
 assert.equal(r.reason,"task_evidence_missing");
 assert.equal(r.clarification,"request_required_evidence");
});

test("validated evidence without an explicit work request stays conversational",()=>{
 const r=route("ဒီဖိုင်အကြောင်း မင်းဘယ်လိုထင်လဲ",{evidence:evidence({kind:"attached_file"})});
 assert.equal(r.lane,"conversation");
 assert.equal(r.reason,"no_unambiguous_explicit_task_intent");
});

test("how-to questions do not become task dispatch just because an action verb appears",()=>{
 for(const query of [
  "စာရင်းစစ်ပေးနည်း ဘယ်လိုလဲ",
  "How do I check this file?",
  "How to compare these records?"
 ]){
  const r=route(query,{evidence:evidence()});
  assert.equal(r.lane,"conversation",query);
 }
});

test("explicit task with attached data but no explanatory wording can return a direct result",()=>{
 const r=route("Please compare these two files and list duplicate rows",{evidence:evidence({kind:"attached_file",itemCount:2,byteLength:2048})});
 assert.equal(r.lane,"task");
 assert.equal(r.resultMode,"direct_result");
 assert.equal(r.gemmaFollowUp,"none");
 assert.equal(r.maximumModelCalls,1);
});

test("native route requires a registered server-side handler and consumes zero model calls",()=>{
 const nativeAction=createRegisteredNativeAction(
  {kind:"arithmetic",handlerId:"native-arithmetic"},
  new Set(["native-arithmetic"])
 );
 const r=route("123 + 456",{nativeAction});
 assert.equal(r.lane,"native");
 assert.equal(r.providerPreference,null);
 assert.equal(r.handlerId,"native-arithmetic");
 assert.equal(r.resultMode,"direct_result");
 assert.equal(r.minimumModelCalls,0);
 assert.equal(r.maximumModelCalls,0);
 assert.equal(r.executionStatus,"not_executed_by_router");
});

test("unregistered native handlers fail closed",()=>{
 rejectsCode(()=>createRegisteredNativeAction(
  {kind:"exact_lookup",handlerId:"ledger-lookup"},
  new Set(["other-handler"])
 ),"native_handler_unavailable");
});

test("raw client-shaped task evidence cannot forge the in-memory server brand",()=>{
 rejectsCode(()=>routeRole({
  request:makeRequest("ဒီစာရင်းကို စစ်ပေးပါ"),
  evidence:{kind:"validated_records",itemCount:2,byteLength:640},
  nativeAction:null
 }),"untrusted_task_evidence");
});

test("raw client-shaped native action cannot forge a registered handler",()=>{
 rejectsCode(()=>routeRole({
  request:makeRequest("စာရင်းကို ဖွင့်ပါ"),
  evidence:null,
  nativeAction:{kind:"exact_lookup",handlerId:"ledger-lookup"}
 }),"untrusted_native_action");
});

test("task evidence factory rejects malformed, empty and oversized evidence",()=>{
 for(const bad of [
  {kind:"unknown",itemCount:1,byteLength:10},
  {kind:"validated_records",itemCount:0,byteLength:10},
  {kind:"validated_records",itemCount:1001,byteLength:10},
  {kind:"validated_records",itemCount:1,byteLength:0},
  {kind:"validated_records",itemCount:1,byteLength:1_000_001},
  {kind:"validated_records",itemCount:1,byteLength:10,extra:true}
 ]){
  rejectsCode(()=>createValidatedTaskEvidence(bad),"invalid_task_evidence");
 }
});

test("router rejects caller-selected provider fields and malformed top-level shape",()=>{
 rejectsCode(()=>routeRole({
  request:makeRequest("hello"),evidence:null,nativeAction:null,provider:"groq"
 }),"invalid_request");
 rejectsCode(()=>routeRole({request:makeRequest("hello"),evidence:null}),"invalid_request");
});

test("both task and native descriptors at once fail closed",()=>{
 const nativeAction=createRegisteredNativeAction(
  {kind:"deterministic_compare",handlerId:"native-compare"},
  new Set(["native-compare"])
 );
 rejectsCode(()=>route("ဒီစာရင်းကို စစ်ပေးပါ",{
  evidence:evidence(),nativeAction
 }),"ambiguous_route_metadata");
});

test("task route retains the canonical task id and does not mutate request or evidence",()=>{
 const request=makeRequest("ဒီစာရင်းကို စစ်ပေးပါ");
 const payload=evidence();
 const before=JSON.stringify({request,payload});
 const r=routeRole({request,evidence:payload,nativeAction:null});
 assert.equal(r.taskId,request.taskId);
 assert.equal(JSON.stringify({request,payload}),before);
 assert.equal(Object.isFrozen(r),true);
});

test("router does not dispatch, call providers, reserve quota or claim execution",()=>{
 const r=route("ဒီစာရင်းကို စစ်ပေးပါ",{evidence:evidence()});
 assert.equal(r.executionStatus,"not_dispatched_by_router");
 assert.equal(r.admissionAuthority,"SecurityGate.begin");
 assert.equal(r.maximumModelCalls,1);
});
