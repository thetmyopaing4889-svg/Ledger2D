import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {COMMUNICATION_GUIDE_V12_CANDIDATE as guide} from './communication-guide-v12-candidate.mjs';
import {COMMUNICATION_GUIDE_V11 as prior,COMMUNICATION_GUIDE_V12 as integrated} from '../cherry-cloud-gateway/c1c/communication-guide.mjs';
import {planQualityEnvelope as baseline,buildQualityEnvelopePayloads as baselineBuild} from '../cherry-cloud-gateway/c1c/quality-envelope.mjs';
import {buildPayload} from '../cherry-cloud-gateway/protocol.mjs';
import {SecurityGate,LIMITS,reserveEstimateForPayload} from '../cherry-cloud-gateway/security.mjs';
import {SKILL_IDS} from '../cherry-cloud-gateway/c1c/skill-router.mjs';
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT,resolveCommunicationEvidence} from '../cherry-cloud-gateway/c1f/dev-auto.mjs';
import {routeRole} from '../cherry-cloud-gateway/c1e/role-router.mjs';

// Reuse the actual planner, substituting only its legacy guide in a temporary
// module. Baseline v1.1 is independently read from unmodified runtime code.
const url=new URL('../cherry-cloud-gateway/c1c/quality-envelope.mjs',import.meta.url);
const source=readFileSync(url,'utf8');
const declaration=/^const guide="[^"\r\n]*";$/gm;
assert.equal([...source.matchAll(declaration)].length,1);
const variant=text=>source.replace(declaration,()=> 'const guide='+JSON.stringify(text)+';')
 .replace(/(from\s+)"(\.\.?\/[^"]+)"/g,(_,prefix,path)=>prefix+JSON.stringify(new URL(path,url).href));
