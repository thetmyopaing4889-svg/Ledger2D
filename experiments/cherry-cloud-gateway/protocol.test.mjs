import test from "node:test";
import assert from "node:assert/strict";
import {MODELS,validateRequest,buildPayload,canFallback,classifyHttp,classifyCloudflareError,ssePayloads,normalizeStream} from "./protocol.mjs";
const req={version:1,requestId:"request_test_0001",taskId:"task_test_0000001",messages:[{role:"user",content:"မင်္ဂလာပါ"}],maxTokens:512,effort:"simple"};
const enc=new TextEncoder();
async function* bytes(s,step=1){const a=enc.encode(s);for(let i=0;i<a.length;i+=step)yield a.slice(i,i+step);}
async function collect(it){const a=[];for await(const x of it)a.push(x);return a;}
const frame=x=>"data: "+JSON.stringify(x)+"\r\n\r\n";
const done="data: [DONE]\r\n\r\n";
const chunk=(delta,finish_reason=null)=>frame({choices:[{index:0,delta,finish_reason}]});
test("pins selected providers, rejects arbitrary model/tools/system/role",()=>{
  assert.equal(buildPayload("groq",req).model,MODELS.groq);
  assert.equal(buildPayload("groq",req).include_reasoning,false);
  assert.deepEqual(buildPayload("groq",req).stream_options,{include_usage:true});
  assert.equal(buildPayload("cloudflare",req).chat_template_kwargs.enable_thinking,false);
  assert.equal(buildPayload("cloudflare",{...req,effort:"complex"}).chat_template_kwargs.enable_thinking,true);
  assert.equal(buildPayload("groq",{...req,effort:"complex"}).reasoning_effort,"medium");
  for(const extra of [{model:"other"},{provider:"groq"},{routePolicy:{preferredProvider:"groq",allowAlternate:true}},{tools:[]},{messages:[{role:"system",content:"x"}]},{maxTokens:Infinity},{effort:"huge"},{version:2}])
    assert.throws(()=>validateRequest({...req,...extra}));
  assert.throws(()=>buildPayload("other",req));
});
test("history preserved across providers, validates ordering and UTF8 byte bound",()=>{
  const history=[...req.messages,{role:"assistant",content:"ချယ်ရီ"},{role:"user",content:"မှတ်မိလား"}];
  assert.deepEqual(buildPayload("cloudflare",{...req,messages:history}).messages,
    buildPayload("groq",{...req,messages:history}).messages);
  assert.throws(()=>validateRequest({...req,messages:[{role:"user",content:"က".repeat(3000)}]}));
  assert.throws(()=>validateRequest({...req,messages:[...req.messages,...req.messages,...req.messages]}));
});
test("only classified primary failures before content and with consent may fallback",()=>{
  const a={provider:"cloudflare",code:"quota_exhausted",secondaryAllowed:true};
  assert.equal(canFallback(a),true);
  for(const x of [{visible:true},{toolStarted:true},{canceled:true},{secondaryAllowed:false},{provider:"groq"},{code:"upstream_auth"},{code:"rate_limited"}])
    assert.equal(canFallback({...a,...x}),false);
  assert.equal(classifyHttp(429),"rate_limited");
  assert.equal(classifyHttp(503),"upstream_unavailable");
});
test("reciprocal fallback requires explicit alternate target and primary consent",()=>{
  const a={provider:"groq",targetProvider:"cloudflare",code:"upstream_unavailable",primaryAllowed:true};
  assert.equal(canFallback(a),true);
  for(const x of [{visible:true},{toolStarted:true},{canceled:true},{primaryAllowed:false},
    {code:"rate_limited"},{code:"upstream_transport_unknown"},{targetProvider:"groq"}]){
    assert.equal(canFallback({...a,...x}),false);
  }
  assert.equal(canFallback({provider:"groq",code:"upstream_unavailable",primaryAllowed:true}),false);
});

