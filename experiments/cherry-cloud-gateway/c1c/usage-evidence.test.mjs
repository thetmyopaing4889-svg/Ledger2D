import test from "node:test";
import assert from "node:assert/strict";
import {inspectTerminalUsage} from "./usage-evidence.mjs";
const enc=new TextEncoder();
const req={version:1,requestId:"usage_evidence_req_001",taskId:"usage_evidence_task_001",
 messages:[{role:"user",content:"Synthetic test question"}],effort:"complex",maxTokens:4096};
const frame=obj=>"data: "+JSON.stringify(obj)+"\n\n";
const delta=(content="Synthetic answer")=>frame({choices:[{index:0,delta:{content},finish_reason:null}]});
const finish=(reason="stop",extra={})=>frame({choices:[{index:0,delta:{},finish_reason:reason}],...extra});
const counts=(p=77,c=1024)=>({prompt_tokens:p,completion_tokens:c,total_tokens:p+c});
const final=u=>frame({choices:[],usage:u});
const cfFinal=u=>frame({response:"",usage:u});
const done="data: [DONE]\n\n";
async function* chunks(s){
 const bytes=enc.encode(s);
 for(let i=0;i<bytes.length;i+=13)yield bytes.slice(i,i+13);
}
const inspect=(provider,s,opts={})=>inspectTerminalUsage(provider,req,chunks(s),{reservationUnits:38,...opts});
const noCredit=x=>assert.equal(x.downwardReconciliationAllowed,false);

