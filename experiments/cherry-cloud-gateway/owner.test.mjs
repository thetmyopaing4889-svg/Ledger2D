import test from "node:test";
import assert from "node:assert/strict";
import vm from "node:vm";
import {ownerPage} from "./owner.mjs";

const ids=["status","code","copy","devices","secret","pair","list","diag","usage","groqUsage","fallbackStatus","mode",
  "c1d","c1d-confirm","c1d-resume","c1d-plan","c1d-start","c1d-cancel","c1d-stop","c1d-results","c1d-copy"];

async function mountOwnerPage({secretValue="",responseEvents=null}={}){
  const elements=new Map(ids.map(id=>[id,{
    id,value:id==="secret"?secretValue:id==="c1d-resume"?"0":"",hidden:id==="c1d-confirm"||id==="c1d-results"||id==="c1d-stop"||id==="c1d-copy",
    disabled:false,textContent:"",children:[],onclick:null,
    replaceChildren(){this.children=[];},append(child){this.children.push(child);},remove(){this.removed=true;}
  }]));
  const htmlResponse=ownerPage(new Request("https://owner.test/owner"),{c1dEnabled:true});
  const scriptResponse=ownerPage(new Request("https://owner.test/owner.js"),{c1dEnabled:true});
  const html=await htmlResponse.text(),script=await scriptResponse.text();
  let fetchCalls=0;const requests=[];
  const fetch=async(url,options)=>{fetchCalls++;requests.push({url,options});if(responseEvents)return new Response(responseEvents.map(e=>JSON.stringify(e)).join(String.fromCharCode(10))+String.fromCharCode(10));return {ok:false,status:503,json:async()=>({error:"analytics_unavailable"})};};
  const document={getElementById:id=>elements.get(id)??null,createElement:()=>({})};
  const context={document,window:{addEventListener(){}},navigator:{clipboard:{writeText:async()=>{}}},
    fetch,AbortController,TextDecoder,setTimeout:()=>1,clearTimeout(){},
    confirm(){throw new Error("Native confirm dialogs must not be required.");},console};
  new vm.Script(script,{filename:"owner.js"}).runInNewContext(context);
  return {elements,html,fetchCalls:()=>fetchCalls,requests};
}

test("C1d owner page exposes an inline confirmation and gives a visible ready state",async()=>{
  const app=await mountOwnerPage();
  assert.match(app.html,/id="c1d-confirm"/);
  assert.match(app.elements.get("status").textContent,/ready/i);
  assert.match(app.elements.get("status").textContent,/No model calls/);
  await app.elements.get("c1d").onclick();
  assert.equal(app.elements.get("c1d-confirm").hidden,false);
  assert.match(app.elements.get("status").textContent,/Review the selected synthetic pilot/);
  assert.equal(app.fetchCalls(),0);
  app.elements.get("c1d-cancel").onclick();
  assert.equal(app.elements.get("c1d-confirm").hidden,true);
  assert.match(app.elements.get("status").textContent,/No provider calls were made/);
  assert.equal(app.fetchCalls(),0);
});

test("C1d sends no request without the owner secret and only posts after explicit inline confirmation",async()=>{
  const app=await mountOwnerPage();
  await app.elements.get("c1d").onclick();
  await app.elements.get("c1d-start").onclick();
  assert.match(app.elements.get("status").textContent,/Enter your owner admin secret/);
  assert.equal(app.fetchCalls(),0);

  const secret="a".repeat(64);
  app.elements.get("secret").value=secret;
  await app.elements.get("c1d").onclick();
  await app.elements.get("c1d-start").onclick();
  assert.equal(app.fetchCalls(),1);
  assert.equal(app.requests[0].url,"/v1/c1d-eval");
  assert.equal(app.requests[0].options.headers.Authorization,"Bearer "+secret);
  assert.deepEqual(JSON.parse(app.requests[0].options.body),{suite:"synthetic-paired-pilot-v1",resumeFrom:0});
  assert.match(app.elements.get("status").textContent,/analytics_unavailable/);
  assert.equal(app.elements.get("secret").value,"");
});

test("owner confirms exactly 27 remaining trials; invalid cursor or hidden panel cannot send requests",async()=>{
 const app=await mountOwnerPage({secretValue:"a".repeat(64)});
 await app.elements.get("c1d-start").onclick();assert.equal(app.fetchCalls(),0);
 app.elements.get("c1d").onclick();
 const cursor=app.elements.get("c1d-resume");
 cursor.value="30";cursor.oninput();assert.equal(app.elements.get("c1d-start").disabled,true);
 await app.elements.get("c1d-start").onclick();assert.equal(app.fetchCalls(),0);
 cursor.value="3";cursor.oninput();assert.match(app.elements.get("c1d-plan").textContent,/27 attempts from trial 4/);
 assert.equal(app.elements.get("c1d-start").disabled,false);assert.equal(app.fetchCalls(),0);
 await app.elements.get("c1d-start").onclick();
 assert.deepEqual(JSON.parse(app.requests[0].options.body),{suite:"synthetic-paired-pilot-v1",resumeFrom:3});
 assert.equal(app.fetchCalls(),1);
});

test("owner cursor advances over recorded length-limited result but not unknown timeout",async()=>{
 const app=await mountOwnerPage({secretValue:"a".repeat(64),responseEvents:[
  {type:"start",plannedTrials:26,totalTrials:30},
  {type:"trial",ordinal:4,provider:"cloudflare",caseId:"long-01",condition:"curated",status:"incomplete",reason:"length",recorded:true},
  {type:"trial",ordinal:5,provider:"cloudflare",caseId:"long-01",condition:"automatic",status:"error",code:"upstream_timeout",recorded:false},
  {type:"error",code:"upstream_timeout"}
 ]});
 app.elements.get("c1d").onclick();app.elements.get("c1d-resume").value="4";app.elements.get("c1d-resume").oninput();
 await app.elements.get("c1d-start").onclick();
 assert.match(app.elements.get("status").textContent,/Next resume value: 5/);
 assert.equal(app.fetchCalls(),1);
 assert.match(app.elements.get("c1d-results").textContent,/length/);
});
