import test from "node:test";
import {readFileSync} from "node:fs";
import assert from "node:assert/strict";
import gateway,{createHandler,providers,checkGroqModel,accountUsageReader,groqRateHeaders} from "./gateway.mjs";
import {ownerPage} from "./owner.mjs";
import {SecurityGate,randomSecret} from "./security.mjs";
import {ProtocolError,buildPayload} from "./protocol.mjs";
import {reserveEstimateForPayload,LEASE_MS} from "./security.mjs";
import {prepareC1cRequest} from "./c1c/prepare-request.mjs";
import {createQualityBridge} from "./c1c/quality-bridge.mjs";
import {createRoleAwarePreparer} from "./c1f/role-preparer.mjs";
import {createAutoChatPolicy} from "./c1f/auto-chat.mjs";
import {devAutoOptions,SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT} from "./c1f/dev-auto.mjs";
import {COMMUNICATION_GUIDE_V11,COMMUNICATION_GUIDE_V12} from "./c1c/communication-guide.mjs";
import {createValidatedTaskEvidence} from "./c1e/role-router.mjs";
import {CONTEXT_CORPUS} from "./c1f/context-corpus-pins.mjs";
const base={version:1,requestId:"request_test_0001",taskId:"task_test_0000001",messages:[{role:"user",content:"ချယ်ရီ"}],maxTokens:512,effort:"simple"};
const encoder=new TextEncoder();
const frame=(content,finish_reason=null)=>"data: "+JSON.stringify({choices:[{index:0,delta:{content},finish_reason}]})+"\n\n";
function stream(s){return new ReadableStream({start(c){c.enqueue(encoder.encode(s));c.close();}});}
const ok=()=>stream(frame("ချယ်ရီ")+frame("","stop")+"data: [DONE]\n\n");
const consent={version:1,cloudflare:true,groq:true,scope:"synthetic-development-only"};
async function fixture(open=async()=>ok(),enabled=true,opts={}){
 let state,attempts=0;
 const gate=new SecurityGate(cb=>{const r=cb(structuredClone(state));state=structuredClone(r.state);return r.value;});
 const admin=randomSecret(),calls=[];
 const h=createHandler({gate,ownerSecret:admin,enabled,open:async(...args)=>{calls.push(args[0]);return open(...args);},
  throttle:()=>{if(++attempts>5)throw new ProtocolError("rate_limited");},...opts});
 const send=(path,data,token,device,signal)=>h(new Request("https://dev.example/v1/"+path,{method:"POST",headers:{"Content-Type":"application/json",...(token?{Authorization:"Bearer "+token}:{}),...(device?{"X-Cherry-Device":device}:{})},body:JSON.stringify(data),signal}));
 const d=await gate.enroll(await gate.issuePairing(true));
 const chat=(c=consent,r=base,signal)=>send("chat",{request:r,consent:c},d.credential,d.deviceId,signal);
 return {gate,h,send,chat,d,admin,calls,state:()=>state};
}
const events=async r=>(await r.text()).split("\n").filter(s=>s.startsWith("data: ")).map(s=>JSON.parse(s.slice(6)));

test("legacy 30-cell C1d endpoint is owner-authenticated and disabled unless separately injected",async()=>{
 const disabled=await fixture();
 assert.equal((await disabled.send("c1d-eval",{suite:"synthetic-paired-pilot-v1"},disabled.admin)).status,503);
 assert.equal((await disabled.send("c1d-eval",{suite:"synthetic-paired-pilot-v1"},randomSecret())).status,401);
 let called=0;const cursors=[];
 const enabled=await fixture(undefined,true,{runLegacyC1dEvaluation:({onClose,resumeFrom})=>{
  called++;cursors.push(resumeFrom);
  return new Response(new ReadableStream({cancel(){onClose();}}),{
   headers:{"Content-Type":"application/x-ndjson; charset=utf-8","Cache-Control":"no-store"}
  });
 }});
 assert.equal((await enabled.send("c1d-eval",{suite:"other"},enabled.admin)).status,400);
 for(const resumeFrom of [-1,30,1.5,"3",null])assert.equal((await enabled.send("c1d-eval",{suite:"synthetic-paired-pilot-v1",resumeFrom},enabled.admin)).status,400);
 assert.equal((await enabled.send("c1d-eval",{suite:"synthetic-paired-pilot-v1",resumeFrom:3,prompt:"arbitrary"},enabled.admin)).status,400);
 assert.equal(called,0);
 const response=await enabled.send("c1d-eval",{suite:"synthetic-paired-pilot-v1"},enabled.admin);
 assert.equal(response.status,200);assert.equal(called,1);
 assert.equal((await enabled.chat()).status,409);
 await response.body.cancel();
 const resumed=await enabled.send("c1d-eval",{suite:"synthetic-paired-pilot-v1",resumeFrom:3},enabled.admin);
 assert.equal(resumed.status,200);assert.deepEqual(cursors,[0,3]);await resumed.body.cancel();
});

test("six-cell quality endpoint requires owner auth, exact suite and acknowledgement, and holds a single-run lock",async()=>{
 const payload={suite:"synthetic-quality-long-v2",confirmation:"CONFIRM_SIX_MATCHED_QUALITY_TRIALS"};
 const disabled=await fixture();
 assert.equal((await disabled.send("c1d-quality-eval",payload,disabled.admin)).status,503);
 assert.equal((await disabled.send("c1d-quality-eval",payload,randomSecret())).status,401);
 let called=0,closed=0;
 const enabled=await fixture(undefined,true,{runC1dQualityEvaluation:({onClose,gate,open})=>{
  called++;assert.ok(gate);assert.equal(typeof open,"function");
  return new Response(new ReadableStream({cancel(){closed++;onClose();}}),{
   headers:{"Content-Type":"application/x-ndjson; charset=utf-8","Cache-Control":"no-store"}
  });
 }});
 for(const invalid of [
  {suite:"other",confirmation:payload.confirmation},
  {suite:payload.suite},
  {suite:payload.suite,confirmation:"wrong"},
  {...payload,prompt:"arbitrary"},
  {...payload,provider:"groq"},
  {...payload,maxTokens:8192}
 ])assert.equal((await enabled.send("c1d-quality-eval",invalid,enabled.admin)).status,400);
 assert.equal(called,0);
 const response=await enabled.send("c1d-quality-eval",payload,enabled.admin);
 assert.equal(response.status,200);assert.equal(called,1);
 assert.equal((await enabled.send("c1d-quality-eval",payload,enabled.admin)).status,409);
 assert.equal((await enabled.chat()).status,409);
 assert.equal((await enabled.send("devices",{},enabled.admin)).status,409);
 await response.body.cancel();
 assert.equal(closed,1);
 const next=await enabled.send("c1d-quality-eval",payload,enabled.admin);
 assert.equal(next.status,200);assert.equal(called,2);await next.body.cancel();
});

test("disabled and unknown paths never invoke provider",async()=>{
 const f=await fixture(undefined,false);assert.equal((await f.chat()).status,503);assert.deepEqual(f.calls,[]);
 const g=await fixture();assert.equal((await g.send("unknown",{})).status,404);assert.deepEqual(g.calls,[]);
});
test("owner-only pairing, one-time enroll and global throttle",async()=>{
 const f=await fixture();
 assert.equal((await f.send("pairing",{secondaryAllowed:true},randomSecret())).status,401);
 const r=await f.send("pairing",{secondaryAllowed:true},f.admin);assert.equal(r.status,200);
 const {pairing}=await r.json();
 assert.equal((await f.send("enroll",{pairing})).status,200);
 for(let i=0;i<4;i++)assert.equal((await f.send("enroll",{pairing})).status,401);
 assert.equal((await f.send("enroll",{pairing})).status,429);
});
test("auth and consent failures have zero upstream spend",async()=>{
 const f=await fixture();
 assert.equal((await f.send("chat",{request:base,consent},randomSecret(),f.d.deviceId)).status,401);
 assert.equal((await f.chat({...consent,cloudflare:false})).status,403);
 assert.equal((await f.chat({...consent,scope:"ledger"})).status,403);
 assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);
});
test("normal stream releases lease, no-store, duplicate ID blocked",async()=>{
 const f=await fixture(),r=await f.chat();assert.equal(r.headers.get("Cache-Control"),"no-store");
 const e=await events(r);assert.equal(e.at(-1).status,"complete");assert.equal(e[0].text,"ချယ်ရီ");
 assert.equal(f.state().lease,null);assert.equal((await f.chat()).status,409);assert.deepEqual(f.calls,["cloudflare"]);
});
test("confirmed pre-response 503 fallback exactly once, consent enforced",async()=>{
 const open=async p=>{if(p==="cloudflare")throw new ProtocolError("upstream_unavailable");return ok();};
 const f=await fixture(open);const e=await events(await f.chat());assert.equal(e.at(-1).status,"complete");
 assert.deepEqual(f.calls,["cloudflare","groq"]);assert.equal(f.state().attempts.length,2);
 const g=await fixture(open);assert.equal((await events(await g.chat({...consent,groq:false}))).at(-1).code,"upstream_unavailable");
 assert.deepEqual(g.calls,["cloudflare"]);
});
test("ambiguous 429 and partial stream never fallback",async()=>{
 const f=await fixture(async()=>{throw new ProtocolError("rate_limited");});
 assert.equal((await events(await f.chat())).at(-1).code,"rate_limited");assert.equal(f.calls.length,1);
 const g=await fixture(async()=>stream(frame("partial")));
 const e=await events(await g.chat());assert.equal(e.at(-1).partial,true);assert.equal(g.calls.length,1);
 assert.ok(g.state().lease);
});
test("deadline stops waiting and retains unknown upstream lease",async()=>{
 const f=await fixture(async()=>new Promise(()=>{}),true,{firstMs:10,deadlineMs:100});
 const e=await events(await f.chat());assert.equal(e.at(-1).code,"upstream_timeout");
 assert.equal(f.calls.length,1);assert.ok(f.state().lease);
});
test("request cancel during generation never falls back",async()=>{
 const f=await fixture(async()=>new ReadableStream({pull(){return new Promise(()=>{});}}),true,{firstMs:1000});
 const a=new AbortController(),r=await f.chat(consent,base,a.signal);
 setTimeout(()=>a.abort(),10);
 const e=await events(r);assert.equal(e.at(-1).type,"canceled");assert.equal(f.calls.length,1);
});
test("consumer cancellation after text keeps uncertain upstream lease and never falls back",async()=>{
 let upstreamCanceled=false;
 const f=await fixture(async()=>new ReadableStream({
  start(c){c.enqueue(encoder.encode(frame("partial")));},
  cancel(){upstreamCanceled=true;}
 }),true,{firstMs:1000,idleMs:1000,deadlineMs:3000});
 const response=await f.chat();
 const reader=response.body.getReader();
 const first=await reader.read();
 assert.equal(first.done,false);
 assert.equal(JSON.parse(new TextDecoder().decode(first.value).slice(6)).type,"text_delta");
 await reader.cancel();
 assert.deepEqual(f.calls,["cloudflare"]);
 assert.ok(f.state().lease,"consumer disconnect must retain an uncertain upstream lease");
 assert.equal(f.state().attempts.length,1);
 assert.equal((await f.chat(consent,{...base,requestId:"request_test_0002"})).status,409);
 // The stream cancellation is a local signal, not proof the real provider stopped.
 assert.equal(upstreamCanceled,true);
});

test("owner revoke blocks next call",async()=>{
 const f=await fixture();assert.equal((await f.send("revoke",{deviceId:f.d.deviceId},f.admin)).status,200);
 assert.equal((await f.chat()).status,401);assert.deepEqual(f.calls,[]);
});
test("real adapter uses fixed Groq URL, rejects redirects and propagates HTTP category (mock fetch)",async()=>{
 let called;
 const open=providers({GROQ_API_KEY:"test-only"},async(url,init)=>{called={url,init};return new Response("",{status:503});});
 await assert.rejects(()=>open("groq",{},new AbortController().signal),e=>e.code==="upstream_unavailable");
 assert.equal(called.url,"https://api.groq.com/openai/v1/chat/completions");assert.equal(called.init.redirect,"manual");
});

