import test from "node:test";
import assert from "node:assert/strict";
import vm from "node:vm";
import {ownerPage} from "./owner.mjs";

const ids=["status","code","copy","devices","secret","pair","list","diag","usage","groqUsage","fallbackStatus","mode",
 "c1d-quality","c1d-quality-confirm","c1d-quality-ack","c1d-quality-confirm-note","c1d-quality-start","c1d-quality-cancel",
 "c1d-quality-stop","c1d-quality-results","c1d-quality-copy"];

async function mountOwnerPage({secretValue="",responseEvents=null}={}){
 const elements=new Map(ids.map(id=>[id,{
  id,value:id==="secret"?secretValue:"",checked:false,hidden:id==="c1d-quality-confirm"||id==="c1d-quality-results"||id==="c1d-quality-stop"||id==="c1d-quality-copy",
  disabled:id==="c1d-quality-start",textContent:"",children:[],onclick:null,onchange:null,
  replaceChildren(){this.children=[];},append(child){this.children.push(child);},remove(){this.removed=true;}
 }]));
 const htmlResponse=ownerPage(new Request("https://owner.test/owner"),{c1dQualityEnabled:true});
 const scriptResponse=ownerPage(new Request("https://owner.test/owner.js"),{c1dQualityEnabled:true});
 const html=await htmlResponse.text(),script=await scriptResponse.text();
 let fetchCalls=0;const requests=[];
 const fetch=async(url,options)=>{
  fetchCalls++;requests.push({url,options});
  if(responseEvents)return new Response(responseEvents.map(e=>JSON.stringify(e)).join(String.fromCharCode(10))+String.fromCharCode(10),{headers:{"Content-Type":"application/x-ndjson"}});
  return new Response(JSON.stringify({error:"analytics_unavailable"}),{status:503,headers:{"Content-Type":"application/json"}});
 };
 const document={getElementById:id=>elements.get(id)??null,createElement:()=>({})};
 const context={document,window:{addEventListener(){}},navigator:{clipboard:{writeText:async()=>{}}},fetch,AbortController,TextDecoder,
  setTimeout:()=>1,clearTimeout(){},confirm(){throw new Error("Native confirm dialogs must not be required.");},console};
 new vm.Script(script,{filename:"owner.js"}).runInNewContext(context);
 return {elements,html,fetchCalls:()=>fetchCalls,requests};
}

test("six-cell owner control is absent by default and legacy 30-cell control is never rendered",async()=>{
 const off=ownerPage(new Request("https://owner.test/owner"));
 const html=await off.text();
 assert.equal(html.includes("six-cell matched quality test"),false);
 assert.equal(html.includes("Run C1d synthetic pilot"),false);
 const script=await ownerPage(new Request("https://owner.test/owner.js")).text();
 assert.equal(script.includes("/v1/c1d-eval"),false);
});

test("opening and cancelling the six-cell panel makes no provider request",async()=>{
 const app=await mountOwnerPage();
 assert.match(app.html,/six-cell matched quality test/i);
 assert.match(app.html,/Maximum six provider attempts/);
 assert.match(app.html,/No customer or ledger data/);
 assert.doesNotMatch(app.html,/30 attempts/);
 assert.match(app.elements.get("status").textContent,/No model calls/);
 await app.elements.get("c1d-quality").onclick();
 assert.equal(app.elements.get("c1d-quality-confirm").hidden,false);
 assert.equal(app.elements.get("c1d-quality-start").disabled,true);
 assert.match(app.elements.get("status").textContent,/makes no provider calls/);
 assert.equal(app.fetchCalls(),0);
 app.elements.get("c1d-quality-cancel").onclick();
 assert.equal(app.elements.get("c1d-quality-confirm").hidden,true);
 assert.equal(app.elements.get("c1d-quality-ack").checked,false);
 assert.match(app.elements.get("status").textContent,/No provider calls were made/);
 assert.equal(app.fetchCalls(),0);
});