test("SSE handles split UTF8 and CRLF, comments and multi-line data",async()=>{
  assert.deepEqual(await collect(ssePayloads(bytes(": comment\r\ndata: မြန်မာ\r\ndata: စာ\r\n\r\n"))),["မြန်မာ\nစာ"]);
});
for(const provider of Object.keys(MODELS)){
  test(provider+" text streaming excludes reasoning, requires valid finish and done",async()=>{
    const s=chunk({reasoning:"private"})+chunk({content:"ချယ်ရီ"})+
      chunk({},"stop")+frame({choices:[],usage:{prompt_tokens:10,completion_tokens:5}})+done;
    const events=await collect(normalizeStream(provider,req,bytes(s)));
    assert.deepEqual(events.map(x=>x.type),["start","text_delta","usage","finish"]);
    assert.equal(events[1].text,"ချယ်ရီ");
    assert.equal(events[2].inputTokens,10);
    assert.equal(events.at(-1).status,"complete");
    assert.equal(JSON.stringify(events).includes("private"),false);
  });
}
test("unframed, malformed, missing done and tool fragments never complete",async()=>{
  for(const s of [
    chunk({content:"x"})+chunk({},"stop"),
    "data: invalid\n\n"+done,
    "data: "+JSON.stringify({choices:[{delta:{content:"x"}}]}),
    chunk({tool_calls:[{index:0,function:{arguments:"{"}}]})+done
  ]){
    const events=await collect(normalizeStream("groq",req,bytes(s,7)));
    assert.equal(events.at(-1).type,"error");
    assert.equal(events.some(x=>x.status==="complete"),false);
  }
});
test("partial and length are not successful answers; legacy finish explicitly unknown",async()=>{
  const partial=await collect(normalizeStream("groq",req,bytes(chunk({content:"x"}))));
  assert.equal(partial.at(-1).partial,true);
  const truncated=await collect(normalizeStream("groq",req,bytes(chunk({content:"x"},"length")+done)));
  assert.equal(truncated.at(-1).status,"incomplete");
  const legacy=await collect(normalizeStream("cloudflare",req,bytes(frame({response:"ချယ်ရီ"})+done)));
  assert.equal(legacy.at(-1).reason,"unverified_terminal");
  const empty=await collect(normalizeStream("groq",req,bytes(chunk({reasoning:"private"},"stop")+done)));
  assert.equal(empty.at(-1).status,"incomplete");
});

test("Cloudflare internal errors distinguish daily quota, capacity and timeout",()=>{
  assert.equal(classifyCloudflareError({code:3036}),"quota_exhausted");
  assert.equal(classifyCloudflareError({code:"3040"}),"upstream_capacity");
  assert.equal(classifyCloudflareError({cause:{code:3007}}),"upstream_timeout");
  assert.equal(classifyCloudflareError({error:{code:3008}}),"canceled");
  assert.equal(classifyCloudflareError({status:429}),"rate_limited");
  assert.equal(classifyCloudflareError(new Error("unknown")),null);
});
test("Groq final usage chunk with empty choices is accepted before DONE",async()=>{
  const s=chunk({content:"သုံးစွဲမှု"})+chunk({},"stop")+
    frame({choices:[],usage:{prompt_tokens:31,completion_tokens:12}})+done;
  const events=await collect(normalizeStream("groq",req,bytes(s,5)));
  assert.equal(events.at(-2).type,"usage");
  assert.equal(events.at(-2).inputTokens,31);
  assert.equal(events.at(-2).outputTokens,12);
  assert.equal(events.at(-1).status,"complete");
});