test("Cloudflare binding uses rejectIfBusy third argument and returns stream",async()=>{
 let args;
 const open=providers({AI:{run:async(...a)=>{args=a;return ok();}}});
 const result=await open("cloudflare",{stream:true},new AbortController().signal);
 assert.ok(result instanceof ReadableStream);
 assert.equal(args[0],"@cf/google/gemma-4-26b-a4b-it");
 assert.deepEqual(args[2],{rejectIfBusy:true});
});
test("Cloudflare documented quota and capacity codes map safely",async()=>{
 for(const [code,expected] of [[3036,"quota_exhausted"],[3040,"upstream_capacity"],[3007,"upstream_timeout"]]){
   const open=providers({AI:{run:async()=>{throw {code};}}});
   await assert.rejects(()=>open("cloudflare",{},new AbortController().signal),e=>e.code===expected);
 }
 const open=providers({AI:{run:async()=>{throw new Error("unclassified");}}});
 await assert.rejects(()=>open("cloudflare",{},new AbortController().signal),e=>e.message==="unclassified");
});

test("owner diagnostic pairing pins provider and retains per-request consent",async()=>{
 const f=await fixture();
 const r=await f.send("pairing",{secondaryAllowed:true,diagnosticProvider:"groq"},f.admin);
 assert.equal(r.status,200);
 const enrolled=await f.send("enroll",{pairing:(await r.json()).pairing});
 const d=await enrolled.json();
 const send=c=>f.send("chat",{request:base,consent:c},d.credential,d.deviceId);
 assert.equal((await send({...consent,groq:false})).status,403);
 assert.equal(f.calls.length,0);
 assert.equal((await events(await send(consent))).at(-1).provider,"groq");
 assert.deepEqual(f.calls,["groq"]);
 const denied=await f.send("devices",{},randomSecret());assert.equal(denied.status,401);
 const list=await (await f.send("devices",{},f.admin)).json();
 assert.equal(list.devices.length,2);
 assert.ok(list.devices.some(x=>x.deviceId===d.deviceId&&x.diagnosticProvider==="groq"));
 assert.ok(list.devices.every(x=>!Object.hasOwn(x,"hash")&&!Object.hasOwn(x,"credential")));
});
test("owner policy blocks fallback before attempting it, preserving upstream error",async()=>{
 for(const [secondaryAllowed,diagnosticProvider] of [[false,"cloudflare"],[true,"cloudflare"],[false,"auto"]]){
  const f=await fixture(async()=>{throw new ProtocolError("upstream_unavailable");});
  const r=await f.send("pairing",{secondaryAllowed,diagnosticProvider},f.admin);assert.equal(r.status,200);
  const enrolled=await f.send("enroll",{pairing:(await r.json()).pairing});assert.equal(enrolled.status,200);
  const d=await enrolled.json();
  let fallbackCalls=0;const fallback=f.gate.fallback.bind(f.gate);
  f.gate.fallback=(...args)=>{fallbackCalls++;return fallback(...args);};
  const e=await events(await f.send("chat",{request:base,consent},d.credential,d.deviceId));
  assert.equal(e.at(-1).code,"upstream_unavailable");assert.deepEqual(f.calls,["cloudflare"]);
  assert.equal(fallbackCalls,0);assert.equal(f.state().attempts.length,1);assert.equal(f.state().lease,null);
 }
});

test("six-cell owner control uses only its dedicated flag; legacy 30-cell control is never rendered",async()=>{
 const off=ownerPage(new Request("https://dev.example/owner"));
 assert.equal((await off.text()).includes("six-cell matched quality test"),false);
 const on=ownerPage(new Request("https://dev.example/owner"),{c1dQualityEnabled:true});
 const html=await on.text();
 assert.ok(html.includes("Review six-cell matched quality test"));
 assert.ok(html.includes("Maximum six provider attempts"));
 assert.equal(html.includes("Run C1d synthetic pilot (30 attempts)"),false);
 const script=await ownerPage(new Request("https://dev.example/owner.js")).text();
 assert.ok(script.includes("/v1/c1d-quality-eval"));
 assert.ok(!script.includes("/v1/c1d-eval"));
 assert.ok(!script.includes("localStorage")&&!script.includes("sessionStorage"));
});

test("Worker owner page ignores the former C1D_EVAL_ENABLED variable",async()=>{
 const env={DEV_GATEWAY_ENABLED:"true",FREE_ACCOUNTS_CONFIRMED:"true",GATEWAY_STATE:{}};
 const legacy=await gateway.fetch(new Request("https://dev.example/owner"),{...env,C1D_EVAL_ENABLED:"true"});
 const legacyHtml=await legacy.text();
 assert.equal(legacyHtml.includes("six-cell matched quality test"),false);
 assert.equal(legacyHtml.includes("Run C1d synthetic pilot"),false);
 const enabled=await gateway.fetch(new Request("https://dev.example/owner"),{...env,C1D_QUALITY_EVAL_ENABLED:"true"});
 const enabledHtml=await enabled.text();
 assert.ok(enabledHtml.includes("Review six-cell matched quality test"));
 assert.equal(enabledHtml.includes("Run C1d synthetic pilot"),false);
});

test("both Wrangler configs keep legacy and six-cell live evaluation flags disabled",()=>{
 for(const path of ["./wrangler.toml","./wrangler.c1d-dev.toml"]){
  const source=readFileSync(new URL(path,import.meta.url),"utf8");
  assert.match(source,/C1D_LEGACY_EVAL_ENABLED\s*=\s*"false"/);
  assert.match(source,/C1D_QUALITY_EVAL_ENABLED\s*=\s*"false"/);
  assert.doesNotMatch(source,/C1D_EVAL_ENABLED\s*=/);
 }
});

test("static owner page has no credentials and remains behind gateway enable flags",async()=>{
 const req=new Request("https://dev.example/owner");
 const page=ownerPage(req);assert.equal(page.headers.get("Cache-Control"),"no-store");
 assert.match(page.headers.get("Content-Security-Policy"),/frame-ancestors 'none'/);
 assert.match(await page.text(),/type="password"/);
 const script=await ownerPage(new Request("https://dev.example/owner.js")).text();
 assert.ok(!script.includes("localStorage")&&!script.includes("sessionStorage"));
 assert.equal((await gateway.fetch(req,{})).status,503);
 assert.equal(ownerPage(new Request("https://dev.example/owner",{method:"POST"})),null);
});

test("generated owner secrets work without changing hex device authentication",async()=>{
 for(const admin of ["Ab9!zQ@7_kL#2xP$","G3n+Secret/With=Symbols_And-MixedCase!","A".repeat(96)+"!"]){
  const f=await fixture(undefined,true,{ownerSecret:admin});
  assert.equal((await f.send("devices",{},admin+"x")).status,401);
  assert.equal((await f.send("devices",{})).status,401);
  assert.equal((await f.send("devices",{},admin)).status,200);
  const paired=await f.send("pairing",{secondaryAllowed:false,diagnosticProvider:"cloudflare"},admin);
  assert.equal(paired.status,200);
  const {pairing}=await paired.json();assert.match(pairing,/^[0-9a-f]{64}$/);
  const enrolled=await f.send("enroll",{pairing});assert.equal(enrolled.status,200);
  const d=await enrolled.json();assert.match(d.credential,/^[0-9a-f]{64}$/);
  assert.equal((await f.send("enroll",{pairing})).status,401);
  assert.equal((await f.send("chat",{request:base,consent},admin,d.deviceId)).status,401);
  assert.equal((await f.send("revoke",{deviceId:d.deviceId},admin)).status,200);
  assert.equal((await f.send("chat",{request:base,consent},d.credential,d.deviceId)).status,401);
  assert.deepEqual(f.calls,[]);
 }
 for(const admin of ["short-secret","with spaces in the secret","a".repeat(257)]){
  const f=await fixture(undefined,true,{ownerSecret:admin});
  assert.equal((await f.send("devices",{},admin)).status,401);
 }
});
test("owner console does not truncate existing generated secrets and explains invalid format",async()=>{
 const page=await ownerPage(new Request("https://dev.example/owner")).text();
 assert.ok(!page.includes('maxlength="64"'));
 const script=await ownerPage(new Request("https://dev.example/owner.js")).text();
 assert.ok(script.includes("16–256 printable ASCII characters"));
 assert.ok(script.includes("Owner secret did not match"));
 assert.ok(script.includes('if(!/^[0-9a-f]{64}$/.test(r.pairing))'));
});

test("ten sequential Cloudflare replies with Gemma usage trailer release each lease",async()=>{
 const summary="data: "+JSON.stringify({response:"",usage:{prompt_tokens:35,completion_tokens:20,total_tokens:55,neurons:1}})+"\n\n";
 const f=await fixture(async()=>stream(frame("ချယ်ရီ")+frame("","stop")+summary+"data: [DONE]\n\n"));
 for(let i=0;i<10;i++){
  const request={...base,requestId:"request_sequential_"+String(i).padStart(4,"0"),taskId:"task_sequential_"+String(i).padStart(4,"0")};
  const res=await f.chat({...consent,groq:false},request);assert.equal(res.status,200);
  const e=await events(res);assert.equal(e.at(-1).status,"complete");assert.equal(e[0].text,"ချယ်ရီ");
  assert.equal(f.state().lease,null);
 }
 assert.deepEqual(f.calls,Array(10).fill("cloudflare"));assert.equal(f.state().attempts.length,10);
});
test("invalid Gemma trailer keeps partial failure and conservative lease",async()=>{
 const f=await fixture(async()=>stream(frame("partial")+frame("","stop")+"data: "+JSON.stringify({response:"unexpected extra",usage:{prompt_tokens:10,completion_tokens:5}})+"\n\ndata: [DONE]\n\n"));
 const e=await events(await f.chat());assert.equal(e.at(-1).code,"unsupported_stream");assert.equal(e.at(-1).partial,true);
 assert.ok(f.state().lease);const r=await f.chat(consent,{...base,requestId:"request_second_0002"});assert.equal(r.status,409);
 assert.deepEqual(f.calls,["cloudflare"]);
});

test("default Groq adapter preserves global fetch receiver and streams a successful response",async()=>{
 const original=globalThis.fetch;
 let calls=0;
 try{
  globalThis.fetch=async function(url,init){
   assert.equal(this,globalThis);
   assert.equal(url,"https://api.groq.com/openai/v1/chat/completions");
   assert.equal(init.method,"POST");assert.equal(init.redirect,"manual");
   assert.equal(init.headers.Authorization,"Bearer synthetic-test-only");
   assert.equal(JSON.parse(init.body).model,"openai/gpt-oss-120b");
   calls++;
   return new Response(ok(),{headers:{"Content-Type":"text/event-stream"}});
  };
  const adapter=providers({GROQ_API_KEY:"synthetic-test-only"});
  const f=await fixture(adapter);
  const pair=await f.send("pairing",{secondaryAllowed:true,diagnosticProvider:"groq"},f.admin);
  const d=await (await f.send("enroll",{pairing:(await pair.json()).pairing})).json();
  for(let i=0;i<3;i++){
   const req={...base,requestId:"groq_receiver_test_"+i};
   const res=await f.send("chat",{request:req,consent},d.credential,d.deviceId);
   assert.equal(res.status,200);
   const e=await events(res);assert.equal(e.at(-1).status,"complete");assert.equal(e.at(-1).provider,"groq");
   assert.equal(f.state().lease,null);
  }
  assert.equal(calls,3);
 }finally{globalThis.fetch=original;}
});
test("Groq adapter separates sanitized unknown transport, auth and quota errors",async()=>{
 const signal=new AbortController().signal;
 const open=providers({GROQ_API_KEY:"synthetic-test-only"},async()=>{throw new TypeError("private transport detail");});
 await assert.rejects(()=>open("groq",{},signal),e=>e.code==="upstream_transport_unknown"&&!e.message.includes("private"));
 for(const [status,code] of [[401,"upstream_auth"],[403,"upstream_auth"],[429,"rate_limited"],[400,"upstream_rejected"],[503,"upstream_unavailable"]]){
  const a=providers({GROQ_API_KEY:"synthetic-test-only"},async()=>new Response("private upstream body",{status}));
  await assert.rejects(()=>a("groq",{},signal),e=>e.code===code&&!e.message.includes("private"));
 }
 const f=await fixture(open);
 const pair=await f.send("pairing",{secondaryAllowed:true,diagnosticProvider:"groq"},f.admin);
 const d=await (await f.send("enroll",{pairing:(await pair.json()).pairing})).json();
 const res=await f.send("chat",{request:base,consent},d.credential,d.deviceId);
 const e=await events(res);assert.equal(e.at(-1).code,"upstream_transport_unknown");
 assert.equal(e.at(-1).partial,false);assert.ok(f.state().lease);
 assert.deepEqual(f.calls,["groq"]);assert.equal(f.state().attempts.length,1);
});