test("six-cell study requires explicit acknowledgement, owner secret and final confirmation",async()=>{
 const app=await mountOwnerPage();
 await app.elements.get("c1d-quality").onclick();
 await app.elements.get("c1d-quality-start").onclick();
 assert.equal(app.fetchCalls(),0);
 assert.match(app.elements.get("status").textContent,/Acknowledge/);
 const ack=app.elements.get("c1d-quality-ack");
 ack.checked=true;ack.onchange();
 assert.equal(app.elements.get("c1d-quality-start").disabled,false);
 await app.elements.get("c1d-quality-start").onclick();
 assert.equal(app.fetchCalls(),0);
 assert.match(app.elements.get("status").textContent,/Enter your owner admin secret/);
 const secret="a".repeat(64);
 app.elements.get("secret").value=secret;
 await app.elements.get("c1d-quality-start").onclick();
 assert.equal(app.fetchCalls(),1);
 assert.equal(app.requests[0].url,"/v1/c1d-quality-eval");
 assert.equal(app.requests[0].options.headers.Authorization,"Bearer "+secret);
 assert.deepEqual(JSON.parse(app.requests[0].options.body),{
  suite:"synthetic-quality-long-v2",confirmation:"CONFIRM_SIX_MATCHED_QUALITY_TRIALS"
 });
 assert.equal(app.elements.get("secret").value,"");
 assert.match(app.elements.get("status").textContent,/analytics_unavailable/);
});

test("six-cell UI renders streamed trial evidence and keeps the report only in page memory",async()=>{
 const events=[
  {type:"start",suite:"synthetic-quality-long-v2",plannedTrials:6,totalTrials:6,commonCap:3072},
  {type:"progress",ordinal:0,provider:"cloudflare",caseId:"long-01",condition:"baseline"},
  {type:"trial",ordinal:0,provider:"cloudflare",caseId:"long-01",condition:"baseline",status:"complete",recorded:true},
  {type:"complete",summary:{completedTrials:6,recordedTrials:6,lengthLimitedTrials:0}}
 ];
 const app=await mountOwnerPage({secretValue:"b".repeat(64),responseEvents:events});
 await app.elements.get("c1d-quality").onclick();
 const ack=app.elements.get("c1d-quality-ack");ack.checked=true;ack.onchange();
 await app.elements.get("c1d-quality-start").onclick();
 assert.match(app.elements.get("status").textContent,/6\/6 complete/);
 assert.equal(app.elements.get("c1d-quality-copy").hidden,false);
 assert.match(app.elements.get("c1d-quality-results").textContent,/synthetic-quality-long-v2/);
 assert.equal(app.fetchCalls(),1);
});

test("owner script contains no browser storage and no legacy 30-cell route",async()=>{
 const script=await ownerPage(new Request("https://owner.test/owner.js")).text();
 assert.ok(!script.includes("localStorage")&&!script.includes("sessionStorage"));
 assert.ok(!script.includes("/v1/c1d-eval"));
 assert.ok(script.includes("/v1/c1d-quality-eval"));
});

test("missing server terminal is reported as an unknown outcome and copy preserves status",async()=>{
 const events=[{type:"start",commonCap:3464},{type:"capacity_wait",ordinal:5,waitMs:60050},{type:"heartbeat"}];
 const app=await mountOwnerPage({secretValue:"c".repeat(64),responseEvents:events});
 await app.elements.get("c1d-quality").onclick();const ack=app.elements.get("c1d-quality-ack");ack.checked=true;ack.onchange();
 await app.elements.get("c1d-quality-start").onclick();
 assert.match(app.elements.get("status").textContent,/final server result missing/);
 assert.match(app.elements.get("c1d-quality-results").textContent,/client_interruption.*missing_terminal.*unknown/);
 await app.elements.get("c1d-quality-copy").onclick();
 assert.match(app.elements.get("status").textContent,/Outcome unknown.*Report copied/);
 assert.equal(app.fetchCalls(),1);
});

test("invalid result stream keeps the partial report and never retries",async()=>{
 const app=await mountOwnerPage({secretValue:"d".repeat(64),responseEvents:[{type:"start",commonCap:3464},null]});
 await app.elements.get("c1d-quality").onclick();const ack=app.elements.get("c1d-quality-ack");ack.checked=true;ack.onchange();
 await app.elements.get("c1d-quality-start").onclick();
 assert.match(app.elements.get("status").textContent,/server outcome unknown/);
 assert.match(app.elements.get("c1d-quality-results").textContent,/client_interruption.*stream_interrupted/);
 assert.equal(app.requests[0].options.signal.aborted,true);
 assert.equal(app.fetchCalls(),1);
});
