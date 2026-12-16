import test from "node:test";
import assert from "node:assert/strict";
import {ProtocolError} from "../protocol.mjs";
import {createLite,route} from "./chat.mjs";
import {createSearch} from "./search.mjs";
import {chunks,index} from "./knowledge.generated.mjs";
const secret="a".repeat(64),env={CHERRY_LITE_ENABLED:"true",FREE_ACCOUNTS_CONFIRMED:"true",DEV_GATEWAY_ENABLED:"true",CHERRY_APP_SECRET:secret,CHERRY_NATIVE_GRANT_SECRET:"b".repeat(64)};
const search=createSearch(chunks,index);
const frame=(delta,finish_reason=null)=>"data: "+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+"\n\n";
const stop=frame({content:"မင်္ဂလာပါရှင့်"})+frame({},"stop")+'data: {"choices":[],"usage":{"prompt_tokens":20,"completion_tokens":12}}\n\ndata: [DONE]\n\n';
const ask=frame({tool_calls:[{index:0,id:"call_x",type:"function",function:{name:"search_cherry",arguments:'{"query":"History Result Update"}'}}]})+frame({},"tool_calls")+'data: [DONE]\n\n';
function client(script,overrides={}){
 const calls=[];let handler=createLite({env:{...env,...overrides},search,open:async(provider,p)=>{
  calls.push({provider,p});const item=script.shift();
  if(item instanceof Error)throw item;
  const b=new TextEncoder().encode(item??stop);return new ReadableStream({start(c){for(let i=0;i<b.length;i+=23)c.enqueue(b.subarray(i,i+23));c.close();}});
 }});
 const request=(body={},token=secret)=>handler(new Request("https://dev.example/v1/lite/chat",{method:"POST",headers:{"Content-Type":"application/json",Authorization:"Bearer "+token},body:JSON.stringify({version:1,requestId:crypto.randomUUID(),messages:[{role:"user",content:"မင်္ဂလာပါ"}],preference:"auto",deep:false,...body})}));
 const status=(token=secret)=>handler(new Request("https://dev.example/v1/lite/status",{headers:{Authorization:"Bearer "+token}}));
 return {request,status,calls};
}
async function events(r){assert.equal(r.status,200);return (await r.text()).trim().split("\n\n").map(x=>JSON.parse(x.slice(6)))}
test("auth, disabled and malformed requests make zero model calls",async()=>{
 for(const flag of ["CHERRY_LITE_ENABLED","FREE_ACCOUNTS_CONFIRMED","DEV_GATEWAY_ENABLED"]){let c=client([],{[flag]:"false"});assert.equal((await c.request()).status,503);assert.equal(c.calls.length,0)}
 let c=client([]);assert.equal((await c.request({},"b".repeat(64))).status,401);
 assert.equal((await c.request({model:"anything"})).status,400);assert.equal(c.calls.length,0)
});
test("literal user intent and optional explicit provider, no extra router call",async()=>{
 assert.equal(route("History Result Update က ဘယ်လိုလဲ","auto"),"cloudflare");
 assert.equal(route("ကိုအောင်အတွက် 30 R10000 ထည့်ပေး","auto"),"groq");
 for(const [preference,provider] of [["auto","cloudflare"],["gemma","cloudflare"],["groq","groq"]]){
  const c=client([stop]),e=await events(await c.request({preference}));
  assert.equal(c.calls.length,1);assert.equal(c.calls[0].provider,provider);
  assert.equal(e.at(-1).status,"complete");assert.ok(e.some(x=>x.type==="text_delta"));
  assert.ok(c.calls[0].p.tools?.length===1);
 }
});
test("server retrieves pinned history, reports search, then returns final answer for either model",async()=>{
 for(const preference of ["gemma","groq"]){
  let c=client([ask,stop]),e=await events(await c.request({preference,messages:[{role:"user",content:"History Result Update စာရင်းပျက်မလား"}]}));
  assert.equal(c.calls.length,2);assert.equal(c.calls[0].provider,c.calls[1].provider);
  const evidence=JSON.parse(c.calls[1].p.messages.at(-1).content).evidence;
  assert.ok(evidence.some(h=>h.doc==="history-recovery"&&h.lines[0]<=8&&8<=h.lines[1]));
  assert.equal(e.filter(e=>e.type==="search"&&e.round===0).length,1);
  assert.equal(e.filter(e=>e.type==="search"&&e.round===1).length,1);assert.equal(e.at(-1).status,"complete");
 }
});
test("fallback once on actual pre-stream provider quota/capacity errors",async()=>{
 for(const preference of ["gemma","groq"]){
  let c=client([new ProtocolError("rate_limited"),stop]),e=await events(await c.request({preference}));
  assert.equal(e.at(-1).status,"complete");assert.notEqual(c.calls[0].provider,c.calls[1].provider);
 }
 let c=client([new ProtocolError("quota_exhausted"),new ProtocolError("rate_limited")]),e=await events(await c.request());
 assert.equal(e.at(-1).type,"error");assert.equal(c.calls.length,2);
});
test("partial output is not replayed; repeated query never loops",async()=>{
 let c=client([frame({content:"partial"})]),e=await events(await c.request());assert.equal(e.at(-1).type,"error");assert.equal(e.at(-1).partial,true);assert.equal(c.calls.length,1);
 c=client([ask,ask,stop]);e=await events(await c.request());assert.equal(e.at(-1).code,"repeat_search");assert.equal(c.calls.length,2)
});
test("unapproved functions and modified tool calls are rejected; no invented action",async()=>{
 for(const response of [ask.replace("search_cherry","save_transaction"),ask.replace("History Result Update","anything").replace('tool_calls"}','stop"}')]){
  const c=client([response]),e=await events(await c.request());assert.equal(e.at(-1).type,"error");assert.equal(c.calls.length,1);
 }
});
test("all pinned docs loaded; unknown doc and exact range lookup",()=>{
 assert.equal(chunks.length,637);assert.equal(new Set(chunks.map(c=>c.doc)).size,53);
 assert.deepEqual(search({query:"anything",document:"../private"}),[]);
 const found=search({query:"more",document:"history-recovery",line:12});assert.equal(found.length,1);assert.ok(found[0].lines[0]<=12&&found[0].lines[1]>=12);
 assert.ok(search({query:"History Result Update"}).some(x=>x.doc==="history-recovery"));
 assert.ok(search({query:"myanmar glossary",document:"myanmar-domain-glossary"}).every(x=>x.doc==="myanmar-domain-glossary"));
});