test("Groq read-only diagnostic uses fixed model URL and never returns upstream data",async()=>{
 let calls=0;
 const env={GROQ_API_KEY:"synthetic-test-only"};
 for(const [status,expected] of [[200,"groq_model_reachable"],[401,"upstream_auth"],[403,"upstream_auth"],[404,"upstream_rejected"],[429,"rate_limited"],[503,"upstream_unavailable"]]){
  const result=await checkGroqModel(env,async(url,init)=>{
   calls++;assert.equal(url,"https://api.groq.com/openai/v1/models/openai/gpt-oss-120b");
   assert.equal(init.method,"GET");assert.equal(init.redirect,"manual");
   assert.equal(init.headers.Authorization,"Bearer synthetic-test-only");assert.equal(init.body,undefined);
   return new Response("private provider response",{status});
  });
  assert.deepEqual(result,{status:expected,httpStatus:status});
 }
 for(const [key,expected] of [["","groq_key_missing"],["secret\nwith-newline","groq_key_format"],[" secret","groq_key_format"],["\u1000","groq_key_format"]]){
  assert.deepEqual(await checkGroqModel({GROQ_API_KEY:key},async()=>{throw Error("must not call");}),{status:expected});
 }
 for(const [message,expected] of [["illegal invocation private details","transport_runtime_context"],["invalid header private data","transport_header"],["DNS error private","transport_dns"],["TLS certificate private","transport_tls"],["redirect private","transport_redirect"],["Network connection lost","transport_network"],["unknown private details","transport_unknown"]]){
  assert.deepEqual(await checkGroqModel(env,async()=>{throw Error(message);}),{status:expected});
 }
 assert.deepEqual(await checkGroqModel(env,async()=>new Promise(()=>{}),5),{status:"diagnostic_timeout"});
 assert.equal(calls,6);
});
test("Groq diagnostic requires owner auth, fixed empty body and throttle; does not touch inference lease",async()=>{
 let count=0,throttleCount=0;
 const f=await fixture(undefined,true,{checkGroq:async()=>{count++;return {status:"groq_model_reachable",httpStatus:200};},
  diagnosticThrottle:()=>{if(++throttleCount>1)throw new ProtocolError("rate_limited");}});
 assert.equal((await f.send("diagnose-groq",{},f.d.credential)).status,401);
 assert.equal((await f.send("diagnose-groq",{url:"https://example.com"},f.admin)).status,400);
 assert.equal(count,0);
 const response=await f.send("diagnose-groq",{},f.admin);
 assert.equal(response.status,200);assert.deepEqual(await response.json(),{status:"groq_model_reachable",httpStatus:200});
 assert.equal((await f.send("diagnose-groq",{},f.admin)).status,429);
 assert.equal(count,1);assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);assert.equal(f.state().lease,null);
 const page=await ownerPage(new Request("https://dev.example/owner")).text();
 assert.ok(page.includes("Check Groq connection (no inference)"));
});

test("Groq manual redirect handling blocks every redirect without forwarding credentials",async()=>{
 const env={GROQ_API_KEY:"synthetic-test-only"},signal=new AbortController().signal;
 for(const status of [301,302,303,307,308]){
  for(const [location,target] of [[null,"missing"],["/other","same_origin"],["https://example.invalid/path?private=1","different_origin"],["http://api.groq.com/path","unsafe"],["https://name:pass@api.groq.com/path","unsafe"],["http://[","invalid"]]){
   let calls=0;
   const fetcher=async(url,init)=>{
    calls++;assert.equal(init.redirect,"manual");assert.equal(init.headers.Authorization,"Bearer synthetic-test-only");
    assert.ok(url.startsWith("https://api.groq.com/openai/v1/"));
    return new Response(null,{status,headers:location?{Location:location}:{}});
   };
   assert.deepEqual(await checkGroqModel(env,fetcher),{status:"groq_redirect_blocked",httpStatus:status,redirectTarget:target});
   assert.equal(calls,1);
   await assert.rejects(()=>providers(env,fetcher)("groq",{},signal),e=>e.code==="upstream_redirect_blocked");
   assert.equal(calls,2);
  }
 }
});
test("manual mode works in runtimes rejecting redirect error before dispatch",async()=>{
 const env={GROQ_API_KEY:"synthetic-test-only"};
 const fetcher=async(url,init)=>{
  if(init.redirect==="error")throw new TypeError("Unsupported redirect mode");
  assert.equal(init.redirect,"manual");
  return init.method==="GET"?new Response(null,{status:200}):new Response(ok(),{headers:{"Content-Type":"text/event-stream"}});
 };
 assert.deepEqual(await checkGroqModel(env,fetcher),{status:"groq_model_reachable",httpStatus:200});
 const f=await fixture(providers(env,fetcher));
 const pair=await f.send("pairing",{secondaryAllowed:true,diagnosticProvider:"groq"},f.admin);
 const d=await (await f.send("enroll",{pairing:(await pair.json()).pairing})).json();
 const e=await events(await f.send("chat",{request:base,consent},d.credential,d.deviceId));
 assert.equal(e.at(-1).status,"complete");assert.equal(e.at(-1).provider,"groq");assert.equal(f.state().lease,null);
});

test("confirmed Cloudflare quota rejection falls back once and later requests skip exhausted provider",async()=>{
 const f=await fixture(async p=>{if(p==="cloudflare")throw new ProtocolError("quota_exhausted");return ok();});
 const first=await events(await f.chat());
 assert.equal(first.at(-1).status,"complete");assert.equal(first.at(-1).provider,"groq");
 assert.ok(f.state().cloudflareBlockedUntil>Date.now());assert.equal(f.state().lease,null);
 const next=await events(await f.chat(consent,{...base,requestId:"request_second_quota"}));
 assert.equal(next.at(-1).provider,"groq");assert.equal(next.at(-1).status,"complete");
 assert.deepEqual(f.calls,["cloudflare","groq","groq"]);
});
test("confirmed quota rejection remembered without consent; capacity and generic 429 not latched",async()=>{
 const f=await fixture(async()=>{throw new ProtocolError("quota_exhausted");});
 const e=await events(await f.chat({...consent,groq:false}));
 assert.equal(e.at(-1).code,"quota_exhausted");assert.ok(f.state().cloudflareBlockedUntil);
 const next=await f.chat({...consent,groq:false},{...base,requestId:"request_no_consent_01"});
 assert.equal(next.status,429);assert.deepEqual(f.calls,["cloudflare"]);
 for(const code of ["upstream_capacity","rate_limited"]){
  const q=await fixture(async p=>{if(p==="cloudflare")throw new ProtocolError(code);return ok();});
  await events(await q.chat());
  assert.equal(q.state().cloudflareBlockedUntil,undefined);
  await events(await q.chat(consent,{...base,requestId:"request_retry_0001"}));
  assert.equal(q.calls.filter(p=>p==="cloudflare").length,2);
 }
});

test("account reader fixed aggregate request, validates result and fails safely",async()=>{
 const env={CF_ANALYTICS_ACCOUNT_ID:"a".repeat(32),CF_ANALYTICS_READ_TOKEN:"synthetic-read-only"};
 const valid={data:{viewer:{accounts:[{aiInferenceAdaptiveGroups:[{count:12,sum:{totalNeurons:48.57272696495056}}]}]}},errors:null};
 const good=accountUsageReader(env,async(url,init)=>{
  assert.equal(url,"https://api.cloudflare.com/client/v4/graphql");assert.equal(init.redirect,"manual");
  assert.equal(init.headers.Authorization,"Bearer synthetic-read-only");
  const body=JSON.parse(init.body);assert.deepEqual(body.variables,{account:"a".repeat(32),day:"2026-12-13"});
  assert.ok(body.query.includes("totalNeurons"));assert.ok(!body.query.includes("modelId"));
  return Response.json(valid);
 });
 assert.deepEqual(await good(Date.UTC(2026,11,13)),{neurons:48.57272696495056});
 assert.equal(accountUsageReader({},()=>{throw Error("must not call");}),null);
 const failures=[
  [()=>new Response(null,{status:403}),"http_403"],
  [()=>new Response(null,{status:302}),"redirect_blocked"],
  [()=>Response.json({...valid,errors:[{message:"not authorized for private account"}]}),"graphql_forbidden"],
  [()=>Response.json({...valid,errors:[{message:"private"}]}),"graphql_error"],
  [()=>Response.json({data:{viewer:{accounts:[]}}}),"invalid_account_shape"],
  [()=>Response.json({data:{viewer:{accounts:[{aiInferenceAdaptiveGroups:[{sum:{totalNeurons:"1"}}]}]}}}),"invalid_neuron_value"],
  [()=>new Response("x".repeat(16385)),"response_too_large"],
  [()=>new Response("{"),"invalid_json"],
  [()=>new Response(null,{status:429}),"http_429"]
 ];
 for(const [response,status] of failures)assert.deepEqual(await accountUsageReader(env,async()=>response())(Date.UTC(2026,11,13)),{status});
 assert.deepEqual(await accountUsageReader(env,()=>new Promise(()=>{}),5)(Date.UTC(2026,11,13)),{status:"analytics_timeout"});
});
test("account usage routes to Groq before inference and owner status is private",async()=>{
 let reads=0;const f=await fixture(undefined,true,{readCloudflareUsage:async()=>{reads++;return {neurons:7999.5};}});
 assert.equal((await f.send("chat",{request:base,consent},randomSecret(),f.d.deviceId)).status,401);assert.equal(reads,0);
 assert.equal((await f.send("cloudflare-usage",{},f.d.credential)).status,401);
 const e=await events(await f.chat());assert.equal(e.at(-1).provider,"groq");
 assert.deepEqual(f.calls,["groq"]);assert.equal(reads,1);
 const status=await (await f.send("cloudflare-usage",{},f.admin)).json();
 assert.equal(status.analyticsConfigured,true);assert.equal(status.observedNeurons,7999.5);assert.equal(status.analyticsReadStatus,"ok");
 assert.equal(status.routingEstimate,8000);assert.equal(status.source,"account_analytics_plus_reservations");
});

test("Groq quota headers parse documented scopes, reject malformed values and use bounded 429 cooldown",()=>{
 const headers=new Headers({"x-ratelimit-limit-tokens":"8000","x-ratelimit-remaining-tokens":"7997","x-ratelimit-reset-tokens":"7.66s","x-ratelimit-limit-requests":"1000","x-ratelimit-remaining-requests":"998","x-ratelimit-reset-requests":"2m59.56s"});
 assert.deepEqual(groqRateHeaders(headers,200),{minuteTokens:{limit:8000,remaining:7997,resetMs:7660},dayRequests:{limit:1000,remaining:998,resetMs:179560},headerStatus:{minuteTokens:"valid",dayRequests:"valid"}});
 headers.set("retry-after","2");assert.equal(groqRateHeaders(headers,429).retryMs,2000);
 headers.set("x-ratelimit-remaining-tokens","9000");headers.set("retry-after","private text");assert.equal(groqRateHeaders(headers,429).minuteTokens,undefined);assert.equal(groqRateHeaders(headers,429).retryMs,60000);
 assert.deepEqual(groqRateHeaders(headers,403),{});
});
test("real adapter records allowed headers only and 429 stops further dispatch until cooldown",async()=>{
 let upstream=0;
 const open=providers({GROQ_API_KEY:"synthetic-only"},async()=>{upstream++;return new Response("private upstream body",{status:429,headers:{"retry-after":"5","x-ratelimit-limit-tokens":"8000","x-ratelimit-remaining-tokens":"0","x-ratelimit-reset-tokens":"5s"}});});
 const f=await fixture(open);const pair=await f.send("pairing",{secondaryAllowed:true,diagnosticProvider:"groq"},f.admin);
 const dev=await (await f.send("enroll",{pairing:(await pair.json()).pairing})).json();
 const send=req=>f.send("chat",{request:req,consent},dev.credential,dev.deviceId);
 const e=await events(await send(base));assert.equal(e.at(-1).code,"rate_limited");assert.ok(!JSON.stringify(e).includes("private upstream"));
 assert.equal((await send({...base,requestId:"groq_rate_second_01"})).status,429);assert.equal(upstream,1);
 assert.equal((await f.send("groq-usage",{},dev.credential)).status,401);
 const q=await (await f.send("groq-usage",{},f.admin)).json();assert.equal(q.providerMinuteTokens.remaining,0);assert.ok(q.retryAt>Date.now());assert.ok(q.dayReservedTokens>0);
});
test("Groq rate storage failure after dispatch remains an uncertain transport outcome",async()=>{
 const adapter=providers({GROQ_API_KEY:"synthetic-only"},async()=>new Response(ok(),{headers:{"Content-Type":"text/event-stream","x-ratelimit-limit-tokens":"8000","x-ratelimit-remaining-tokens":"1000","x-ratelimit-reset-tokens":"1s"}}));
 await assert.rejects(()=>adapter("groq",{},new AbortController().signal,()=>{throw Error("private state");}),e=>e.code==="upstream_transport_unknown");
});

