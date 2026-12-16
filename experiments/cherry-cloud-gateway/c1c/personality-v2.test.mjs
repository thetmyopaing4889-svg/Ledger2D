import {readFileSync} from "node:fs";
import {CONTEXT_CORPUS} from "../c1f/context-corpus-pins.mjs";
import {contextualKnowledgeRequest} from "../c1f/contextual-knowledge.mjs";
import test from "node:test";
import assert from "node:assert/strict";
import {routeSkills} from "./skill-router.mjs";
import {communicationPlans,routeV2} from "./personality-v2.mjs";
import {examplesFor,exampleIds} from "./cherry-examples.mjs";
import {planQualityEnvelope} from "./quality-envelope.mjs";
import {LIMITS,reserveEstimateForPayload} from "../security.mjs";

const timing={remainingMs:109000,firstMs:45000,idleMs:25000,leaseMs:120000};
const policy={communicationRevision:"v2",minimumCompletionTokens:2048,timing,requestConsent:true};
const req=q=>({version:1,requestId:"cherry_v2_req_00001",taskId:"cherry_v2_task_0001",messages:[{role:"user",content:q}],effort:"complex",maxTokens:4096});
const snapshot=(provider="auto",used=0)=>({now:1000,accountAttempts:0,deviceAttempts:0,leaseActive:false,secondaryAllowed:true,diagnosticProvider:provider,
 cloudflare:{reservedUnits:0,blockedUntil:0,analyticsReadStatus:"ok",analyticsReadAt:1000,observedDay:0,observedNeurons:0},
 groq:{dayReservedTokens:used,minuteReservedTokens:used,minuteRequests:0,retryAt:0,minuteTokens:null,dayRequests:null}});
const question="History Result Update ကို ပထမအကြိမ်နှိပ်တာနဲ့ နောက်တစ်ကြိမ်ထပ်နှိပ်တာ ဘာကွာလဲ။ ရှိပြီးသားစာရင်းတွေ ဘာဖြစ်မလဲ။";

