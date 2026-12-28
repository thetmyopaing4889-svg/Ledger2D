import test from "node:test";
import assert from "node:assert/strict";
import {trial,tpmEvidence} from "./groq-trial.mjs";

const tpm="Request too large for model in organization PRIVATE on tokens per minute (TPM): Limit 8000, Requested 9145. PRIVATE";
const tooLarge=(message=tpm,status=413)=>Response.json({error:{message}},{status});
const fixture={key:"ascii",menu:"compact"};
const reply=(name,args,input)=>{
 const data=obj=>"data: "+JSON.stringify(obj)+"\n\n";
 const call={index:0,id:"c_"+name,type:"function",function:{name,arguments:JSON.stringify(args)}};
 const frame=(delta,finish_reason)=>data({choices:[{index:0,delta,finish_reason}]});
 const usage=input?data({choices:[],usage:{prompt_tokens:input,completion_tokens:10,prompt_tokens_details:{cached_tokens:7}}}):"";
 return new Response(frame({tool_calls:[call]},null)+frame({},"tool_calls")+usage+"data: [DONE]\n\n",
  {headers:{"content-type":"text/event-stream","x-ratelimit-limit-tokens":"8000",
   "x-ratelimit-remaining-tokens":"500","x-ratelimit-reset-tokens":"3s"}});
};

test("offline full and compact run the same six conversations with direct and discovery paths",async()=>{
 for(const key of ["count","ascii","myanmar","words","correction","rates"])for(const discover of [false,true]){
  const [a,b]=await Promise.all(["full","compact"].map(menu=>trial({key,menu,discover})));
  for(const row of [a,b]){
   assert.equal(row.mode,"offline");
   assert.ok(row.verified);
   assert.equal(row.discovery,Number(discover));
   assert.equal(row.receipts,key==="rates"?2:1);
   assert.equal(row.attempts.length,row.receipts+row.discovery);
   assert.equal(row.totalTokens,null);
  }
  assert.ok(b.payloadBytes<a.payloadBytes);
 }
});

test("identical input, roles, visible tool names and response allowance, Groq 413 alone cannot pass",async()=>{
 const messages=[];
 for(const menu of ["full","compact"]){
  const transport=async(url,init)=>{
   assert.equal(url,"https://api.groq.com/openai/v1/chat/completions");
   assert.equal(init.redirect,"manual");
   const {tools,...rest}=JSON.parse(init.body);
   messages.push([rest,tools.map(t=>t.function.name)]);
   return tooLarge();
  };
  const result=await trial({...fixture,menu,transport});
  assert.equal(result.verified,false);
  assert.equal(result.error,"groq_http_413");
  assert.equal(result.totalTokens,null);
  assert.equal(result.attempts.length,1);
  assert.deepEqual(result.attempts[0].tpm,{limit:8000,requested:9145});
  assert.doesNotMatch(JSON.stringify(result),/PRIVATE|Bearer|ရွှေချယ်ရီ/);
 }
 assert.deepEqual(messages[0],messages[1]);
});

test("413 evidence cannot be inferred from untrusted text, quota, size or non-TPM errors",async()=>{
 for(const r of [tooLarge(tpm,429),tooLarge("rate limit"),tooLarge(tpm.repeat(2)),tooLarge(tpm+"x".repeat(8192)),
  tooLarge(tpm.replace("9145","7000")),tooLarge(tpm.replace("9145","9145.3")),tooLarge(tpm.replace("9145","9145,000")),
  tooLarge(tpm.replace("9145","1234567890")),tooLarge(tpm.replace("TPM","TPD")),new Response(tpm,{status:413}),
  new Response("{",{status:413,headers:{"Content-Type":"application/json"}})]){
  assert.equal(await tpmEvidence(r),null);
 }
});

test("usage across catalogue and native calls counts prompt tokens once, unknown stays unknown",async()=>{
 for(const tokens of [null,114]){
  const responses=[reply("list_cherry_tools",{group:"profiles"},103),reply("read_directory_count",{scope:"both"},tokens)];
  const result=await trial({...fixture,key:"count",transport:async()=>responses.shift()});
  assert.ok(result.verified);
  assert.equal(result.totalTokens,tokens?237:null);
  assert.equal(result.attempts[0].cached,7);
  assert.equal(result.attempts[1].input,tokens);
  assert.equal(result.attempts[1].minuteTokens.limit,8000);
 }
});

test("second request refusal does not pass the comparison on name match alone",async()=>{
 const responses=[reply("read_directory_identity",{kind:"agent",name:"ရွှေချယ်ရီ"},114),tooLarge()];
 const result=await trial({...fixture,key:"rates",transport:async()=>responses.shift()});
 assert.equal(result.receipts,1);
 assert.equal(result.verified,false);
 assert.equal(result.error,"groq_http_413");
 assert.equal(result.totalTokens,null);
 assert.equal(result.attempts.length,2);
});

test("unexpected tool scope, auth refusal or uncertain transport never produces verified data",async()=>{
 for(const transport of [async()=>reply("read_directory_count",{scope:"agents"},99),
  async()=>new Response("PRIVATE",{status:401}),async()=>{throw Error("PRIVATE")}]){
  const result=await trial({...fixture,key:"count",transport});
  assert.equal(result.verified,false);
  assert.equal(result.receipts,0);
  assert.equal(result.attempts.length,1);
  assert.doesNotMatch(JSON.stringify(result),/PRIVATE/);
 }
});

test("no script-controlled discovery, credential injection or unknown prompts in live mode",async()=>{
 for(const extra of [{discover:true},{transport:()=>{}},{key:"__proto__"},{menu:"other"}])
  await assert.rejects(trial({...fixture,live:true,...extra}));
});