test("quota header diagnostics distinguish missing and invalid without raw header values",()=>{
 const missing=groqRateHeaders(new Headers(),200);assert.deepEqual(missing.headerStatus,{minuteTokens:"missing",dayRequests:"missing"});
 const invalid=groqRateHeaders(new Headers({"x-ratelimit-limit-tokens":"8000","x-ratelimit-remaining-tokens":"private","x-ratelimit-reset-tokens":"1s"}),200);
 assert.equal(invalid.headerStatus.minuteTokens,"invalid");assert.equal(invalid.minuteTokens,undefined);assert.ok(!JSON.stringify(invalid).includes("private"));
});

test("Cloudflare usage endpoint exposes only bounded analytics failure categories",async()=>{
 const f=await fixture(undefined,true,{readCloudflareUsage:async()=>({status:"http_403",detail:"never expose this"})});
 const e=await events(await f.chat());assert.equal(e.at(-1).provider,"cloudflare");
 const status=await (await f.send("cloudflare-usage",{},f.admin)).json();
 assert.equal(status.analyticsConfigured,true);assert.equal(status.source,"local_estimate");
 assert.equal(status.analyticsReadStatus,"http_403");assert.equal(JSON.stringify(status).includes("never expose this"),false);
 assert.equal((await f.send("cloudflare-usage",{},f.d.credential)).status,401);
});

test("owner-armed fallback is one-shot, consent-bound and pre-dispatch only",async()=>{
 const f=await fixture(),prompt={...base,messages:[{role:"user",content:"1250 + 3750 = ? Answer only the number."}]};
 assert.equal((await f.send("fallback-test",{deviceId:f.d.deviceId},f.d.credential)).status,401);
 assert.equal((await f.send("fallback-test",{deviceId:f.d.deviceId},f.admin)).status,200);
 const denied=await events(await f.chat({...consent,groq:false},prompt));
 assert.equal(denied.at(-1).provider,"cloudflare");assert.equal(f.state().fallbackTest.state,"armed");
 const other=await events(await f.chat(consent,{...base,requestId:"fallback_other_prompt"}));
 assert.equal(other.at(-1).provider,"cloudflare");assert.equal(f.state().fallbackTest.state,"armed");
 const e=await events(await f.chat(consent,{...prompt,requestId:"fallback_exact_prompt"}));
 assert.equal(e.at(-1).provider,"groq");assert.equal(e.at(-1).status,"complete");
 assert.deepEqual(f.calls,["cloudflare","cloudflare","groq"]);
 assert.equal(f.state().cloudflareBlockedUntil,undefined);
 const status=await (await f.send("fallback-test",{},f.admin)).json();assert.equal(status.state,"groq_complete");assert.equal(status.leaseId,undefined);
 const next=await events(await f.chat(consent,{...prompt,requestId:"fallback_normal_again"}));
 assert.equal(next.at(-1).provider,"cloudflare");assert.deepEqual(f.calls,["cloudflare","cloudflare","groq","cloudflare"]);
});
test("fallback diagnostic cannot be armed for Groq-only or unconsented device",async()=>{
 const f=await fixture(),pair=await f.send("pairing",{secondaryAllowed:true,diagnosticProvider:"groq"},f.admin);
 const dev=await (await f.send("enroll",{pairing:(await pair.json()).pairing})).json();
 assert.equal((await f.send("fallback-test",{deviceId:dev.deviceId},f.admin)).status,403);
 assert.equal((await f.send("fallback-test",{deviceId:f.d.deviceId,code:"quota_exhausted"},f.admin)).status,400);
 assert.deepEqual(f.calls,[]);
});
test("incomplete simulated fallback is not labeled complete",async()=>{
 const f=await fixture(async()=>stream(frame("partial")+frame("","length")+"data: [DONE]\\n\\n".replaceAll("\\n","\n")));
 await f.send("fallback-test",{deviceId:f.d.deviceId},f.admin);
 const e=await events(await f.chat(consent,{...base,messages:[{role:"user",content:"1250 + 3750 = ? Answer only the number."}]}));
 assert.equal(e.at(-1).status,"incomplete");assert.equal(f.state().fallbackTest.state,"groq_not_complete");
});

test("deep fallback is explicitly refused without truncating or invoking Groq",async()=>{
 const f=await fixture(async()=>{throw new ProtocolError("upstream_unavailable");});
 const e=await events(await f.chat(consent,{...base,effort:"deep",maxTokens:8192}));
 assert.equal(e.at(-1).code,"groq_budget_too_large");
 assert.deepEqual(f.calls,["cloudflare"]);
 assert.equal(f.state().lease,null);
});
test("complex fallback preserves output cap and reasoning effort when it fits",async()=>{
 const payloads=[];const f=await fixture(async(p,payload)=>{payloads.push({p,payload});if(p==="cloudflare")throw new ProtocolError("upstream_unavailable");return ok();});
 const e=await events(await f.chat(consent,{...base,effort:"complex",maxTokens:4096}));
 assert.equal(e.at(-1).status,"complete");
 assert.deepEqual(f.calls,["cloudflare","groq"]);assert.equal(payloads[0].payload.max_completion_tokens,4096);
 assert.equal(payloads[1].payload.max_completion_tokens,4096);assert.equal(payloads[1].payload.reasoning_effort,"medium");
});


test("prepared final payload is reserved and the exact same bytes are dispatched",async()=>{
 const skill="Cherry skill: အဖြေ၏ လိုအပ်သော အနက်နှင့် ပြည့်စုံမှုကို ဦးစားပေးပါ။";
 const payloads={};
 for(const provider of ["cloudflare","groq"]){
  const p=buildPayload(provider,base);
  payloads[provider]={...p,messages:[{...p.messages[0],content:p.messages[0].content+"\\n\\n"+skill},...p.messages.slice(1)]};
 }
 let preparation;
 const f=await fixture(async(provider,payload)=>{
  assert.deepEqual(payload,payloads[provider]);
  return ok();
 },true,{prepareRequest:async(request,context)=>{
  preparation=context;
  return {mode:"fixed",request,payloads};
 }});
 const e=await events(await f.chat());
 assert.equal(e.at(-1).status,"complete");
 assert.equal(preparation.leaseMs,LEASE_MS);
 assert.equal(f.state().attempts[0].units,reserveEstimateForPayload("cloudflare",payloads.cloudflare,base.maxTokens).units);
 assert.deepEqual(f.calls,["cloudflare"]);
});

test("invalid prepared provider payload fails before reservation or provider dispatch",async()=>{
 const payloads={};
 for(const provider of ["cloudflare","groq"])payloads[provider]=buildPayload(provider,base);
 payloads.groq={...payloads.groq,model:"unapproved-model"};
 const f=await fixture(async()=>ok(),true,{prepareRequest:async(request)=>({mode:"fixed",request,payloads})});
 const response=await f.chat();
 assert.equal(response.status,400);
 assert.deepEqual(f.calls,[]);
 assert.equal(f.state().attempts.length,0);
 assert.equal(f.state().lease,null);
});

test("C1c adaptive preparation dispatches the exact bounded context and skill payload reserved",async()=>{
 const input={...base,requestId:"request_c1c_adaptive_01",taskId:"task_c1c_adaptive_0001",
  effort:"deep",maxTokens:8192,messages:[
   {role:"user",content:"We agreed to compare Backup and Sync and preserve both topics."},
   {role:"assistant",content:"I will compare both and cover their strengths and weaknesses."},
   {role:"user",content:"အဲဒါ ဆက်လုပ်ကွာ"}
  ]};
 let prepared,dispatched;
 const f=await fixture(async(provider,payload)=>{dispatched={provider,payload};return ok();},true,{
  prepareRequest:async(request,context)=>{
   const result=await prepareC1cRequest(request,context,"adaptive");
   prepared=result;
   return {mode:result.mode,request:result.request,payloads:result.payloads};
  }
 });
 const e=await events(await f.chat(consent,input));
 assert.equal(e.at(-1).status,"complete");
 assert.equal(prepared.meta.contextState,"available");
 assert.deepEqual(prepared.meta.skillIds,["context-resolution"]);
 assert.equal(prepared.request.effort,"standard");
 assert.equal(prepared.request.maxTokens,2048);
 assert.deepEqual(prepared.request.messages,input.messages);
 assert.equal(dispatched.provider,"cloudflare");
 assert.deepEqual(dispatched.payload,prepared.payloads.cloudflare);
 assert.ok(dispatched.payload.messages[0].content.includes("Skill: context-resolution"));
 assert.equal(f.state().attempts[0].units,reserveEstimateForPayload("cloudflare",prepared.payloads.cloudflare,2048).units);
 assert.deepEqual(f.calls,["cloudflare"]);
});

test("C1c fallback uses the exact separately reserved Groq payload once",async()=>{
 const input={...base,requestId:"request_c1c_fallback_01",taskId:"task_c1c_fallback_0001",
  effort:"deep",maxTokens:8192,messages:[
   {role:"user",content:"We agreed to compare Backup and Sync and preserve both topics."},
   {role:"assistant",content:"I will compare both and cover their strengths and weaknesses."},
   {role:"user",content:"အဲဒါ ဆက်လုပ်ကွာ"}
  ]};
 let prepared,groqPayload;
 const f=await fixture(async(provider,payload)=>{
  if(provider==="cloudflare")throw new ProtocolError("upstream_unavailable");
  groqPayload=payload;return ok();
 },true,{prepareRequest:async(request,context)=>{
  const result=await prepareC1cRequest(request,context,"adaptive");prepared=result;
  return {mode:result.mode,request:result.request,payloads:result.payloads};
 }});
 const e=await events(await f.chat(consent,input));
 assert.equal(e.at(-1).status,"complete");
 assert.deepEqual(f.calls,["cloudflare","groq"]);
 assert.deepEqual(groqPayload,prepared.payloads.groq);
 assert.equal(f.state().attempts.length,2);
 assert.equal(f.state().attempts[1].units,reserveEstimateForPayload("groq",prepared.payloads.groq,prepared.request.maxTokens).units);
 assert.equal(f.state().lease,null);
});

test("C1c preparation deadline expires before reservation or provider dispatch",async()=>{
 const f=await fixture(async()=>ok(),true,{prepareRequest:async()=>new Promise(()=>{}),deadlineMs:15,firstMs:1000});
 const response=await f.chat();
 assert.equal(response.status,408);
 assert.deepEqual(await response.json(),{error:"deadline_too_short"});
 assert.deepEqual(f.calls,[]);
 assert.equal(f.state().attempts.length,0);
 assert.equal(f.state().lease,null);
});

test("C1c preparation cancellation aborts before reservation or provider dispatch",async()=>{
 const f=await fixture(async()=>ok(),true,{prepareRequest:async()=>new Promise(()=>{})});
 const controller=new AbortController();
 const pending=f.chat(consent,base,controller.signal);
 setTimeout(()=>controller.abort(),10);
 const response=await pending;
 assert.deepEqual(await response.json(),{error:"canceled"});
 assert.deepEqual(f.calls,[]);
 assert.equal(f.state().attempts.length,0);
 assert.equal(f.state().lease,null);
});

