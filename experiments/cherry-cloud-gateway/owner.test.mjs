import test from "node:test";
import assert from "node:assert/strict";
import vm from "node:vm";
import {ownerPage} from "./owner.mjs";

const ids=["status","code","copy","devices","secret","pair","list","diag","usage","groqUsage","fallbackStatus","mode",
  "c1d","c1d-confirm","c1d-start","c1d-cancel","c1d-stop","c1d-results","c1d-copy"];

async function mountOwnerPage({secretValue=""}={}){
  const elements=new Map(ids.map(id=>[id,{
    id,value:id==="secret"?secretValue:"",hidden:id==="c1d-confirm"||id==="c1d-results"||id==="c1d-stop"||id==="c1d-copy",
    disabled:false,textContent:"",children:[],onclick:null,
    replaceChildren(){this.children=[];},append(child){this.children.push(child);},remove(){this.removed=true;}
  }]));
  const htmlResponse=ownerPage(new Request("https://owner.test/owner"),{c1dEnabled:true});
  const scriptResponse=ownerPage(new Request("https://owner.test/owner.js"),{c1dEnabled:true});
  const html=await htmlResponse.text(),script=await scriptResponse.text();
  let fetchCalls=0;const requests=[];
  const fetch=async(url,options)=>{fetchCalls++;requests.push({url,options});return {ok:false,status:503,json:async()=>({error:"analytics_unavailable"})};};
  const document={getElementById:id=>elements.get(id)??null,createElement:()=>({})};
  const context={document,window:{addEventListener(){}},navigator:{clipboard:{writeText:async()=>{}}},
    fetch,AbortController,TextDecoder,setTimeout:()=>1,clearTimeout(){},
    confirm(){throw new Error("Native confirm dialogs must not be required.");},console};
  try{new vm.Script(script,{filename:"owner.js"}).runInNewContext(context);}catch(error){console.error("GENERATED_OWNER_JS_BEGIN");console.error(script);console.error("GENERATED_OWNER_JS_END");throw error;}
  return {elements,html,fetchCalls:()=>fetchCalls,requests};
}

test("C1d owner page exposes an inline confirmation and gives a visible ready state",async()=>{
  const app=await mountOwnerPage();
  assert.match(app.html,/id="c1d-confirm"/);
  assert.match(app.elements.get("status").textContent,/ready/i);
  assert.match(app.elements.get("status").textContent,/No model calls/);
  await app.elements.get("c1d").onclick();
  assert.equal(app.elements.get("c1d-confirm").hidden,false);
  assert.match(app.elements.get("status").textContent,/Review the 30-attempt/);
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
  assert.equal(JSON.parse(app.requests[0].options.body).suite,"synthetic-paired-pilot-v1");
  assert.match(app.elements.get("status").textContent,/analytics_unavailable/);
  assert.equal(app.elements.get("secret").value,"");
});