test("Cloudflare observed Gemma final empty response usage summary preserves one answer",async()=>{
 const summary=frame({response:"",usage:{prompt_tokens:31,completion_tokens:12,total_tokens:43,neurons:1.0}});
 const s=chunk({role:"assistant",reasoning_content:"",content:"ချယ်ရီ"})+chunk({content:" စမ်းသပ်ချက်"})+
   chunk({reasoning_content:""},"stop")+frame({choices:[],usage:{prompt_tokens:30,completion_tokens:11}})+summary+done;
 const e=await collect(normalizeStream("cloudflare",req,bytes(s,3)));
 assert.deepEqual(e.map(x=>x.type),["start","text_delta","text_delta","usage","finish"]);
 assert.equal(e.filter(x=>x.type==="text_delta").map(x=>x.text).join(""),"ချယ်ရီ စမ်းသပ်ချက်");
 assert.equal(e.at(-2).inputTokens,31);assert.equal(e.at(-2).outputTokens,12);
 assert.equal(e.at(-1).status,"complete");
 const length=await collect(normalizeStream("cloudflare",req,bytes(chunk({content:"x"},"length")+summary+done)));
 assert.equal(length.at(-1).status,"incomplete");
 assert.equal(length.at(-1).reason,"length");
});
test("Cloudflare final summary is not a format-switch or completion bypass",async()=>{
 const usage={prompt_tokens:10,completion_tokens:5};
 const prefix=chunk({content:"x"}),stop=chunk({},"stop"),summary=frame({response:"",usage});
 for(const s of [prefix+summary+done,prefix+stop+frame({response:"extra",usage})+done,
   prefix+stop+frame({response:"",usage,tool_calls:[]})+done,
   prefix+stop+frame({response:"",usage:{prompt_tokens:-1,completion_tokens:5}})+done,
   prefix+stop+summary+summary+done,prefix+stop+summary+chunk({content:"extra"})+done,
   prefix+stop+summary]){
   const e=await collect(normalizeStream("cloudflare",req,bytes(s,7)));
   assert.equal(e.at(-1).type,"error");assert.equal(e.at(-1).partial,true);
   assert.ok(!e.some(x=>x.status==="complete"));
 }
 const wrongProvider=await collect(normalizeStream("groq",req,bytes(prefix+stop+summary+done)));
 assert.equal(wrongProvider.at(-1).type,"error");
});

test("quality effort tiers preserve legacy requests and pin bounded reasoning",()=>{
 for(const [effort,maxTokens,thinking,reasoning] of [["simple",512,false,"low"],["standard",2048,false,"low"],["complex",4096,true,"medium"],["deep",8192,true,"high"]]){
  const r={...req,effort,maxTokens};
  assert.equal(buildPayload("cloudflare",r).max_completion_tokens,maxTokens);
  assert.equal(buildPayload("cloudflare",r).chat_template_kwargs.enable_thinking,thinking);
  assert.equal(buildPayload("groq",r).max_completion_tokens,maxTokens);
  assert.equal(buildPayload("groq",r).reasoning_effort,reasoning);
 }
 assert.equal(validateRequest({...req,maxTokens:2048}).maxTokens,2048);
 assert.equal(validateRequest({...req,effort:"complex",maxTokens:512}).maxTokens,512);
 for(const [effort,maxTokens] of [["simple",2049],["standard",2049],["complex",4097],["deep",8193],["deep",63],["toString",512]])assert.throws(()=>validateRequest({...req,effort,maxTokens}));
});

test("Groq cache telemetry opt-in distinguishes zero, unknown, invalid and conflicting usage",async()=>{
 const report=(cached,prompt=100)=>({choices:[],usage:{prompt_tokens:prompt,completion_tokens:5,...(cached===undefined?{}:{prompt_tokens_details:{cached_tokens:cached}})}});
 const prefix=chunk({content:"x"})+chunk({},"stop");
 for(const [provider,enabled,reports,expected] of [
  ["groq",true,[report(64)],64],["groq",true,[report(0)],0],
  ["groq",true,[report(undefined)],undefined],["groq",true,[report(-1)],undefined],
  ["groq",true,[report(101)],undefined],["groq",true,[report("64")],undefined],
  ["groq",true,[report(16.5)],undefined],["groq",true,[report(16),report(16)],16],
  ["groq",true,[report(16),report(32)],undefined],["groq",true,[report(16),report(16,200)],undefined],
  ["groq",true,[report(16),report(undefined)],undefined],
  ["cloudflare",true,[report(64)],undefined],["groq",false,[report(64)],undefined]
 ]){
  const out=await collect(normalizeStream(provider,req,bytes(prefix+reports.map(frame).join("")+done),null,enabled));
  assert.equal(out.at(-1).status,"complete");
  const u=out.find(e=>e.type==="usage");assert.equal(u.status,"actual");
  assert.equal(u.cachedInputTokens,expected);
 }
});