test("C1c stale admission snapshot cannot bypass the atomic begin transaction",async()=>{
 let competingLease;
 const input={...base,requestId:"request_c1c_race_0001",taskId:"task_c1c_race_00001",effort:"deep",maxTokens:8192};
 const f=await fixture(async()=>ok(),true,{prepareRequest:async(request,context)=>{
  const result=await prepareC1cRequest(request,context,"adaptive");
  competingLease=await context.gate.begin(context.deviceId,context.credential,
    {...request,requestId:"request_competing_0001",taskId:"task_competing_00001"},context.requestConsent);
  return {mode:result.mode,request:result.request,payloads:result.payloads};
 }});
 const response=await f.chat(consent,input);
 assert.equal(response.status,409);
 assert.deepEqual(await response.json(),{error:"busy"});
 assert.deepEqual(f.calls,[]);
 assert.equal(f.state().attempts.length,1);
 f.gate.finish(competingLease.leaseId,competingLease.provider,null);
 assert.equal(f.state().lease,null);
});


const qualityOptions=(extra={})=>({prepareRequest:createQualityBridge({minimumCompletionTokens:2048}),
 deadlineMs:110000,firstMs:45000,idleMs:25000,readCloudflareUsage:async()=>({neurons:12}),...extra});
const qualityInput=(extra={})=>({...base,effort:"deep",maxTokens:8192,...extra});

test("quality bridge preserves complete bounded history, reasoning and exact reservation through existing handler",async()=>{
 const input=qualityInput({messages:[
  {role:"user",content:"Keep both Backup and Sync in scope."},
  {role:"assistant",content:"Understood."},
  {role:"user",content:"အဲဒါ ဆက်လုပ်ကွာ"}
 ]});
 let dispatched;
 const f=await fixture(async(provider,payload)=>{dispatched=payload;return ok();},true,qualityOptions());
 const e=await events(await f.chat(consent,input));
 assert.equal(e.at(-1).status,"complete");assert.deepEqual(f.calls,["cloudflare"]);
 assert.equal(dispatched.max_completion_tokens,8192);
 assert.equal(dispatched.chat_template_kwargs.enable_thinking,true);
 assert.deepEqual(dispatched.messages.slice(1),input.messages);
 assert.match(dispatched.messages[0].content,/maximum, not a target/);
 assert.ok(dispatched.messages[0].content.includes("Skill: context-resolution"));
 assert.equal(f.state().attempts[0].units,reserveEstimateForPayload("cloudflare",dispatched,8192).units);
 assert.equal(f.state().lease,null);
});

test("quality bridge rejects normal deadline, missing analytics, and undersized diagnostic ceiling without dispatch",async()=>{
 for(const [opts,input,code,status] of [
  [qualityOptions({deadlineMs:90000,firstMs:20000}),qualityInput(),"deadline_too_short",408],
  [qualityOptions({readCloudflareUsage:undefined}),qualityInput(),"analytics_unavailable",503],
  [qualityOptions(),qualityInput({maxTokens:1024}),"quality_ceiling_too_low",400]
 ]){
  const f=await fixture(undefined,true,opts),r=await f.chat(consent,input);
  assert.equal(r.status,status);assert.equal((await r.json()).error,code);
  assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);assert.equal(f.state().lease,null);
 }
});

test("quality bridge preserves same cap on safe pre-dispatch fallback; rejects a fallback that cannot fit",async()=>{
 for(const [input,expected] of [
  [qualityInput({effort:"complex",maxTokens:3000}),"complete"],
  [qualityInput(),"groq_budget_too_large"]
 ]){
  const caps=[],f=await fixture(async(provider,payload)=>{
   caps.push(payload.max_completion_tokens);
   if(provider==="cloudflare")throw new ProtocolError("upstream_unavailable");
   assert.equal(payload.reasoning_effort,"medium");return ok();
  },true,qualityOptions());
  const last=(await events(await f.chat(consent,input))).at(-1);
  assert.equal(last.status??last.code,expected);
  if(expected==="complete"){assert.deepEqual(f.calls,["cloudflare","groq"]);assert.deepEqual(caps,[3000,3000]);}
  else{assert.deepEqual(f.calls,["cloudflare"]);assert.deepEqual(caps,[8192]);}
  assert.equal(f.state().lease,null);
 }
});

test("quality bridge honors pinned Groq consent and actual feasible upper bound",async()=>{
 let dispatched;
 const f=await fixture(async(provider,payload)=>{assert.equal(provider,"groq");dispatched=payload;return ok();},true,qualityOptions());
 const d=await f.gate.enroll(await f.gate.issuePairing(true,"groq"));
 const input=qualityInput();
 const denied=await f.send("chat",{request:input,consent:{...consent,groq:false}},d.credential,d.deviceId);
 assert.equal(denied.status,403);assert.equal((await denied.json()).error,"consent_required");
 assert.equal(f.state().attempts.length,0);assert.deepEqual(f.calls,[]);
 const e=await events(await f.send("chat",{request:input,consent},d.credential,d.deviceId));
 assert.equal(e.at(-1).status,"complete");assert.deepEqual(f.calls,["groq"]);
 const cap=dispatched.max_completion_tokens;
 assert.ok(cap>=2048&&cap<6000);assert.equal(dispatched.reasoning_effort,"high");
 assert.equal(f.state().attempts[0].units,reserveEstimateForPayload("groq",dispatched,cap).units);
 assert.ok(f.state().attempts[0].units<=6000);
});

test("quality bridge stale advisory capacity cannot bypass atomic reservation",async()=>{
 const bridge=createQualityBridge({minimumCompletionTokens:2048});
 const f=await fixture(undefined,true,qualityOptions({prepareRequest:async(request,ctx)=>{
  const p=await bridge(request,ctx);
  await ctx.gate.begin(ctx.deviceId,ctx.credential,{...base,requestId:"quality_competing_req_01"},true);
  return p;
 }}));
 const r=await f.chat(consent,qualityInput());
 assert.equal(r.status,409);assert.equal((await r.json()).error,"busy");
 assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,1);assert.ok(f.state().lease);
});

test("quality bridge deducts snapshot elapsed time and checks cancellation",async()=>{
 let now=1000;
 const bridge=createQualityBridge({minimumCompletionTokens:2048,clock:()=>now});
 const context={now,remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000,requestConsent:true,
  gate:{admissionSnapshot:async()=>{now+=11000;return {now,accountAttempts:0,deviceAttempts:0,leaseActive:false,secondaryAllowed:true,diagnosticProvider:"auto",
   cloudflare:{reservedUnits:1,blockedUntil:0,analyticsReadStatus:"ok",analyticsReadAt:now,observedDay:0,observedNeurons:1},
   groq:{dayReservedTokens:0,minuteReservedTokens:0,minuteRequests:0,retryAt:0,minuteTokens:null,dayRequests:null}};}}};
 await assert.rejects(()=>bridge(qualityInput(),context),e=>e.code==="deadline_too_short");
 const a=new AbortController();a.abort();
 await assert.rejects(()=>bridge(qualityInput(),{...context,signal:a.signal}),e=>e.code==="canceled");
});

test("first visible stream budget is independent from the shorter post-output idle budget",async()=>{
 const f=await fixture(async()=>new ReadableStream({start(c){
  setTimeout(()=>{c.enqueue(encoder.encode(frame("delayed")+frame("","stop")+"data: [DONE]"+String.fromCharCode(10,10)));c.close();},180);
 }}),true,{firstMs:1000,idleMs:80,deadlineMs:3000});
 const e=await events(await f.chat());
 assert.equal(e.at(-1).status,"complete");assert.equal(e[0].text,"delayed");
 assert.deepEqual(f.calls,["cloudflare"]);assert.equal(f.state().lease,null);
});

test("opened stream timeout cannot switch provider or release uncertain lease",async()=>{
 const f=await fixture(async()=>new ReadableStream({start(c){c.error(new ProtocolError("upstream_timeout"));}}));
 const e=await events(await f.chat());
 assert.equal(e.at(-1).code,"upstream_timeout");assert.deepEqual(f.calls,["cloudflare"]);
 assert.equal(f.state().attempts.length,1);assert.ok(f.state().lease);
});

test("post-output idle timeout stays bounded and retains lease",async()=>{
 const f=await fixture(async()=>new ReadableStream({start(c){c.enqueue(encoder.encode(frame("partial")));}}),true,{firstMs:500,idleMs:30,deadlineMs:2000});
 const e=await events(await f.chat());
 assert.equal(e.at(-1).code,"upstream_timeout");assert.equal(e.at(-1).partial,true);
 assert.deepEqual(f.calls,["cloudflare"]);assert.ok(f.state().lease);
});

function preparedWithRoute(request,routePolicy){
 return {mode:"fixed",request,payloads:{
  cloudflare:buildPayload("cloudflare",request),groq:buildPayload("groq",request)
 },routePolicy};
}

test("optional server-prepared task role dispatches directly to Groq without a Gemma request",async()=>{
 const f=await fixture(async()=>ok(),true,{
  prepareRequest:async request=>preparedWithRoute(request,{preferredProvider:"groq",allowAlternate:true})
 });
 const e=await events(await f.chat());
 assert.equal(e.at(-1).status,"complete");
 assert.equal(e.at(-1).provider,"groq");
 assert.deepEqual(f.calls,["groq"]);
 assert.deepEqual(f.state().attempts.map(x=>x.provider),["groq"]);
 assert.equal(f.state().lease,null);
});

test("Groq safe pre-output failure falls back once to Cloudflare with its own reservation",async()=>{
 const f=await fixture(async provider=>{
  if(provider==="groq")throw new ProtocolError("upstream_unavailable");
  return ok();
 },true,{prepareRequest:async request=>preparedWithRoute(request,{preferredProvider:"groq",allowAlternate:true})});
 const e=await events(await f.chat());
 assert.equal(e.at(-1).status,"complete");
 assert.equal(e.at(-1).provider,"cloudflare");
 assert.deepEqual(f.calls,["groq","cloudflare"]);
 assert.deepEqual(f.state().attempts.map(x=>x.provider),["groq","cloudflare"]);
 assert.equal(f.state().lease,null);
});

test("ambiguous Groq 429 does not trigger reciprocal fallback",async()=>{
 const f=await fixture(async provider=>{
  if(provider==="groq")throw new ProtocolError("rate_limited");
  return ok();
 },true,{prepareRequest:async request=>preparedWithRoute(request,{preferredProvider:"groq",allowAlternate:true})});
 const e=await events(await f.chat());
 assert.equal(e.at(-1).type,"error");
 assert.equal(e.at(-1).code,"rate_limited");
 assert.deepEqual(f.calls,["groq"]);
 assert.equal(f.state().lease,null);
});

test("Groq partial visible output never triggers reciprocal fallback",async()=>{
 const f=await fixture(async provider=>{
  if(provider==="groq")return stream(frame("partial")+ "data: "+JSON.stringify({error:"private upstream"})+"\n\n");
  return ok();
 },true,{prepareRequest:async request=>preparedWithRoute(request,{preferredProvider:"groq",allowAlternate:true})});
 const e=await events(await f.chat());
 assert.equal(e.at(-1).type,"error");
 assert.equal(e.at(-1).partial,true);
 assert.deepEqual(f.calls,["groq"]);
 assert.ok(f.state().lease);
 assert.equal(JSON.stringify(e).includes("private upstream"),false);
});

test("malformed server-prepared route policy is rejected before provider dispatch",async()=>{
 const f=await fixture(undefined,true,{
  prepareRequest:async request=>({...preparedWithRoute(request,{preferredProvider:"groq",allowAlternate:true}),routePolicy:{
   preferredProvider:"groq",allowAlternate:true,provider:"groq"
  }})
 });
 const response=await f.chat();
 assert.equal(response.status,400);
 assert.deepEqual(f.calls,[]);
 assert.equal(f.state().attempts.length,0);
});

test("default Durable Object does not import or inject the optional C1e/C1f preparer",()=>{
 const source=readFileSync(new URL("./gateway.mjs",import.meta.url),"utf8");
 assert.equal(source.includes("./c1e/"),false);
 assert.equal(source.includes("./c1f/"),false);
 const start=source.indexOf("constructor(ctx,env)");
 const end=source.indexOf("  fetch(r){return this.handle",start);
 assert.ok(start>=0&&end>start);
 const constructor=source.slice(start,end);
 assert.equal(constructor.includes("prepareRequest"),false);
});