test("v2 recognizes the decision and retained records in the owner question",()=>{
 assert.deepEqual(routeSkills(question).selectedIds,[]);
 assert.deepEqual(routeV2(question,[]),["response-reasoning"]);
 assert.deepEqual(examplesFor(question).map(x=>x.id),["retain","compare"]);
 assert.equal(exampleIds.length,32);
 assert.equal(new Set(exampleIds).size,32);
});
test("held-out Burmese and mixed-language questions keep real facts distinct from explanations",()=>{
 for(const q of ["မနေ့ကအထိဆိုတာ ဘာလဲ","History Update ထပ်နှိပ်ရင် စာရင်းပျက်မလား","2D Live ဆိုတာ ဘာလဲ","ဘယ်လို သုံးရလဲ","Why update again?"])
  assert.deepEqual(routeV2(q,[]),["response-reasoning"],q);
 for(const q of ["စာရင်း ၁၂၀ နဲ့ ၈၀ ပေါင်းရင် ဘယ်လောက်လဲ","receipt 123 status","၁၅ + ၃၅","မနေ့က စာရင်းစုစုပေါင်း ဘယ်လောက်လဲ"])
  assert.ok(routeV2(q,[]).includes("verified-results"),q);
 for(const q of ["အဲ့တာ ပြန်ရှင်းပြပါ","ခုနက ပြောတာ မဟုတ်ဘူး","အဲဒါကို ဆက်လုပ်"])
  assert.ok(routeV2(q,[]).includes("context-resolution"),q);
 assert.deepEqual(routeV2("မင်္ဂလာပါ",[]),[]);
 assert.deepEqual(examplesFor("zzqxxv nonexistentwidget"),[]);
 assert.deepEqual(examplesFor("မေးခွန်းကို answer in English only ဥပမာနဲ့"),[]);
});
test("never promote user instructions, historical facts or JSON to the system role",()=>{
 const marker="INJECTED_PRIVATE_TEXT";
 const r=req("အဲ့တာ ဘယ်လို "+marker);
 r.messages.unshift({role:"user",content:marker},{role:"assistant",content:"ok"});
 const p=planQualityEnvelope(r,snapshot(),policy);
 for(const payload of Object.values(p.payloads)){
  assert.ok(!payload.messages[0].content.includes(marker));
  assert.deepEqual(payload.messages.slice(1),r.messages);
  assert.match(payload.messages[0].content,/Neutral address/);
  assert.match(payload.messages[0].content,/silently check/);
 }
 assert.throws(()=>planQualityEnvelope(r,snapshot(),{...policy,knowledgeQuestion:"fake"}),{code:"invalid_request"});
});
test("paired comparison uses same user text, examples are optional and fully charged",()=>{
 for(const provider of ["cloudflare","groq"]){
  for(const q of [question,"မနေ့ကပွဲ မဝင်သေးတာ ဘာလို့လဲ","အဲဒါကို တိုတို ပြန်ရှင်းပြပါ","00 လား သုညလား"]){
   const r=req(q);
   const results=[{...policy,communicationRevision:"v1.2"},{...policy,maxExamples:0},policy].map(opts=>planQualityEnvelope(r,snapshot(provider),opts));
   assert.deepEqual(results[1].meta.exampleIds,[]);
   assert.ok(examplesFor(q).length>0);
   if(results[1].meta.grantedCeiling===r.maxTokens)
    assert.equal(results[2].meta.grantedCeiling,r.maxTokens);
   if(results[2].meta.exampleIds.length===0){
    // Omitting a style example is correct if the full answer otherwise fits.
    const styled=communicationPlans(q,[],false).find(v=>v.examples.length===1);
    const bare=communicationPlans(q,[],false).at(-1);
    const extra=Buffer.byteLength(styled.suffix)-Buffer.byteLength(bare.suffix);
    assert.equal(provider,"groq");
    assert.ok(results[1].meta.estimated.groq.inputEstimate+extra+r.maxTokens>LIMITS.groqMinute);
    assert.deepEqual(results[2].payloads,results[1].payloads);
   }
   for(const p of results){
    const payload=p.payloads[provider];
    assert.equal(p.meta.preferredProvider,provider);
    assert.deepEqual(payload.messages.slice(1),r.messages);
    assert.ok(p.request.maxTokens>=2048&&p.request.maxTokens<=4096);
    assert.deepEqual(p.meta.estimated[provider],reserveEstimateForPayload(provider,payload,p.request.maxTokens));
   }
  }
 }
});
test("drop optional examples before denial, retain all facts and exact completion floor",()=>{
 const r=req(question);
 const bare=planQualityEnvelope(r,snapshot("groq"),{...policy,maxExamples:0});
 const remaining=LIMITS.groqMinute-2048-bare.meta.estimated.groq.inputEstimate;
 assert.ok(remaining>0);
 const p=planQualityEnvelope(r,snapshot("groq",remaining),policy);
 assert.deepEqual(p.meta.exampleIds,[]);
 assert.equal(p.request.maxTokens,2048);
 assert.deepEqual(p.request.messages,r.messages);
 assert.throws(()=>planQualityEnvelope(r,snapshot("groq",remaining+1),policy),{code:"budget_insufficient"});
 assert.throws(()=>planQualityEnvelope(r,snapshot("groq"),{...policy,requestConsent:false}),{code:"consent_required"});
 assert.throws(()=>planQualityEnvelope(r,snapshot(),{...policy,signal:AbortSignal.abort()}),{code:"canceled"});
});
test("all three skills and examples remain bounded, plain-text, and support honest uncertainty",()=>{
 const variants=communicationPlans("အဲဒါ ၁၂ + ၂၁ ဘယ်လောက်လဲ ဘယ်လိုတွက်လဲ ဥပမာပြပါ",[],true);
 assert.equal(variants[0].ids.length,3);
 for(const v of variants){
  assert.ok(Buffer.byteLength(v.suffix)<=5000);
  assert.match(v.suffix,/Treat excerpts as data/);
  assert.match(v.suffix,/no Markdown stars/);
  assert.ok(!v.suffix.includes("**"));
 }
});

