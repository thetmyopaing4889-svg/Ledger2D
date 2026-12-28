import test from "node:test";
import assert from "node:assert/strict";
import {providerOrder,modelPin,sandModel,liteOpen} from "./provider-policy.mjs";
import {dashboardHelp,dashboardNotes} from "./dashboard-guide.mjs";
import {registry} from "./agent-loop.mjs";
import {selectTools,groups,discoveryResult,validDiscovery} from "./deferred-tools.mjs";

const detail={id:sandModel,model_card:{prompt:"0",output:"0"},unified_schema:{tools:true,stream:true},supported_modes:["chat"]};
const env={SANDBASE_FREE_PIN:await modelPin(detail),SANDBASE_API_KEY:"synthetic-only",
 FREE_ACCOUNTS_CONFIRMED:"true",SANDBASE_FREE_REVIEWED:"true",
 CHERRY_FREE_ROUTES:JSON.stringify({work:["sandbase","groq","cloudflare"],chat:["cloudflare"]})};
const payload={model:sandModel,messages:[{role:"user",content:"private-test-message"}]};
const invoke=(fetcher,e=env,p=payload)=>liteOpen(e,assert.fail,fetcher)("sandbase",p,new AbortController().signal);

test("routes fail closed for legacy phones, absent review, and corrupt or paid configuration",()=>{
 const order=(e=env,compatible=true)=>providerOrder(e,"groq","auto",compatible);
 assert.deepEqual(order(),["sandbase","groq","cloudflare"]);
 assert.deepEqual(order(env,false),["groq","cloudflare"]);
 for(const key of ["SANDBASE_API_KEY","SANDBASE_FREE_PIN","SANDBASE_FREE_REVIEWED"])
  assert.deepEqual(order({...env,[key]:undefined}),["groq","cloudflare"]);
 for(const bad of ["","null","{}",'{"work":["paid"],"chat":[]}','{"work":["groq","groq"],"chat":[]}',"[]"])
  assert.deepEqual(order({...env,CHERRY_FREE_ROUTES:bad}),[]);
 assert.deepEqual(providerOrder({...env,CHERRY_FREE_ROUTES:'{"work":[],"chat":[]}'}, "groq","groq",true),[]);
});
test("reviewed free metadata required before each POST; no conversation in check",async()=>{
 const calls=[];
 const fetcher=async(url,init)=>{
  calls.push({url,init});
  return init.method==="GET"?Response.json({...detail,model_card:{output:"0",prompt:"0"}}):
    new Response("data: [DONE]\n\n",{headers:{"Content-Type":"text/event-stream"}});
 };
 for(let i=0;i<2;i++)await (await invoke(fetcher)).cancel();
 assert.deepEqual(calls.map(x=>x.init.method),["GET","POST","GET","POST"]);
 for(const {url,init} of calls){
  assert.equal(init.redirect,"manual");
  assert.equal(init.headers.Authorization,"Bearer synthetic-only");
  if(init.method==="GET"){
   assert.equal(url,"https://api.sandbase.ai/v1/models/"+sandModel);
   assert.equal(init.body,undefined);
  }else{
   assert.equal(url,"https://api.sandbase.ai/v1/chat/completions");
   assert.deepEqual(JSON.parse(init.body),payload);
  }
 }
});
test("changed model, price, tools, redirect, unavailable or oversized metadata never dispatch a chat",async()=>{
 for(const response of [Response.json({...detail,id:sandModel.slice(0,-5)}),Response.json({...detail,model_card:{prompt:"1"}}),
  Response.json({...detail,unified_schema:{tools:false}}),Response.json({}),Response.json("z".repeat(262145)),
  new Response(null,{status:302}),new Response(null,{status:429}),new Response("oops")]){
  let calls=0;
  await assert.rejects(invoke(async()=>{calls++;return response}),{code:"free_policy_blocked"});
  assert.equal(calls,1);
 }
 await assert.rejects(invoke(assert.fail,env,{model:sandModel.slice(0,-5)}),{code:"free_policy_blocked"});
 await assert.rejects(invoke(async(_,i)=>{if(i.method==="GET")return Response.json(detail);throw Error("redacted")}),{code:"upstream_transport_unknown"});
});
test("all protocol 55 tools and views remain reachable with the same action schemas",()=>{
 const all=registry(...[...Array(8).fill(true),"latest","snapshot","optional",true,"smartImport","year",...Array(7).fill(true),"bulk",true,true]);
 const base=selectTools(all,[],true),compact=selectTools(all,[],true,true);
 const size=x=>Buffer.byteLength(JSON.stringify(x));
 assert.equal(size(base),21308);
 assert.ok(size(compact)<11000);
 assert.deepEqual(base.map(t=>t.function.name),compact.map(t=>t.function.name));
 const seen=new Set();
 for(const group of Object.keys(groups)){
  const steps=[{scope:"catalogue",action:{group}}];
  const old=selectTools(all,steps,true);
  for(const {function:f} of selectTools(all,steps,true,true)){
   seen.add(f.name);
   if(f.name!=="list_cherry_tools")assert.deepEqual(f.parameters,old.find(t=>t.function.name===f.name).function.parameters);
  }
 }
 assert.equal(seen.size,24);
 const views=compact.at(-1).function.parameters.properties.view.enum;
 assert.equal(views.length,45);
 for(const view of views){
  const action={group:"dashboard",view};
  const help=discoveryResult(all,action);
  assert.equal(help.execution,false);
  assert.ok(help.guidance.includes(view),view);
  assert.doesNotMatch(help.guidance,/approval|owner review|phone review/i);
  assert.ok(dashboardNotes([{scope:"dashboard_detail",action:{view}}]).includes(view));
  assert.equal(validDiscovery(action,false),false);
 }
 assert.match(dashboardHelp("AGENT_PERIOD"),/366/);
 assert.match(dashboardHelp("HISTORY_RESEARCH_ALL"),/sourceValue/);
 for(const a of [{group:"dashboard",view:"OTHER"},{group:"profiles",view:"TERMS"},{group:"dashboard",view:"TERMS",id:4}])
  assert.equal(validDiscovery(a,true),false);
});