test("C1e direct task role, C1c Quality Envelope and SecurityGate integrate to one Groq call",async()=>{
 const prepareRequest=createRoleAwarePreparer({minimumCompletionTokens:2048,resolveEvidence:async()=>createValidatedTaskEvidence({
  kind:"validated_records",itemCount:2,byteLength:640
 })});
 const input={...base,requestId:"request_c1f_quality_0001",taskId:"task_c1f_quality_00001",
  effort:"complex",maxTokens:4096,messages:[{role:"user",content:"ဒီစာရင်းကို စစ်ပေးပါ"}]};
 let dispatched;
 const f=await fixture(async(provider,payload)=>{dispatched={provider,payload};return ok();},true,qualityOptions({prepareRequest}));
 const e=await events(await f.chat(consent,input));
 assert.equal(e.at(-1).status,"complete");
 assert.equal(e.at(-1).provider,"groq");
 assert.deepEqual(f.calls,["groq"]);
 assert.deepEqual(f.state().attempts.map(x=>x.provider),["groq"]);
 assert.equal(dispatched.provider,"groq");
 assert.equal(dispatched.payload.reasoning_effort,"medium");
 assert.ok(dispatched.payload.max_completion_tokens>=2048&&dispatched.payload.max_completion_tokens<=4096);
 assert.equal(f.state().attempts[0].units,reserveEstimateForPayload("groq",dispatched.payload,dispatched.payload.max_completion_tokens).units);
 assert.equal(f.state().lease,null);
});

test("C1f role-aware quality preparation keeps ordinary conversation on Gemma",async()=>{
 const prepareRequest=createRoleAwarePreparer({minimumCompletionTokens:2048,resolveEvidence:async()=>createValidatedTaskEvidence({
  kind:"validated_records",itemCount:2,byteLength:640
 })});
 const input={...base,requestId:"request_c1f_chat_00001",taskId:"task_c1f_chat_000001",
  effort:"complex",maxTokens:4096,messages:[{role:"user",content:"ဒီဖိုင်အကြောင်း မင်းဘယ်လိုထင်လဲ"}]};
 const f=await fixture(async()=>ok(),true,qualityOptions({prepareRequest}));
 const e=await events(await f.chat(consent,input));
 assert.equal(e.at(-1).status,"complete");
 assert.equal(e.at(-1).provider,"cloudflare");
 assert.deepEqual(f.calls,["cloudflare"]);
 assert.deepEqual(f.state().attempts.map(x=>x.provider),["cloudflare"]);
 assert.equal(f.state().lease,null);
});

test("Groq-primary quality role is not blocked by stale Cloudflare analytics and does not enable uncertain Cloudflare fallback",async()=>{
 const prepareRequest=createRoleAwarePreparer({minimumCompletionTokens:2048,resolveEvidence:async()=>createValidatedTaskEvidence({
  kind:"validated_records",itemCount:2,byteLength:640
 })});
 const input={...base,requestId:"request_c1f_stale_0001",taskId:"task_c1f_stale_000001",
  effort:"complex",maxTokens:4096,messages:[{role:"user",content:"ဒီစာရင်းကို စစ်ပေးပါ"}]};
 let dispatched;
 const f=await fixture(async(provider,payload)=>{dispatched={provider,payload};return ok();},true,
  qualityOptions({prepareRequest,readCloudflareUsage:async()=>({status:"http_403"})}));
 const e=await events(await f.chat(consent,input));
 assert.equal(e.at(-1).status,"complete");
 assert.equal(e.at(-1).provider,"groq");
 assert.deepEqual(f.calls,["groq"]);
 assert.equal(dispatched.provider,"groq");
 assert.equal(f.state().attempts.length,1);
 assert.equal(f.state().lease,null);
});


const autoInput=(content="မင်္ဂလာပါ",messages=null)=>({version:2,requestId:base.requestId,taskId:base.taskId,
 messages:messages??[{role:"user",content}]});
const autoOptions=(extra={})=>qualityOptions({prepareRequest:null,
 autoChat:createAutoChatPolicy({resolveEvidence:async()=>null}),...extra});

test("v2 is opt-in and v1 diagnostics retain their explicit simple cap",async()=>{
 let payload;
 const f=await fixture(async(p,x)=>{payload=x;return ok();});
 const r=await f.chat(consent,autoInput());assert.equal(r.status,503);
 assert.deepEqual(f.calls,[]);
 const e=await events(await f.chat());assert.equal(e.at(-1).status,"complete");
 assert.equal(payload.max_completion_tokens,512);assert.equal(payload.chat_template_kwargs.enable_thinking,false);
});

test("auto normal chat chooses quality without tiers or keyword-only length rules and preserves all history",async()=>{
 for(const q of ["မင်္ဂလာပါ","တိုတိုပဲ ပြောပါ","အသေးစိတ်ရှင်းပြပါ","Explain backup vs sync in Burmese"]){
  let payload;
  const input=autoInput(q,[{role:"user",content:"Keep Backup and Sync in scope."},{role:"assistant",content:"Understood."},{role:"user",content:q}]);
  const f=await fixture(async(p,x)=>{payload=x;return ok();},true,autoOptions());
  const e=await events(await f.chat(consent,input));
  assert.equal(e.at(-1).status,"complete");assert.equal(e.at(-1).version,1);
  assert.equal(e.at(-1).taskId,input.taskId);assert.deepEqual(f.calls,["cloudflare"]);
  assert.equal(payload.max_completion_tokens,4096);
  assert.equal(payload.chat_template_kwargs.enable_thinking,true);
  assert.deepEqual(payload.messages.slice(1),input.messages);
  assert.match(payload.messages[0].content,/maximum, not a target/);
  assert.equal(f.state().attempts[0].units,reserveEstimateForPayload("cloudflare",payload,4096).units);
 }
});

test("auto explicit task is one Groq call with medium reasoning and exact feasible reservation",async()=>{
 const autoChat=createAutoChatPolicy({resolveEvidence:async()=>createValidatedTaskEvidence({kind:"validated_records",itemCount:2,byteLength:640})});
 let payload;const f=await fixture(async(p,x)=>{payload=x;return ok();},true,autoOptions({autoChat}));
 const input=autoInput("ဒီစာရင်းကို စစ်ပေးပါ");
 const e=await events(await f.chat(consent,input));
 assert.equal(e.at(-1).status,"complete");assert.deepEqual(f.calls,["groq"]);
 assert.equal(payload.reasoning_effort,"medium");
 assert.ok(payload.max_completion_tokens>=2048&&payload.max_completion_tokens<=4096);
 assert.equal(f.state().attempts[0].units,reserveEstimateForPayload("groq",payload,payload.max_completion_tokens).units);
});

test("auto missing evidence or ambiguous advice remains Gemma, and denied Groq consent never sends Groq",async()=>{
 for(const [q,evidence,allow] of [["ဒီစာရင်းကို စစ်ပေးပါ",null,true],["ဒီဖိုင်အကြောင်း မင်းဘယ်လိုထင်လဲ",true,true],["ဒီစာရင်းကို စစ်ပေးပါ",true,false]]){
  const autoChat=createAutoChatPolicy({resolveEvidence:async()=>evidence?createValidatedTaskEvidence({kind:"validated_records",itemCount:2,byteLength:640}):null});
  const f=await fixture(undefined,true,autoOptions({autoChat}));
  assert.equal((await events(await f.chat({...consent,groq:allow},autoInput(q)))).at(-1).status,"complete");
  assert.deepEqual(f.calls,["cloudflare"]);
 }
});

test("auto rejects client model, cap, effort, route or evidence fields before any model call",async()=>{
 for(const x of [{maxTokens:4096},{effort:"deep"},{provider:"groq"},{routePolicy:{}},{evidence:{}},{model:"other"}]){
  const f=await fixture(undefined,true,autoOptions());
  const r=await f.chat(consent,{...autoInput(),...x});
  assert.equal(r.status,400);assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);
 }
});

test("auto no silent v1 fallback on missing preparation, short deadline or unavailable quota",async()=>{
 for(const [opts,code] of [
  [autoOptions({autoChat:{...createAutoChatPolicy({resolveEvidence:async()=>null}),prepareRequest:async()=>null}}),"state_unavailable"],
  [autoOptions({deadlineMs:90000}),"deadline_too_short"],
  [autoOptions({readCloudflareUsage:async()=>({neurons:8000})}),"budget_insufficient"]
 ]){
  const f=await fixture(undefined,true,opts);
  const r=await f.chat({...consent,groq:false},autoInput());assert.equal((await r.json()).error,code);
  assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);
 }
});

test("auto same-cap reciprocal fallback preserves context and only charges the two actual attempts",async()=>{
 const autoChat=createAutoChatPolicy({resolveEvidence:async()=>createValidatedTaskEvidence({kind:"validated_records",itemCount:2,byteLength:640})});
 const payloads=[];const f=await fixture(async(p,x)=>{payloads.push({p,x});if(p==="groq")throw new ProtocolError("upstream_unavailable");return ok();},true,autoOptions({autoChat}));
 const e=await events(await f.chat(consent,autoInput("ဒီစာရင်းကို စစ်ပေးပါ")));
 assert.equal(e.at(-1).status,"complete");assert.deepEqual(f.calls,["groq","cloudflare"]);
 assert.equal(payloads[0].x.max_completion_tokens,payloads[1].x.max_completion_tokens);
 assert.deepEqual(payloads[0].x.messages.slice(1),payloads[1].x.messages.slice(1));
 for(let i=0;i<2;i++)assert.equal(f.state().attempts[i].units,reserveEstimateForPayload(payloads[i].p,payloads[i].x,payloads[i].x.max_completion_tokens).units);
});

test("auto Groq primary may run with stale Cloudflare analytics but cannot fall back to Cloudflare",async()=>{
 const autoChat=createAutoChatPolicy({resolveEvidence:async()=>createValidatedTaskEvidence({kind:"validated_records",itemCount:2,byteLength:640})});
 const f=await fixture(async()=>{throw new ProtocolError("upstream_unavailable");},true,autoOptions({autoChat,readCloudflareUsage:async()=>({status:"http_403"})}));
 const e=await events(await f.chat(consent,autoInput("ဒီစာရင်းကို စစ်ပေးပါ")));
 assert.equal(e.at(-1).code,"upstream_unavailable");assert.deepEqual(f.calls,["groq"]);
});

test("auto evidence resolver is never called for unauthorized device",async()=>{
 let count=0;const autoChat=createAutoChatPolicy({resolveEvidence:async()=>{count++;return null;}});
 const f=await fixture(undefined,true,autoOptions({autoChat,readCloudflareUsage:undefined}));
 const r=await f.send("chat",{request:autoInput(),consent},randomSecret(),f.d.deviceId);
 assert.equal(r.status,401);assert.equal(count,0);assert.deepEqual(f.calls,[]);
});

test("auto policy is absent from the default Worker constructor",()=>{
 const source=readFileSync(new URL("./gateway.mjs",import.meta.url),"utf8");
 const constructor=source.slice(source.indexOf("constructor(ctx,env)"),source.indexOf("  fetch(r){return this.handle"));
 assert.equal(source.includes("./c1f/auto-chat.mjs"),false);assert.equal(constructor.includes("autoChat"),false);
});