test("authenticated connection check does not invoke either provider",async()=>{
 const c=client([]);assert.equal((await c.status("b".repeat(64))).status,401);
 assert.deepEqual(await (await c.status()).json(),{status:"ready",version:2});assert.equal(c.calls.length,0);
});


test("real reported History questions receive pinned evidence before either model answers, without extra inference",async()=>{
 const original="History Result Update ကို ပထမအကြိမ်နှိပ်တာနဲ့ နောက်ထပ်နှိပ်တာ ဘာကွာလဲ။ ရှိပြီးသားစာရင်းတွေ ပျက်သွားနိုင်လား။";
 const follow="ဒါဆို ငါ App ကို သုံးရက်လောက် မဖွင့်ဘဲ ပြန်ဖွင့်ရင်ကော ဘယ်လိုလုပ်ရမလဲ။";
 const prior=[{role:"user",content:"မင်းက ဘာတွေ လုပ်ပေးနိုင်လဲ"},{role:"assistant",content:"App help"}];
 for(const preference of ["gemma","groq"]){
  for(const messages of [[...prior,{role:"user",content:original}],[...prior,{role:"user",content:original},{role:"assistant",content:"Incorrect generic overwrite advice."},{role:"user",content:follow}]]){
   const c=client([stop]),e=await events(await c.request({messages,preference}));
   assert.equal(c.calls.length,1);
   const prompt=c.calls[0].p.messages[0].content;
   assert.match(prompt,/first successful update fills archive weekdays/);
   assert.match(prompt,/through yesterday/);
   assert.match(prompt,/Existing winner or manual lock/);
   assert.ok(e.some(x=>x.type==="search"&&x.documents.includes("history-recovery")));
   assert.match(prompt,/Never answer these questions from generic app assumptions/);
   assert.equal(e.at(-1).status,"complete");
  }
 }
});
test("plain conversation does not preselect knowledge; old version never advertises native functions",async()=>{
 const c=client([stop]),e=await events(await c.request());
 assert.equal(c.calls.length,1);assert.ok(!e.some(x=>x.type==="search"));
 assert.deepEqual(c.calls[0].p.tools.map(t=>t.function.name),["search_cherry"]);
});
test("direct native count hands off before inference; signed continuation binds exact question and returns actual zero",async()=>{
 for(const preference of ["gemma","groq"]){
  const c=client([stop]);const b={version:2,requestId:crypto.randomUUID(),preference,messages:[{role:"user",content:"ငါ့ App ထဲမှာ လက်ရှိ ဒိုင်ဘယ်နှယောက်ရှိလဲ စစ်ပေးပါ။"}]};
  const e=await events(await c.request(b)),read=e.at(-1);
  assert.equal(read.type,"native_read");assert.equal(read.scope,"agents");assert.equal(c.calls.length,0);
  const nativeResult={scope:"agents",status:"ok",agents:0};
  assert.equal((await c.request({...b,grant:read.grant+"x",nativeResult})).status,400);
  assert.equal((await c.request({...b,messages:[{role:"user",content:"changed"}],grant:read.grant,nativeResult})).status,400);
  assert.equal((await c.request({...b,grant:read.grant,nativeResult:{...nativeResult,agents:-1}})).status,400);
  assert.equal(c.calls.length,0);
  const f=await events(await c.request({...b,grant:read.grant,nativeResult}));
  assert.equal(c.calls.length,1);assert.ok(f.some(x=>x.type==="native_result"&&x.status==="ok"));
  assert.match(c.calls[0].p.messages[0].content,/"agents":0/);
  assert.ok(!c.calls[0].p.tools?.some(t=>t.function.name==="read_directory_count"));
  assert.equal(f.at(-1).status,"complete");
 }
});
test("model chooses native read for a broader request; unavailable does not become zero",async()=>{
 const choose=frame({tool_calls:[{index:0,id:"read_x",type:"function",function:{name:"read_directory_count",arguments:'{"scope":"customers"}'}}]})+frame({},"tool_calls")+'data: [DONE]\n\n';
 for(const preference of ["gemma","groq"]){
  const c=client([choose,stop]),b={version:2,requestId:crypto.randomUUID(),preference,messages:[{role:"user",content:"Please review the app directory"}]};
  const e=await events(await c.request(b));
  assert.equal(e.at(-1).type,"native_read");assert.ok(c.calls[0].p.tools.some(t=>t.function.name==="read_directory_count"));
  const f=await events(await c.request({...b,grant:e.at(-1).grant,nativeResult:{scope:"customers",status:"unavailable"}}));
  assert.ok(f.some(x=>x.type==="native_result"&&x.status==="unavailable"));
  assert.deepEqual(JSON.parse(c.calls[1].p.messages.at(-1).content),{scope:"customers",status:"unavailable"});
  assert.equal(f.at(-1).status,"complete");
 }
});

test("native protocol fails closed if its independent server-only signing secret is missing",async()=>{
 const c=client([],{CHERRY_NATIVE_GRANT_SECRET:""});
 assert.deepEqual(await (await c.status()).json(),{status:"ready",version:1});
 assert.equal((await c.request({version:2})).status,400);assert.equal(c.calls.length,0);
 const e=await events(await c.request({version:1}));assert.equal(e.at(-1).status,"complete");
});
