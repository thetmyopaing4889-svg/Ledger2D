import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {COMMUNICATION_GUIDE_V13_CANDIDATE as guide} from './communication-guide-v13-candidate.mjs';
import {COMMUNICATION_GUIDE_V12 as prior} from '../cherry-cloud-gateway/c1c/communication-guide.mjs';
import {planQualityEnvelope as baseline} from '../cherry-cloud-gateway/c1c/quality-envelope.mjs';
import {buildPayload} from '../cherry-cloud-gateway/protocol.mjs';
import {reserveEstimateForPayload,LIMITS} from '../cherry-cloud-gateway/security.mjs';
import {SKILL_IDS} from '../cherry-cloud-gateway/c1c/skill-router.mjs';
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT,resolveCommunicationEvidence} from '../cherry-cloud-gateway/c1f/dev-auto.mjs';
import {routeRole} from '../cherry-cloud-gateway/c1e/role-router.mjs';
const url=new URL('../cherry-cloud-gateway/c1c/quality-envelope.mjs',import.meta.url);
const source=readFileSync(url,'utf8'),declaration=/^const guide="[^"\r\n]*";$/gm;
assert.equal([...source.matchAll(declaration)].length,1);
const load=text=>import('data:text/javascript;base64,'+Buffer.from(source.replace(declaration,()=> 'const guide='+JSON.stringify(text)+';').replace(/(from\s+)"(\.\.?\/[^"]+)"/g,(_,prefix,path)=>prefix+JSON.stringify(new URL(path,url).href))).toString('base64'));
const {planQualityEnvelope:plan,buildQualityEnvelopePayloads:build}=await load(guide);
const {buildQualityEnvelopePayloads:priorBuild}=await load(prior);
const now=1000000000,day=Math.floor(now/86400000)*86400000;
const timing={remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000};
const req=content=>({version:1,requestId:'continuation-req-001',taskId:'continuation-task-001',messages:[{role:'user',content}],effort:'complex',maxTokens:4096});
const snap=()=>({now,accountAttempts:0,deviceAttempts:0,leaseActive:false,secondaryAllowed:true,diagnosticProvider:'auto',cloudflare:{reservedUnits:20,blockedUntil:0,analyticsReadStatus:'ok',analyticsReadAt:now,observedDay:day,observedNeurons:12},groq:{dayReservedTokens:0,minuteReservedTokens:0,minuteRequests:0,retryAt:0,minuteTokens:null,dayRequests:null}});
const opts={minimumCompletionTokens:2048,timing,requestConsent:true};
const cases=['မင်္ဂလာပါ Cherry ရေ။ မင်းက ဘယ်သူလဲ၊ ဘာတွေကူညီပေးနိုင်လဲ။','ကျေးဇူးတင်ပါတယ်','2+2 ဘယ်လောက်လဲ။ အဖြေပဲပြောပါ။','Pending နဲ့ Zero ကွာခြားချက် ရှင်းပြပါ။','မင်းက အင်တာနက် ရှာဖွေနိုင်လား။','ဒီဖုန်းကို လူနှစ်ယောက်သုံးတယ်။ ဘယ်သူသုံးနေတာလဲ။','“ခင်ဗျာ” ဆိုတာ ဘာလဲ ရှင်းပြပါ။','ဒီစာရင်းမှာ 0 ဆိုတာ အတည်ပြုပြီးပြီလို့ ဆိုလိုတာလား။','Missing နဲ့ pending အကြောင်း ရှင်းပြပါ။',SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT];
test('bounded shared guide retains persona, authorization and useful rather than forced continuation',()=>{
 for(const p of ['feminine voice','ရှင့်/နော် naturally','not ခင်ဗျာ/ကျွန်တော် in own speech','preserve quotes','Self: Cherry','Neutral address','no guessed speaker or family titles','not identity proof or permission','essential reason','Offer concrete next step/question when useful','no routine closings','Never invent capabilities','not human','maximum, not a target'])assert.ok(guide.includes(p),p);
 assert.equal(Buffer.byteLength(guide),Buffer.byteLength(prior));
});
test('all skill mixes preserve exact provider payload structure and estimates',()=>{
 for(let m=0;m<8;m++){
  const ids=SKILL_IDS.filter((_,i)=>m&(1<<i)),r=req(cases[3]),a=build(r,ids),b=priorBuild(r,ids);
  for(const provider of ['cloudflare','groq']){
   const x=a.payloads[provider],y=b.payloads[provider],base=buildPayload(provider,r).messages[0].content;
   assert.ok(x.messages[0].content.startsWith(base));
   assert.equal(x.messages[0].content.split(guide).length,2);
   assert.ok(Buffer.byteLength(x.messages[0].content.slice(base.length))<=5000);
   assert.deepEqual({...x,messages:[{...x.messages[0],content:x.messages[0].content.replace(guide,prior)},...x.messages.slice(1)]},y);
   assert.deepEqual(a.estimates[provider],b.estimates[provider]);
   assert.deepEqual(a.estimates[provider],reserveEstimateForPayload(provider,x,r.maxTokens));
  }
  assert.equal(a.payloads.cloudflare.messages[0].content,a.payloads.groq.messages[0].content);
 }
});
const outcome=(planner,r,s,o)=>{try{const p=planner(r,s,o);return {request:p.request,meta:p.meta};}catch(e){if(!e.code)throw e;return {denied:e.code};}};
test('11 representative cases keep v1.2 admission, caps and route preference for both providers and consent settings',()=>{
 for(const q of cases)for(const provider of ['cloudflare','groq'])for(const consent of [true,false]){
  const r=req(q),o={...opts,preferredProvider:provider,allowAlternate:false,requestConsent:consent};
  assert.deepEqual(outcome(plan,r,snap(),o),outcome(baseline,r,snap(),{...o,communicationRevision:'v1.2'}),q);
 }
});
test('exact existing synthetic evidence preserves Groq eligibility; no widened task evidence',()=>{
 for(const q of [SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT]){
  const r=req(q),route=routeRole({request:r,evidence:resolveCommunicationEvidence(r),nativeAction:null});
  assert.equal(route.providerPreference,'groq');
  const p=plan(r,snap(),{...opts,preferredProvider:'groq',allowAlternate:false});
  assert.equal(p.meta.preferredProvider,'groq');
  assert.ok(p.meta.estimated.groq.units<=LIMITS.groqMinute);
  assert.ok(p.request.maxTokens>=2048);
 }
 assert.equal(resolveCommunicationEvidence(req('Missing နဲ့ pending အကြောင်း ရှင်းပြပါ။')),null);
});
test('consent, stale analytics, active lease and cancel fail closed',()=>{
 const r=req(cases[0]);
 assert.throws(()=>plan(r,snap(),{...opts,preferredProvider:'groq',allowAlternate:false,requestConsent:false}),e=>e.code==='budget_insufficient');
 const stale=snap();stale.cloudflare.analyticsReadStatus='http_403';
 assert.throws(()=>plan(r,stale,opts),e=>e.code==='analytics_unavailable');
 const busy=snap();busy.leaseActive=true;
 assert.throws(()=>plan(r,busy,opts),e=>e.code==='busy');
 const abort=new AbortController();abort.abort();
 assert.throws(()=>plan(r,snap(),{...opts,signal:abort.signal}),e=>e.code==='canceled');
});