const devEnabled={DEV_GATEWAY_ENABLED:"true",FREE_ACCOUNTS_CONFIRMED:"true",C1G_AUTO_CHAT_ENABLED:"true"};
test("Dev candidate requires all three explicit flags and never changes default entry",async()=>{
 for(const flag of Object.keys(devEnabled)){
  const env={...devEnabled,[flag]:"false"};
  assert.deepEqual(devAutoOptions(env),{});
  const f=await fixture(undefined,true,devAutoOptions(env));
  assert.equal((await f.chat(consent,autoInput())).status,503);
  assert.deepEqual(f.calls,[]);
 }
 const source=readFileSync(new URL("./gateway.c1g-dev.mjs",import.meta.url),"utf8");
 assert.match(source,/export class CherryGatewayState/);
 assert.match(source,/createGatewayStateHandler\(ctx,env,devAutoOptions\(env\)\)/);
 assert.match(readFileSync(new URL("./wrangler.toml",import.meta.url),"utf8"),/main = "gateway.mjs"/);
});
test("Dev candidate real resolver only routes exact synthetic data to Groq; consent and ordinary chat remain respected",async()=>{
 for(const [q,allowed,want] of [
  [SYNTHETIC_TASK_PROMPT,true,"groq"],[SYNTHETIC_TASK_PROMPT,false,"cloudflare"],
  [SYNTHETIC_TASK_PROMPT.replace("A=120","A=121"),true,"cloudflare"],
  ["ဒီစာရင်းကို စစ်ပေးပါ",true,"cloudflare"],["မင်္ဂလာပါ ချယ်ရီ",true,"cloudflare"]
 ]){
  let dispatched;const f=await fixture(async(provider,payload)=>{dispatched={provider,payload};return ok();},true,
   {...devAutoOptions(devEnabled),readCloudflareUsage:async()=>({neurons:12})});
  const response=await f.chat({...consent,groq:allowed},autoInput(q));
  assert.equal(response.status,200);
  const e=await events(response);assert.equal(e.at(-1).status,"complete");
  assert.deepEqual(f.calls,[want]);assert.equal(dispatched.payload.messages.at(-1).content,q);
  assert.equal(f.state().attempts[0].units,reserveEstimateForPayload(want,dispatched.payload,dispatched.payload.max_completion_tokens).units);
 }
});
test("Dev candidate accepts automatic timing without changing legacy fixed diagnostic cap",async()=>{
 let dispatched;
 const f=await fixture(async(p,x)=>{dispatched=x;return ok();},true,
  {...devAutoOptions(devEnabled),readCloudflareUsage:async()=>({neurons:12})});
 const e=await events(await f.chat(consent,base));assert.equal(e.at(-1).status,"complete");
 assert.equal(dispatched.max_completion_tokens,512);
 assert.equal(dispatched.chat_template_kwargs.enable_thinking,false);
});
test("Dev auto deadline includes analytics preparation latency",async()=>{
 let now=Date.now();
 const f=await fixture(undefined,true,{...devAutoOptions(devEnabled),clock:()=>now,
  readCloudflareUsage:async()=>{now+=110001;return {neurons:12};}});
 const r=await f.chat(consent,autoInput());
 assert.equal((await r.json()).error,"deadline_too_short");assert.deepEqual(f.calls,[]);
});

test("Dev v1.1 communication opt-in sends exact common guide to selected provider only",async()=>{
 const flag={...devEnabled,CHERRY_COMMUNICATION_V11_ENABLED:"true"};
 for(const [q,allowed,want] of [
 ["Pending နဲ့ Zero က ဘာကွာလဲ ရှင်းပြပါ။",false,"cloudflare"],
 [SYNTHETIC_TASK_PROMPT,true,"groq"],
 [SYNTHETIC_KNOWLEDGE_PROMPT,true,"groq"],
 [SYNTHETIC_KNOWLEDGE_PROMPT,false,"cloudflare"],
 [SYNTHETIC_KNOWLEDGE_PROMPT.replace("A=pending","A=missing"),true,"cloudflare"]
 ]){
  let dispatched;const f=await fixture(async(provider,payload)=>{dispatched={provider,payload};return ok();},true,
   {...devAutoOptions(flag),readCloudflareUsage:async()=>({neurons:12})});
  const response=await f.chat({...consent,groq:allowed},autoInput(q));
  assert.equal(response.status,200);
  assert.equal((await events(response)).at(-1).status,"complete");
  assert.deepEqual(f.calls,[want],q);
  assert.equal(dispatched.provider,want);
  assert.equal(f.state().attempts[0].units,reserveEstimateForPayload(want,dispatched.payload,dispatched.payload.max_completion_tokens).units);
  assert.ok(dispatched.payload.messages[0].content.includes(COMMUNICATION_GUIDE_V11));
  assert.equal(dispatched.payload.messages[0].content.split(COMMUNICATION_GUIDE_V11).length,2);
  assert.equal(dispatched.payload.messages.at(-1).content,q);
  assert.ok(dispatched.payload.max_completion_tokens>=2048&&dispatched.payload.max_completion_tokens<=4096);
 }
});
test("Dev v1.1 flag off keeps baseline; v1 diagnostics remain unchanged even with flag on",async()=>{
 for(const [env,input] of [[devEnabled,autoInput(SYNTHETIC_KNOWLEDGE_PROMPT)],[{...devEnabled,CHERRY_COMMUNICATION_V11_ENABLED:"true"},base]]){
  let dispatched;const f=await fixture(async(p,x)=>{dispatched=x;return ok();},true,
   {...devAutoOptions(env),readCloudflareUsage:async()=>({neurons:12})});
  assert.equal((await events(await f.chat(consent,input))).at(-1).status,"complete");
  assert.deepEqual(f.calls,["cloudflare"]);
  assert.ok(!dispatched.messages[0].content.includes(COMMUNICATION_GUIDE_V11));
 }
});
test("client cannot inject communication revision into v2 request",async()=>{
 const f=await fixture(undefined,true,{...devAutoOptions({...devEnabled,CHERRY_COMMUNICATION_V11_ENABLED:"true"}),readCloudflareUsage:async()=>({neurons:12})});
 const r=await f.chat(consent,{...autoInput(),communicationRevision:"v1.1"});
 assert.equal(r.status,400);assert.deepEqual(f.calls,[]);
});

test("Dev v1.2 feminine guide uses one selected provider and preserves exact task routing, consent and reservation",async()=>{
 const flag={...devEnabled,CHERRY_COMMUNICATION_V11_ENABLED:"true",CHERRY_COMMUNICATION_V12_ENABLED:"true"};
 for(const [q,allowed,want] of [
  ["မင်္ဂလာပါ ချယ်ရီ",false,"cloudflare"],
  [SYNTHETIC_TASK_PROMPT,true,"groq"],
  [SYNTHETIC_KNOWLEDGE_PROMPT,true,"groq"],
  [SYNTHETIC_KNOWLEDGE_PROMPT,false,"cloudflare"],
  [SYNTHETIC_KNOWLEDGE_PROMPT.replace("A=pending","A=missing"),true,"cloudflare"]
 ]){
  let dispatched;const f=await fixture(async(provider,payload)=>{dispatched={provider,payload};return ok();},true,
   {...devAutoOptions(flag),readCloudflareUsage:async()=>({neurons:12})});
  const response=await f.chat({...consent,groq:allowed},autoInput(q));
  assert.equal(response.status,200);
  assert.equal((await events(response)).at(-1).status,"complete");
  assert.deepEqual(f.calls,[want],q);
  assert.equal(dispatched.provider,want);
  assert.equal(f.state().attempts[0].units,reserveEstimateForPayload(want,dispatched.payload,dispatched.payload.max_completion_tokens).units);
  assert.equal(dispatched.payload.messages[0].content.split(COMMUNICATION_GUIDE_V12).length,2);
  assert.ok(!dispatched.payload.messages[0].content.includes(COMMUNICATION_GUIDE_V11));
  assert.equal(dispatched.payload.messages.at(-1).content,q);
  assert.ok(dispatched.payload.max_completion_tokens>=2048&&dispatched.payload.max_completion_tokens<=4096);
 }
});
test("v1.2 requires existing v1.1 flag and all Dev guards; v1.1 and diagnostics remain intact",async()=>{
 const flags={...devEnabled,CHERRY_COMMUNICATION_V11_ENABLED:"true",CHERRY_COMMUNICATION_V12_ENABLED:"true"};
 for(const flag of Object.keys(devEnabled))assert.deepEqual(devAutoOptions({...flags,[flag]:"false"}),{});
 for(const [env,input,expected] of [
  [{...flags,CHERRY_COMMUNICATION_V12_ENABLED:"false"},autoInput(),COMMUNICATION_GUIDE_V11],
  [{...flags,CHERRY_COMMUNICATION_V11_ENABLED:"false"},autoInput(),null],
  [flags,base,null]
 ]){
  let dispatched;const f=await fixture(async(p,x)=>{dispatched=x;return ok();},true,
   {...devAutoOptions(env),readCloudflareUsage:async()=>({neurons:12})});
  assert.equal((await events(await f.chat(consent,input))).at(-1).status,"complete");
  assert.deepEqual(f.calls,["cloudflare"]);
  assert.ok(!dispatched.messages[0].content.includes(COMMUNICATION_GUIDE_V12));
  assert.equal(dispatched.messages[0].content.includes(COMMUNICATION_GUIDE_V11),expected!==null);
 }
});
test("client cannot choose v1.2 or inject a communication revision",async()=>{
 const f=await fixture(undefined,true,{...devAutoOptions({...devEnabled,CHERRY_COMMUNICATION_V11_ENABLED:"true",CHERRY_COMMUNICATION_V12_ENABLED:"true"}),readCloudflareUsage:async()=>({neurons:12})});
 const r=await f.chat(consent,{...autoInput(),communicationRevision:"v1.2"});
 assert.equal(r.status,400);assert.deepEqual(f.calls,[]);
});

const releasedTopics=["home-summary-states","theme-language","session-terms"];
const releaseFlags={...devEnabled,CHERRY_COMMUNICATION_V11_ENABLED:"true",CHERRY_COMMUNICATION_V12_ENABLED:"true",CHERRY_REVIEWED_KNOWLEDGE_ENABLED:"true"};
const releaseConsent={...consent,scope:"reviewed-knowledge-v1"};
function releaseInput(id="session-terms"){
 const text=readFileSync(new URL("../cherry-knowledge-android/library/src/main/assets/d2a-curated/"+id+".txt",import.meta.url),"utf8");
 return {version:3,requestId:base.requestId,taskId:base.taskId,baseBuild:2205,
  product:"4d17d85097f3f14f0f2f368e1b1e9076797b3255",knowledge:"601b85e74d56ca7a65b93be3b6c4ae8a70487866",id,text};
}
test("reviewed Knowledge all three pinned bodies use same existing quality and admission path for both providers",async()=>{
 for(const topic of releasedTopics)for(const provider of ["cloudflare","groq"]){
  let dispatched;
  const f=await fixture(async(p,payload)=>{dispatched={p,payload};return ok();},true,
   {...devAutoOptions(releaseFlags),readCloudflareUsage:async()=>({neurons:12})});
  const d=provider==="groq"?await f.gate.enroll(await f.gate.issuePairing(true,"groq")):f.d;
  const request=releaseInput(topic);
  const r=await f.send("chat",{request,consent:{...releaseConsent,groq:provider==="groq"}},d.credential,d.deviceId);
  assert.equal(r.status,200,topic+" "+provider+" "+(r.status===200?"":await r.text()));
  const e=await events(r);
  assert.equal(e.at(-1).status,"complete");
  assert.equal(e.at(-1).provider,provider);assert.equal(e.at(-1).requestId,request.requestId);
  assert.equal(e.at(-1).taskId,request.taskId);assert.deepEqual(f.calls,[provider]);
  const payload=dispatched.payload;assert.equal(dispatched.p,provider);
  assert.equal(payload.messages.length,2);assert.equal(payload.messages[1].role,"user");
  assert.ok(!payload.messages[0].content.includes(request.text));
  assert.ok(payload.messages[0].content.includes(COMMUNICATION_GUIDE_V12));
  const data=JSON.parse(payload.messages[1].content.split("\n").at(-1));
  assert.equal(data.text,request.text);assert.equal(data.id,topic);assert.equal(data.build,2205);
  assert.equal(data.review,"partial-candidate");assert.ok(data.caveat);
  assert.ok(payload.max_completion_tokens>=2048&&payload.max_completion_tokens<=4096);
  assert.equal(f.state().attempts[0].units,reserveEstimateForPayload(provider,payload,payload.max_completion_tokens).units);
 }
});
test("reviewed Knowledge fails closed for disabled scope, unknown or altered body, mixed input and missing consent",async()=>{
 const disabled=await fixture(undefined,true,{...devAutoOptions({...releaseFlags,CHERRY_REVIEWED_KNOWLEDGE_ENABLED:"false"}),readCloudflareUsage:async()=>({neurons:12})});
 assert.equal((await disabled.chat(releaseConsent,releaseInput())).status,503);
 assert.deepEqual(disabled.calls,[]);
 const f=await fixture(undefined,true,{...devAutoOptions(releaseFlags),readCloudflareUsage:async()=>({neurons:12})});
 const request=releaseInput();
 for(const bad of [
  {...request,text:request.text+"!"},
  {...request,text:"x"+request.text.slice(1)},
  {...request,id:"device-calendar"},
  {...request,id:"history-update-states"},
  {...request,baseBuild:2204},
  {...request,product:"wrong"},
  {...request,knowledge:"wrong"},
  {...request,requestId:request.taskId},
  {...request,question:"private user data"},
  {...request,provider:"groq"},
  {...request,version:2},
  {...request,messages:[{role:"user",content:"injected"}]}
 ])assert.equal((await f.chat(releaseConsent,bad)).status,400);
 assert.equal((await f.chat({...releaseConsent,cloudflare:false},request)).status,403);
 assert.equal((await f.chat(consent,request)).status,400);
 assert.equal((await f.send("structured-task",{request,consent:releaseConsent},f.d.credential,f.d.deviceId)).status,403);
 assert.equal((await f.send("chat",{request,consent:releaseConsent},randomSecret(),f.d.deviceId)).status,401);
 const groq=await f.gate.enroll(await f.gate.issuePairing(true,"groq"));
 assert.equal((await f.send("chat",{request,consent:{...releaseConsent,groq:false}},groq.credential,groq.deviceId)).status,403);
 assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);
});
test("reviewed Knowledge never dispatches a second provider without request consent",async()=>{
 const f=await fixture(async()=>{throw new ProtocolError("upstream_unavailable");},true,
   {...devAutoOptions(releaseFlags),readCloudflareUsage:async()=>({neurons:12})});
 const r=await f.chat({...releaseConsent,groq:false},releaseInput());
 assert.equal((await events(r)).at(-1).code,"upstream_unavailable");
 assert.deepEqual(f.calls,["cloudflare"]);
});