test("CF final summary candidate separates length-limited answer, observed counts and retained charge",async()=>{
 const r=await inspect("cloudflare",delta("မြန်မာစာ")+finish("length")+cfFinal(counts())+done);
 assert.equal(r.answerStatus,"incomplete");assert.equal(r.finishReason,"length");
 assert.equal(r.evidenceStatus,"terminal_candidate");assert.equal(r.terminalSource,"cloudflare_final_summary");
 assert.deepEqual(r.reportedTokens,{inputTokens:77,outputTokens:1024});
 assert.equal(r.reportedDerivedUnits,29);assert.equal(r.illustrativeConservativeUnits,38);
 assert.equal(r.reservationUnits,38);noCredit(r);
 assert.ok(!JSON.stringify(r).includes("မြန်မာစာ"));
});
test("Groq empty-choice final report agrees with intermediate counts; reasoning not added twice",async()=>{
 const u={...counts(200,500),completion_tokens_details:{reasoning_tokens:300},prompt_tokens_details:{cached_tokens:50}};
 const s=frame({choices:[{delta:{content:"Synthetic",reasoning:"PRIVATE_REASONING"},finish_reason:null}],usage:u})+finish()+final(u)+done;
 const r=await inspect("groq",s,{reservationUnits:2000});
 assert.equal(r.answerStatus,"complete");assert.equal(r.evidenceStatus,"terminal_candidate");
 assert.equal(r.terminalSource,"empty_choices_final_summary");assert.equal(r.usageObservations,2);
 assert.equal(r.reportedDerivedUnits,700);assert.equal(r.illustrativeConservativeUnits,2000);noCredit(r);
 assert.ok(!JSON.stringify(r).includes("PRIVATE_REASONING"));
});
test("Groq finish-associated x_groq report is separately labelled",async()=>{
 const r=await inspect("groq",delta()+finish("stop",{x_groq:{usage:counts(20,30)}})+done);
 assert.equal(r.evidenceStatus,"terminal_candidate");assert.equal(r.terminalSource,"groq_finish_associated");
 assert.equal(r.illustrativeConservativeUnits,50);noCredit(r);
});
test("CF OpenAI-style final summary shape is also a candidate",async()=>{
 const r=await inspect("cloudflare",delta()+finish()+final(counts(66,233))+done);
 assert.equal(r.evidenceStatus,"terminal_candidate");assert.equal(r.reportedDerivedUnits,7);noCredit(r);
});
test("different intermediate and terminal counts remain conflict, even if v1 accepts last",async()=>{
 const r=await inspect("cloudflare",delta()+finish()+final(counts(30,11))+cfFinal(counts(31,12))+done);
 assert.equal(r.answerStatus,"complete");assert.equal(r.evidenceStatus,"conflicting_usage");
 assert.deepEqual(r.reportedTokens,{inputTokens:31,outputTokens:12});
 assert.equal(r.terminalSource,null);assert.equal(r.illustrativeConservativeUnits,38);noCredit(r);
});
test("same repeated terminal summary cannot qualify",async()=>{
 const r=await inspect("groq",delta()+finish()+final(counts(20,30))+final(counts(20,30))+done);
 assert.equal(r.answerStatus,"complete");assert.equal(r.evidenceStatus,"duplicate_terminal");
 assert.equal(r.terminalCandidates,2);noCredit(r);
 const cf=await inspect("cloudflare",delta()+finish()+cfFinal(counts())+cfFinal(counts())+done);
 assert.equal(cf.evidenceStatus,"stream_error");assert.equal(cf.metadataIssue,"duplicate_terminal");noCredit(cf);
});
test("intermediate-only, missing and wrong totals never qualify",async()=>{
 const r=await inspect("groq",frame({choices:[{delta:{content:"x"},finish_reason:null}],usage:counts(10,20)})+finish()+done);
 assert.equal(r.evidenceStatus,"intermediate_only");assert.equal(r.reportedDerivedUnits,30);noCredit(r);
 const m=await inspect("groq",delta()+finish()+done);
 assert.equal(m.evidenceStatus,"missing_usage");assert.equal(m.reportedTokens,null);noCredit(m);
 for(const u of [{prompt_tokens:-1,completion_tokens:2},{...counts(10,20),total_tokens:31},counts(10000001,2)]){
  const invalid=await inspect("groq",delta()+finish()+final(u)+done);
  assert.equal(invalid.evidenceStatus,"invalid_usage");noCredit(invalid);
 }
});
test("unknown finish, no visible stop answer, and legacy remain unverified",async()=>{
 for(const s of [delta()+finish("tool_calls")+final(counts())+done,finish()+final(counts())+done]){
  const r=await inspect("groq",s);assert.equal(r.evidenceStatus,"unverified_terminal");noCredit(r);
 }
 const r=await inspectTerminalUsage("cloudflare",{...req,effort:"simple",maxTokens:512},chunks(frame({response:"x",usage:counts()})+done),{reservationUnits:38});
 assert.equal(r.answerStatus,"incomplete");assert.equal(r.evidenceStatus,"unverified_terminal");noCredit(r);
});
test("missing DONE, unframed event, trailing data, and malformed streams cannot qualify",async()=>{
 for(const s of [delta()+finish()+final(counts()),delta()+finish()+final(counts())+"data: [DONE]",delta()+finish()+final(counts())+done+delta(),delta()+finish()+"data: not_json\n\n"+done]){
  const r=await inspect("groq",s);assert.equal(r.evidenceStatus,"stream_error");
  assert.equal(r.reportedTokens,null);assert.equal(r.illustrativeConservativeUnits,38);noCredit(r);
 }
});
test("cancellation before reads and between events retains reservation without usage evidence",async()=>{
 const c=new AbortController();c.abort();let read=false;
 async function* source(){read=true;yield enc.encode(delta());}
 const early=await inspectTerminalUsage("groq",req,source(),{reservationUnits:38,signal:c.signal});
 assert.equal(early.evidenceStatus,"canceled");assert.equal(read,false);noCredit(early);
 const mid=new AbortController();
 async function* interrupted(){yield enc.encode(delta()+finish()+final(counts()));mid.abort();yield enc.encode(done);}
 const r=await inspectTerminalUsage("groq",req,interrupted(),{reservationUnits:38,signal:mid.signal});
 assert.equal(r.evidenceStatus,"canceled");assert.equal(r.reportedTokens,null);assert.equal(r.illustrativeConservativeUnits,38);noCredit(r);
});
test("untrusted caller inputs do not produce a synthetic usage receipt",async()=>{
 await assert.rejects(()=>inspectTerminalUsage("other",req,chunks(done),{reservationUnits:38}),e=>e.code==="invalid_request");
 await assert.rejects(()=>inspect("groq",done,{reservationUnits:-1}),e=>e.code==="invalid_request");
});
