import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {createHandler} from "./gateway.mjs";
import {SecurityGate,reserveEstimateForPayload} from "./security.mjs";
import {ProtocolError} from "./protocol.mjs";
import {devAutoOptions} from "./c1f/dev-auto.mjs";
import {CONTEXT_CORPUS} from "./c1f/context-corpus-pins.mjs";
const flags={DEV_GATEWAY_ENABLED:"true",FREE_ACCOUNTS_CONFIRMED:"true",C1G_AUTO_CHAT_ENABLED:"true",
 CHERRY_COMMUNICATION_V11_ENABLED:"true",CHERRY_COMMUNICATION_V12_ENABLED:"true",CHERRY_COMMUNICATION_V2_ENABLED:"true",
 CHERRY_CONTEXTUAL_KNOWLEDGE_ENABLED:"true",CHERRY_AGENT_PILOT_ENABLED:"true"};
const consent={version:1,cloudflare:true,groq:true,scope:"knowledge-agent-v1"};
const wire=(overrides={})=>({version:5,taskId:crypto.randomUUID(),requestId:crypto.randomUUID(),
 baseBuild:2205,product:"4d17d85097f3f14f0f2f368e1b1e9076797b3255",knowledge:"601b85e74d56ca7a65b93be3b6c4ae8a70487866",
 arm:"agent",provider:"cloudflare",thinking:"off",entries:[],question:"History Result Update ထပ်နှိပ်ရင် စာရင်းပျက်မလား",...overrides});