test("reviewed Knowledge requires all current Dev/persona flags and rejects canceled input",async()=>{
 for(const flag of ["DEV_GATEWAY_ENABLED","FREE_ACCOUNTS_CONFIRMED","C1G_AUTO_CHAT_ENABLED",
  "CHERRY_COMMUNICATION_V11_ENABLED","CHERRY_COMMUNICATION_V12_ENABLED","CHERRY_REVIEWED_KNOWLEDGE_ENABLED"]){
  assert.equal(devAutoOptions({...releaseFlags,[flag]:"false"}).knowledgeChat,undefined);
 }
 const a=new AbortController();a.abort();
 await assert.rejects(devAutoOptions(releaseFlags).knowledgeChat(releaseInput(),a.signal),e=>e.code==="canceled");
});

const contextualFlags={...releaseFlags,CHERRY_CONTEXTUAL_KNOWLEDGE_ENABLED:"true"};
const contextualConsent={...consent,scope:"app-knowledge-v2"};
function contextEntry(id,index=0){
 const body=readFileSync(new URL("../../docs/cherry-knowledge-2205/"+id+".md",import.meta.url));
 const [start,end]=CONTEXT_CORPUS[id][3][index];
 return {id,start,text:body.subarray(start,end).toString("utf8")};
}
function contextInput(entries=[contextEntry("quick-entry")],question="In Burmese, describe Quick Entry."){
 return {version:4,requestId:base.requestId,taskId:base.taskId,baseBuild:2205,
  product:"4d17d85097f3f14f0f2f368e1b1e9076797b3255",knowledge:"601b85e74d56ca7a65b93be3b6c4ae8a70487866",question,entries};
}
test("full corpus contextual Knowledge keeps actual question and multiple verified documents in Auto",async()=>{
 assert.equal(Object.keys(CONTEXT_CORPUS).length,53);
 for(const provider of ["cloudflare","groq"]){
  let dispatched;
  const f=await fixture(async(p,payload)=>{dispatched={p,payload};return ok();},true,
   {...devAutoOptions(contextualFlags),readCloudflareUsage:async()=>({neurons:12})});
  const d=provider==="groq"?await f.gate.enroll(await f.gate.issuePairing(true,"groq")):f.d;
  // Both use a non-pilot topic; one bounded chunk for Groq, two distinct docs for CF.
  const request=contextInput(provider==="groq"?[contextEntry("foundation")]:
   [contextEntry("quick-entry"),contextEntry("workflow-entry-import")],"In Burmese, describe these app features.");
  const c={...contextualConsent,groq:provider==="groq"};
  const response=await f.send("chat",{request,consent:c},d.credential,d.deviceId);
  assert.equal(response.status,200,provider+" "+(response.status===200?"":await response.text()));
  const e=await events(response);assert.equal(e.at(-1).status,"complete");
  assert.equal(e.at(-1).requestId,request.requestId);assert.deepEqual(f.calls,[provider]);
  const p=dispatched.payload,content=p.messages.at(-1).content;
  assert.ok(content.startsWith(request.question+"\n"));assert.equal(p.messages.at(-1).role,"user");
  const evidence=JSON.parse(content.split("\n").at(-1));
  assert.deepEqual(evidence.map(v=>v.text),request.entries.map(v=>v.text));
  assert.deepEqual(evidence.map(v=>v.doc),request.entries.map(v=>v.id));
  assert.ok(evidence.every(v=>v.review&&v.blob&&v.lines.length===2));
  assert.ok(p.max_completion_tokens>=2048&&p.max_completion_tokens<=4096);
  assert.equal(f.state().attempts[0].units,reserveEstimateForPayload(provider,p,p.max_completion_tokens).units);
 }
});
test("contextual Knowledge rejects wrong content, duplicate/scope, version, arbitrary path and client authority",async()=>{
 const f=await fixture(undefined,true,{...devAutoOptions(contextualFlags),readCloudflareUsage:async()=>({neurons:12})});
 const x=contextInput(),e=x.entries[0];
 for(const bad of [
  {...x,version:3}, {...x,question:""}, {...x,question:"x".repeat(321)}, {...x,baseBuild:2204},
  {...x,entries:[]},{...x,entries:[e,e]},{...x,entries:[{...e,text:"x"+e.text.slice(1)}]},
  {...x,entries:[{...e,start:e.start+1}]},{...x,entries:[{...e,id:"../app/src/secret.kt"}]},
  {...x,entries:[{...e,provider:"groq"}]},{...x,provider:"groq"}
 ])assert.equal((await f.chat(contextualConsent,bad)).status,400);
 assert.equal((await f.chat({...contextualConsent,cloudflare:false},x)).status,403);
 assert.equal((await f.chat(releaseConsent,x)).status,400);
 assert.equal((await f.send("structured-task",{request:x,consent:contextualConsent},f.d.credential,f.d.deviceId)).status,403);
 assert.equal((await f.send("chat",{request:x,consent:contextualConsent},randomSecret(),f.d.deviceId)).status,401);
 assert.deepEqual(f.calls,[]);assert.equal(f.state().attempts.length,0);
});
test("contextual Knowledge gate is off by default, respects cancellation and byte limits",async()=>{
 const f=await fixture(undefined,true,{...devAutoOptions(releaseFlags),readCloudflareUsage:async()=>({neurons:12})});
 assert.equal((await f.chat(contextualConsent,contextInput())).status,503);
 assert.deepEqual(f.calls,[]);
 const normalize=devAutoOptions(contextualFlags).contextualKnowledgeChat;
 const a=new AbortController();a.abort();
 await assert.rejects(normalize(contextInput(),a.signal),e=>e.code==="canceled");
 const entries=["source-inventory","variant-test-inventory","app-workflows","financial-core","quick-entry","backup-restore"].map(id=>contextEntry(id));
 assert.ok(entries.reduce((n,e)=>n+encoder.encode(e.text).length,0)>3600);
 await assert.rejects(normalize(contextInput(entries)),e=>e.code==="context_too_large");
});

const personalityFlags={...contextualFlags,CHERRY_COMMUNICATION_V2_ENABLED:"true"};
test("v2 paired gateway uses only the real question for skills and examples on both models",async()=>{
 for(const provider of ["cloudflare","groq"])for(const simple of [false,true]){
  let dispatched;
  const f=await fixture(async(p,payload)=>{dispatched=payload;return ok();},true,
   {...devAutoOptions(personalityFlags),readCloudflareUsage:async()=>({neurons:12})});
  const d=provider==="groq"?await f.gate.enroll(await f.gate.issuePairing(true,"groq")):f.d;
  const request=contextInput([contextEntry("history-recovery",1)],simple?"History Result Update ဆိုတာ ဘာလဲ လွယ်လွယ်ပြောပါ":"History Result Update ဆိုတာ ဘာလဲ");
  const response=await f.send("chat",{request,consent:contextualConsent},d.credential,d.deviceId);
  assert.equal(response.status,200,response.status===200?"":await response.text());
  const last=(await events(response)).at(-1);
  assert.equal(last.status,"complete");assert.equal(last.requestId,request.requestId);
  assert.deepEqual(f.calls,[provider]);
  const [system,user]=dispatched.messages;
  assert.match(system.content,/Explain the decision/);
  assert.doesNotMatch(system.content,/Separate missing, zero|HistorySync/);
  if(simple)assert.match(system.content,/Style only/);
  else assert.doesNotMatch(system.content,/Style only/);
  assert.doesNotMatch(system.content,/မနေ့အထိဆိုတာ ဘယ်နေ့လဲ/);
  const data=JSON.parse(user.content);
  assert.equal(data.question,request.question);
  assert.equal(data.evidence[0].text,request.entries[0].text);
  assert.equal(data.evidence[0].blob,CONTEXT_CORPUS["history-recovery"][0]);
  assert.deepEqual(data.evidence[0].lines,[7,7]);
  assert.equal(f.state().attempts[0].units,reserveEstimateForPayload(provider,dispatched,dispatched.max_completion_tokens).units);
 }
});
test("v2 full History pair and safeguards survive selection and dispatch without extras",async()=>{
 let sent;
 const f=await fixture(async(_,payload)=>{sent=payload;return ok();},true,
  {...devAutoOptions(personalityFlags),readCloudflareUsage:async()=>({neurons:12})});
 const request=contextInput([2,4,5].map(i=>contextEntry("history-recovery",i)),
 "History Result Update ကို ပထမအကြိမ်နှိပ်တာနဲ့ နောက်တစ်ကြိမ်ထပ်နှိပ်တာ ဘာကွာလဲ။ ရှိပြီးသားစာရင်းတွေ ဘာဖြစ်မလဲ။");
 const response=await f.chat(contextualConsent,request);
 assert.equal(response.status,200);
 assert.equal((await events(response)).at(-1).status,"complete");
 assert.deepEqual(f.calls,["cloudflare"]);
 const [system,user]=sent.messages;
 const data=JSON.parse(user.content);
 assert.deepEqual(data.evidence.map(x=>x.text),request.entries.map(x=>x.text));
 assert.match(user.content,/through yesterday/);assert.match(user.content,/Never rewrites accepted entries/);
 assert.match(user.content,/manual lock/);assert.match(system.content,/what stays/);
 assert.match(system.content,/အဟောင်းတွေ/);assert.match(system.content,/ဘာကွာလဲ/);
 assert.doesNotMatch(system.content,/Separate missing, zero/);
});
test("v2 does not accept caller skill overrides and preserves fail-closed pins and v1.2 rollback",async()=>{
 const f=await fixture(undefined,true,{...devAutoOptions(personalityFlags),readCloudflareUsage:async()=>({neurons:12})});
 const request=contextInput();
 for(const bad of [{...request,knowledgeQuestion:"fake"},{...request,exampleIds:[]},{...request,entries:[{...request.entries[0],text:"tampered"}]}])
  assert.equal((await f.chat(contextualConsent,bad)).status,400);
 assert.deepEqual(f.calls,[]);
 const legacy=await devAutoOptions({...personalityFlags,CHERRY_COMMUNICATION_V2_ENABLED:"false"}).contextualKnowledgeChat(request);
 assert.equal(legacy.messages[0].content,(await devAutoOptions(contextualFlags).contextualKnowledgeChat(request)).messages[0].content);
 assert.equal(devAutoOptions({...personalityFlags,CHERRY_COMMUNICATION_V12_ENABLED:"false"}).contextualKnowledgeChat,undefined);
});