const load=text=>import('data:text/javascript;base64,'+Buffer.from(variant(text)).toString('base64'));
const {planQualityEnvelope:plan,buildQualityEnvelopePayloads:build}=await load(guide);
const {buildQualityEnvelopePayloads:priorBuild}=await load(prior);
const now=1000000000,day=Math.floor(now/86400000)*86400000;
const timing={remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000};
const req=content=>({version:1,requestId:'persona-request-0001',taskId:'persona-task-000001',messages:[{role:'user',content}],effort:'complex',maxTokens:4096});
const snap=()=>({now,accountAttempts:0,deviceAttempts:0,leaseActive:false,secondaryAllowed:true,diagnosticProvider:'auto',cloudflare:{reservedUnits:20,blockedUntil:0,analyticsReadStatus:'ok',analyticsReadAt:now,observedDay:day,observedNeurons:12},groq:{dayReservedTokens:0,minuteReservedTokens:0,minuteRequests:0,retryAt:0,minuteTokens:null,dayRequests:null}});
const opts={minimumCompletionTokens:2048,timing,requestConsent:true};
const prompts=['မင်္ဂလာပါ','Pending နဲ့ Zero က ဘာကွာလဲ ရှင်းပြပါ။','API ဆိုတာ ဘာလဲ အတိုချုံးပြောပါ','ဒီစာရင်းကို စစ်ပေးပါ။ Synthetic records: A=120, B=80, reported total=210.','အရင်က မှတ်တမ်း ရလဒ် 0 ကို ပြန်စစ်ပြီး အကြောင်းရင်း ရှင်းပြပါ','ဒီဖုန်းကို လူနှစ်ယောက်သုံးတယ်။ ဘယ်သူသုံးနေတာလဲ။','My preferred name for this chat is Sample. Explain backup versus sync.',SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT,'“ခင်ဗျာ” ဆိုတာ ဘာကိုဆိုလိုတာလဲ ရှင်းပြပါ။','မင်းက လူအစစ်လား။'];
test('persona wording and byte budget',()=>{
 for(const p of ['natural feminine voice','ရှင့်/နော် as apt','not ခင်ဗျာ/ကျွန်တော် in own speech','preserve quotes','Self: Cherry','Neutral address','no guessed speaker or family titles','not identity proof or permission','essential reasons','no padding or repetition','only if helpful','not human'])assert.ok(guide.includes(p),p);
 assert.equal(Buffer.byteLength(guide),Buffer.byteLength(prior));
});
test('all eight skill mixes keep exact serialized size and estimates across providers',()=>{
 for(let m=0;m<8;m++){
  const ids=SKILL_IDS.filter((_,i)=>m&(1<<i)),r=req(prompts[1]),a=build(r,ids),b=priorBuild(r,ids);
  for(const provider of ['cloudflare','groq']){
   const x=a.payloads[provider],y=b.payloads[provider],base=buildPayload(provider,r).messages[0].content;
   assert.ok(x.messages[0].content.startsWith(base));
   assert.equal(x.messages[0].content.split(guide).length,2);
   assert.ok(Buffer.byteLength(x.messages[0].content.slice(base.length))<=5000);
   assert.deepEqual(x.messages.slice(1),r.messages);
   assert.deepEqual({...x,messages:[{...x.messages[0],content:x.messages[0].content.replace(guide,prior)},...x.messages.slice(1)]},y);
   assert.deepEqual(a.estimates[provider],b.estimates[provider]);
   assert.deepEqual(a.estimates[provider],reserveEstimateForPayload(provider,x,r.maxTokens));
  }
  assert.equal(a.payloads.cloudflare.messages[0].content,a.payloads.groq.messages[0].content);
 }
});
const outcome=(planner,r,s,o)=>{try{const p=planner(r,s,o);return {request:p.request,meta:p.meta};}catch(e){if(!e.code)throw e;return {denied:e.code};}};
test('candidate and v1.1 have same planner disposition, cap and routing for representative queries',()=>{
 for(const q of prompts)for(const provider of ['cloudflare','groq'])for(const consent of [true,false]){
  const r=req(q),o={...opts,preferredProvider:provider,allowAlternate:false,requestConsent:consent};
  assert.deepEqual(outcome(plan,r,snap(),o),outcome(baseline,r,snap(),{...o,communicationRevision:'v1.1'}),q);
 }
});
test('both existing exact synthetic tasks retain direct Groq preference and eligibility',()=>{
 for(const q of [SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT]){
  const r=req(q),route=routeRole({request:r,evidence:resolveCommunicationEvidence(r),nativeAction:null});
  assert.equal(route.providerPreference,'groq');
  const p=plan(r,snap(),{...opts,preferredProvider:'groq',allowAlternate:false});
  assert.equal(p.meta.preferredProvider,'groq');
  assert.ok(p.request.maxTokens>=2048&&p.request.maxTokens<=4096);
  assert.ok(p.meta.estimated.groq.units<=LIMITS.groqMinute);
 }
});
test('existing consent, analytics, lease and cancellation boundaries remain fail closed',()=>{
 const r=req(prompts[0]);
 assert.throws(()=>plan(r,snap(),{...opts,preferredProvider:'groq',allowAlternate:false,requestConsent:false}),e=>e.code==='budget_insufficient');
 const stale=snap();stale.cloudflare.analyticsReadStatus='http_403';
 assert.throws(()=>plan(r,stale,opts),e=>e.code==='analytics_unavailable');
 const busy=snap();busy.leaseActive=true;
 assert.throws(()=>plan(r,busy,opts),e=>e.code==='busy');
 const abort=new AbortController();abort.abort();
 assert.throws(()=>plan(r,snap(),{...opts,signal:abort.signal}),e=>e.code==='canceled');
});
test('unchanged SecurityGate admits exact candidate payload for both selected providers offline',async()=>{
 for(const provider of ['cloudflare','groq']){
  let state;
  const gate=new SecurityGate(cb=>{const r=cb(structuredClone(state));state=structuredClone(r.state);return r.value;},()=>now);
  const d=await gate.enroll(await gate.issuePairing(true,provider));
  const r=req('မင်္ဂလာပါ');
  if(provider==='cloudflare')await gate.refreshCloudflareUsage(d.deviceId,d.credential,{requestId:r.requestId},async()=>({neurons:12}));
  const s=await gate.admissionSnapshot(d.deviceId,d.credential);
  const p=plan(r,s,{...opts,preferredProvider:provider,allowAlternate:false});
  const lease=await gate.begin(d.deviceId,d.credential,p.request,true,p.payloads,{preferredProvider:provider,allowAlternate:false},true);
  assert.equal(lease.provider,provider);assert.equal(lease.estimatedUnits,p.meta.estimated[provider].units);
  assert.equal(lease.fallbackProvider,null);
  await gate.finish(lease.leaseId,provider,{inputTokens:50,outputTokens:30},'complete');
 }
});

test('runtime v1.2 planner matches previously isolated candidate exactly',()=>{
 assert.equal(integrated,guide);
 for(const q of prompts)for(const provider of ['cloudflare','groq']){
  const r=req(q),o={...opts,preferredProvider:provider,allowAlternate:false};
  assert.deepEqual(outcome(baseline,r,snap(),{...o,communicationRevision:'v1.2'}),outcome(plan,r,snap(),o));
 }
});