function chunk(id,i){
 const [start,end]=CONTEXT_CORPUS[id][3][i];
 const text=readFileSync(new URL("../../docs/cherry-knowledge-2205/"+id+".md",import.meta.url)).subarray(start,end).toString();
 return {id,start,text};
}
const history=[2,4,5].map(i=>chunk("history-recovery",i));
const gloss=chunk("myanmar-domain-glossary",1);
const frame=(delta,finish_reason=null)=>"data: "+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+"\n\n";
const usage='data: {"choices":[],"usage":{"prompt_tokens":111,"completion_tokens":14}}\n\ndata: [DONE]\n\n';
const reply=frame({reasoning_content:"hidden",content:"စမ်းသပ် အဖြေ"})+frame({},"stop")+usage;
const query={query:"History Result Update",collection:"knowledge"};
function ask(action=query,name="search_cherry"){
 const x=JSON.stringify(action);
 return frame({tool_calls:[{index:0,id:"call1",type:"function",function:{name,arguments:x.slice(0,5)}}]})+
  frame({tool_calls:[{index:0,function:{arguments:x.slice(5)}}]})+frame({},"tool_calls")+usage;
}
async function setup(script=[reply],opts={}){
 let now=Date.UTC(2026,11,16,1),state;
 const clock=()=>now;
 const gate=new SecurityGate(fn=>{let r=fn(structuredClone(state));state=structuredClone(r.state);return r.value;},clock);
 const device=await gate.enroll(await gate.issuePairing(opts.secondary??true,opts.pin??"auto"));
 const calls=[];
 const h=createHandler({gate,enabled:true,clock,...devAutoOptions(opts.flags??flags),
  readCloudflareUsage:async()=>({neurons:1}),open:async(provider,payload)=>{
   const answer=script[calls.length];
   calls.push({provider,payload});
   if(answer==="fail")throw new ProtocolError("upstream_unavailable");
   assert.ok(answer);
   const b=new TextEncoder().encode(answer);
   return new ReadableStream({start(c){for(let i=0;i<b.length;i+=13)c.enqueue(b.subarray(i,i+13));c.close();}});
  }});
 async function send(request,{allow=consent,path="agent",pair=device,signal}={}){
  const r=await h(new Request("https://dev.example/v1/"+path,{method:"POST",signal,
   headers:{"Content-Type":"application/json","X-Cherry-Device":pair.deviceId,Authorization:"Bearer "+pair.credential},
   body:JSON.stringify({request,consent:allow})}));
  if(!r.ok)return {http:r.status,...await r.json()};
  const events=(await r.text()).trim().split("\n\n").map(s=>JSON.parse(s.slice(6)));
  assert.ok(events.every(e=>e.taskId===request.taskId&&e.requestId===request.requestId));
  return {http:r.status,events,...events.at(-1)};
 }
 return {send,calls,gate,device,advance:ms=>{now+=ms;},state:()=>state};
}
test("pilot requires every Dev flag, dedicated consent, authentication and owner routing",async()=>{
 for(const key of Object.keys(flags)){
  const f=await setup([],{flags:{...flags,[key]:"false"}});
  assert.equal((await f.send(wire())).http,404);
 }
 const f=await setup([],{pin:"cloudflare"});
 assert.equal((await f.send(wire(),{allow:{...consent,groq:false}})).http,403);
 assert.equal((await f.send(wire(),{pair:{...f.device,credential:"0".repeat(64)}})).http,401);
 assert.equal((await f.send(wire(),{path:"chat"})).http,403);
 assert.equal((await f.send(wire({provider:"groq",thinking:"low"}))).error,"provider_pinned");
 assert.equal((await f.send(wire(),{signal:AbortSignal.abort()})).error,"canceled");
 assert.equal(f.calls.length,0);
});
test("direct social turn, no evidence, unique identity, exact charge and no leaked reasoning",async()=>{
 for(const [provider,thinking] of [["groq","low"],["groq","medium"],["groq","high"],["cloudflare","on"],["cloudflare","off"]]){
  const f=await setup(),r=wire({provider,thinking,question:"မင်္ဂလာပါ"});
  const e=await f.send(r);
  assert.equal(e.status,"complete",JSON.stringify(e));
  assert.equal(e.provider,provider);assert.ok(!JSON.stringify(e).includes("hidden"));
  const p=f.calls[0].payload;
  assert.equal(p.tool_choice,"auto");assert.equal(p.tools.length,1);assert.equal(p.messages[1].content,r.question);
  if(provider==="groq")assert.equal(p.reasoning_effort,thinking);
  else assert.equal(p.chat_template_kwargs.enable_thinking,thinking==="on");
  assert.equal(f.state().attempts[0].units,reserveEstimateForPayload(provider,p,2048).units);
  assert.equal((await f.send(r)).error,"duplicate_request");
 }
});
test("both model adapters parse fragmented tool deltas and carry pinned evidence through two reads",async()=>{
 for(const provider of ["cloudflare","groq"]){
  const f=await setup([ask(),ask({query:"winner",collection:"glossary"}),reply]);
  let r=wire({provider,thinking:provider==="cloudflare"?"off":"low",question:"History Update?"});
  let e=await f.send(r);assert.equal(e.status,"search");assert.equal(e.round,1);assert.deepEqual(e.action,query);
  assert.equal(e.waitMs,provider==="groq"?61000:0);
  assert.equal(e.inputEstimate,reserveEstimateForPayload(provider,f.calls[0].payload,2048).inputEstimate);
  assert.equal(e.outputCap,2048);
  if(provider==="groq")f.advance(61000);
  const one=provider==="cloudflare"?history:[chunk("history-recovery",5)];
  r={...r,requestId:e.next,entries:one};e=await f.send(r);
  assert.equal(e.status,"search",JSON.stringify(e));assert.equal(e.round,2);
  if(provider==="groq")f.advance(61000);
  r={...r,requestId:e.next,entries:[...one,gloss]};
  e=await f.send(r);assert.equal(e.status,"complete",JSON.stringify(e));
  const p=f.calls[2].payload;
  assert.equal(p.tools,undefined);assert.equal(p.messages.at(-1).role,"tool");
  assert.deepEqual(JSON.parse(p.messages.at(-1).content).allEvidence.map(x=>x[3]),r.entries.map(x=>x.text));
  assert.deepEqual(f.calls.map(x=>x.provider),[provider,provider,provider]);
  assert.equal(f.state().attempts.length,3);
  assert.equal(f.state().lease,null);
 }
});
test("strict follow-ups reject mutation, cross-device replay, stale grants and revoked pairing",async()=>{
 const f=await setup([ask(),reply]),q=wire(),e=await f.send(q);
 const r={...q,entries:history,requestId:e.next};
 const other=await f.gate.enroll(await f.gate.issuePairing(true));
 for(const change of [{question:"other"},{taskId:crypto.randomUUID()},{thinking:"on"},{arm:"D"},{entries:[{...history[0],text:"tampered"}]}])
  assert.ok((await f.send({...r,...change})).error);
 assert.ok((await f.send(r,{pair:other})).error);
 assert.equal((await f.send(r)).status,"complete");
 assert.equal((await f.send(r)).error,"invalid_continuation");
 assert.equal(f.calls.length,2);
 const g=await setup([ask()]);let s=await g.send(q);g.advance(270001);
 assert.equal((await g.send({...r,requestId:s.next})).error,"invalid_continuation");
 g.gate.revoke(g.device.deviceId);
 assert.equal((await g.send(wire())).http,401);
});
test("wrong source, prior evidence loss, empty result and duplicate search are explicit",async()=>{
 const f=await setup([ask(),ask({query:"ဒိုင်",collection:"glossary"}),reply]);
 const q=wire(),a=await f.send(q),b=await f.send({...q,requestId:a.next,entries:history});
 const r={...q,requestId:b.next};
 assert.equal((await f.send(r)).error,"lost_evidence");
 assert.equal((await f.send({...r,entries:[...history,chunk("history-recovery",1)]})).error,"wrong_document");
 const g=await setup([ask(),ask()]);
 const z=await g.send(q);
 assert.equal((await g.send({...q,requestId:z.next})).code,"repeat_search");
 assert.equal(JSON.parse(g.calls[1].payload.messages.at(-1).content).newHits,0);
});
test("no unapproved tools, injected prompts, partial calls or mixed content",async()=>{
 const none=await setup([]);
 for(const override of [{tools:[]},{entries:history},{arm:"operator"},{provider:"other"},{thinking:"deep"},{baseBuild:1},{question:""}])
  assert.ok((await none.send(wire(override))).error);
 assert.equal(none.calls.length,0);
 for(const answer of [ask(query,"update"),reply.replace('{"choices"', '{"tool_calls":[],"choices"'),ask({...query,url:"https://example.invalid"}),ask({...query,document:"../x"}),
  ask({...query,document:"history-recovery",line:100000}),ask().split("data: [DONE]")[0],frame({content:"partial"})+ask(),
  ask().replace('index":0,"function','index":1,"function'),ask().replace('"tool_calls"]','"xx"]').replace('"tool_calls"}]}','"stop"}]}')]){
  const f=await setup([answer]);
  assert.equal((await f.send(wire())).type,"error",answer.slice(-140));
  assert.equal(f.calls.length,1);
 }
});
test("no provider drift, short quota, overflow, unknown upstream, cancellation or extra inference",async()=>{
 const g=await setup([ask(),reply]),q=wire({provider:"groq",thinking:"low"});
 const first=await g.send(q);
 assert.equal((await g.send({...q,requestId:first.next,entries:[history[0]]})).http,429);
 assert.equal(g.calls.length,1);
 const full=await setup([]);
 assert.equal((await full.send({...q,arm:"E",entries:history})).http,429);
 const f=await setup(["fail"]);
 assert.equal((await f.send(wire())).type,"error");
 assert.equal(f.calls.length,1);
});
test("matched control arms differ only in declared evidence and style, no tools",async()=>{
 const prompts=[];
 for(const arm of ["A","B","C","D","E"]){
  const f=await setup(),q=wire({arm,entries:arm==="A"?[]:history});
  const e=await f.send(q);assert.equal(e.status,"complete");
  const p=f.calls[0].payload;prompts.push(p.messages[0].content);
  assert.equal(p.tools,undefined);
  if(arm!=="A")assert.deepEqual(JSON.parse(p.messages[1].content).evidence.map(x=>x.text),history.map(x=>x.text));
 }
 assert.equal(prompts[0],prompts[1]);assert.equal(new Set(prompts).size,4);assert.match(prompts[2],/ထွက်ဂဏန်း/);assert.match(prompts[3],/ဥပမာ/);
});