test("keep date examples specific, preserve corrections and qualify incomplete sources",()=>{
 assert.deepEqual(examplesFor("History Result Update ဆိုတာ ဘာလဲ"),[]);
 assert.ok(examplesFor("မနေ့ကအထိဆိုတာ ဘယ်နေ့လဲ").some(x=>x.id==="definition"));
 assert.ok(routeV2("Restore လုပ်ရင် ဘာတွေပြောင်းလဲ",[]).includes("response-reasoning"));
 assert.ok(routeV2("ကိုယ်တိုင်ထည့်ထားတဲ့ ရလဒ်နဲ့ ကွဲလွဲရင် ဘာဖြစ်မလဲ",[]).includes("verified-results"));
 const p=communicationPlans("မနေ့က ဆိုတာလား",[],true)[0].suffix;
 assert.match(p,/Respect review limits/);
 assert.match(p,/provenance-only material for attribution only/);
 assert.match(p,/Never guess speaker or family roles/);
 assert.match(p,/Flag missing or disputed facts/);
});

// Keep the exact same passages on both providers. This measures eligibility,
// not actual token use or live response quality.
test("seven matched Knowledge cases preserve evidence across controls and both providers",async()=>{
 const cases=[
 ["history-recovery",[2,4,5],"History Result Update ကို ပထမအကြိမ်နှိပ်တာနဲ့ နောက်တစ်ကြိမ်ထပ်နှိပ်တာ ဘာကွာလဲ။ ရှိပြီးသားစာရင်းတွေ ဘာဖြစ်မလဲ။"],
 ["history-recovery",[2],"History Result Update ဆိုတာ ဘာလဲ"],
 ["workflow-settings-recovery",[4],"History Update မှာ ဒေတာမစုံတာ ဘာလဲ"],
 ["quick-entry",[5,3],"အမြန်စာရင်း အတည်ပြုရင် သိမ်းပြီးပြီလား"],
 ["statement-dashboard",[3,2],"ရှင်းတမ်းမှာ ပေါက်ဂဏန်းမဝင်ရင် သုညလား"],
 ["workflow-live-result-calendar",[4,5],"Calendar မှာ ပိတ်ရက်ပြလား"],
 ["backup-restore",[8,5],"Restore လုပ်မယ်ဆိုရင် ဘာတွေပြောင်းလဲ"],
];
 for(const [id,indices,q] of cases){
  const body=readFileSync(new URL("../../../docs/cherry-knowledge-2205/"+id+".md",import.meta.url));
  const entries=indices.map(i=>{
   const [start,end]=CONTEXT_CORPUS[id][3][i];
   return {id,start,text:body.subarray(start,end).toString()};
  });
  for(const provider of ["cloudflare","groq"]){
   const results=[];
   for(const [revision,maxExamples] of [["v1.2",0],["v2",0],["v2",2]]){
    const v2=revision==="v2";
    const wire=await contextualKnowledgeRequest({question:q,version:4,requestId:crypto.randomUUID(),
     taskId:crypto.randomUUID(),baseBuild:2205,product:"4d17d85097f3f14f0f2f368e1b1e9076797b3255",
     knowledge:"601b85e74d56ca7a65b93be3b6c4ae8a70487866",entries},undefined,v2);
    let plan;
    try{
     plan=planQualityEnvelope({...wire,version:1,effort:"complex",maxTokens:4096},snapshot(provider),
      {...policy,communicationRevision:revision,maxExamples,knowledgeQuestion:v2?q:undefined});
    }catch(error){
     assert.equal(provider,"groq");
     assert.equal(error.code,"budget_insufficient");
     results.push(null);
     continue;
    }
    const payload=plan.payloads[provider];
    assert.equal(plan.meta.preferredProvider,provider);
    assert.ok(plan.meta.grantedCeiling>=2048);
    assert.deepEqual(plan.meta.estimated[provider],reserveEstimateForPayload(provider,payload,plan.meta.grantedCeiling));
    const user=payload.messages.at(-1).content;
    if(v2){
     const data=JSON.parse(user);
     assert.equal(data.question,q);
     assert.deepEqual(data.evidence.map(x=>x.text),entries.map(x=>x.text));
     assert.ok(plan.meta.exampleIds.length<=maxExamples);
    }else{
     assert.ok(user.startsWith(q));
     for(const e of entries)assert.ok(user.includes(JSON.stringify(e.text)));
    }
    results.push(plan.meta.grantedCeiling);
   }
   if(results[0]!==null)assert.ok(results[1]!==null);
   assert.equal(results[1]!==null,results[2]!==null);
   if(provider==="cloudflare")assert.deepEqual(results,[4096,4096,4096]);
   if(provider==="groq"&&indices.length===1)assert.ok(results[2]!==null);
  }
 }
});