test("replay seven Burmese questions on all five profiles without network or paid inference",async()=>{
 const counts={};
 for(const [id,indices,question] of [
 ["history-recovery",[2,4,5],"History Result Update ကို ပထမအကြိမ်နှိပ်တာနဲ့ နောက်တစ်ကြိမ်ထပ်နှိပ်တာ ဘာကွာလဲ။ ရှိပြီးသားစာရင်းတွေ ဘာဖြစ်မလဲ။"],
 ["history-recovery",[2],"History Result Update ဆိုတာ ဘာလဲ"],
 ["workflow-settings-recovery",[4],"History Update မှာ ဒေတာမစုံတာ ဘာလဲ"],
 ["quick-entry",[5,3],"အမြန်စာရင်း အတည်ပြုရင် သိမ်းပြီးပြီလား"],
 ["statement-dashboard",[3,2],"ရှင်းတမ်းမှာ ပေါက်ဂဏန်းမဝင်ရင် သုညလား"],
 ["workflow-live-result-calendar",[4,5],"Calendar မှာ ပိတ်ရက်ပြလား"],
 ["backup-restore",[8,5],"Restore လုပ်မယ်ဆိုရင် ဘာတွေပြောင်းလဲ"],
 ]){
  const hits=indices.map(i=>chunk(id,i));
  for(const [provider,thinking] of [["cloudflare","off"],["cloudflare","on"],["groq","low"],["groq","medium"],["groq","high"]]){
   for(const arm of ["A","B","C","D","E","agent"]){
    const agent=arm==="agent";
    const f=await setup([agent?ask({query:id,collection:"knowledge"}):reply]);
    const entries=arm==="A"||agent?[]:hits;
    const e=await f.send(wire({arm,provider,thinking,question,entries}));
    const key=provider+"_"+arm;
    const count=counts[key]??={admitted:0,over:0};
    if(e.http===429){
     assert.equal(provider,"groq");
     assert.equal(e.error,"groq_budget_too_large");
     assert.ok(entries.length>0);
     assert.equal(f.calls.length,0);
     count.over++;continue;
    }
    assert.equal(e.status,agent?"search":"complete",key+JSON.stringify(e));
    const [{payload}]=f.calls;
    if(entries.length)assert.deepEqual(JSON.parse(payload.messages[1].content).evidence.map(x=>x.text),hits.map(x=>x.text));
    assert.equal(f.state().attempts[0].units,reserveEstimateForPayload(provider,payload,2048).units);
    count.admitted++;
   }
  }
 }
 console.log("Agent offline matrix "+JSON.stringify(counts));
});
test("per-read byte limits cannot be bypassed by a modified client",async()=>{
 const f=await setup([ask()]),q=wire({provider:"groq",thinking:"medium"});
 const s=await f.send(q);f.advance(61000);
 assert.equal((await f.send({...q,requestId:s.next,entries:history})).error,"context_too_large");
 assert.equal(f.calls.length,1);
});
