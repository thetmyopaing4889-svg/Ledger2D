import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {COMMUNICATION_GUIDE_V11} from '../cherry-cloud-gateway/c1c/communication-guide.mjs';
import {COMMUNICATION_GUIDE,COMMUNICATION_GUIDE_ID} from './communication-guide-candidate.mjs';
import {planQualityEnvelope as oldPlan} from '../cherry-cloud-gateway/c1c/quality-envelope.mjs';
import {buildPayload} from '../cherry-cloud-gateway/protocol.mjs';
import {SecurityGate,LIMITS,reserveEstimateForPayload} from '../cherry-cloud-gateway/security.mjs';
import {SKILL_IDS} from '../cherry-cloud-gateway/c1c/skill-router.mjs';

// Load the actual unchanged planner as an isolated in-memory module with ONLY
// its trusted guide declaration replaced. Resolve static relative imports
// against the real source. No runtime dependency on this experiment.
const sourceURL=new URL('../cherry-cloud-gateway/c1c/quality-envelope.mjs',import.meta.url);
const source=readFileSync(sourceURL,'utf8');
const guideDeclaration=/^const guide="[^"\r\n]*";$/gm;
assert.equal([...source.matchAll(guideDeclaration)].length,1);
const candidateSource=source.replace(guideDeclaration,()=> 'const guide='+JSON.stringify(COMMUNICATION_GUIDE)+';')
 .replace(/(from\s+)"(\.\.?\/[^"]+)"/g,(_,prefix,path)=>prefix+JSON.stringify(new URL(path,sourceURL).href));
const {planQualityEnvelope:plan,buildQualityEnvelopePayloads:build}=await import('data:text/javascript;base64,'+Buffer.from(candidateSource).toString('base64'));
const now=1000000000,day=Math.floor(now/86400000)*86400000;
const timing={remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000};
const request=(content)=>({version:1,requestId:'persona-request-0001',taskId:'persona-task-000001',messages:[{role:'user',content}],effort:'complex',maxTokens:4096});
const snapshot=()=>({now,accountAttempts:0,deviceAttempts:0,leaseActive:false,secondaryAllowed:true,diagnosticProvider:'auto',
 cloudflare:{reservedUnits:20,blockedUntil:0,analyticsReadStatus:'ok',analyticsReadAt:now,observedDay:day,observedNeurons:12},
 groq:{dayReservedTokens:0,minuteReservedTokens:0,minuteRequests:0,retryAt:0,minuteTokens:null,dayRequests:null}});
const options={minimumCompletionTokens:2048,timing,requestConsent:true};
const prompts=[
 'မင်္ဂလာပါ',
 'Pending နဲ့ Zero က ဘာကွာလဲ ရှင်းပြပါ။',
 'API ဆိုတာ ဘာလဲ အတိုချုံးပြောပါ',
 'ဒီစာရင်းကို စစ်ပေးပါ။ Synthetic records: A=120, B=80, reported total=210.',
 'အရင်က မှတ်တမ်း ရလဒ် 0 ကို ပြန်စစ်ပြီး အကြောင်းရင်း ရှင်းပြပါ',
 'ဒီဖုန်းကို လူနှစ်ယောက်သုံးတယ်။ ဘယ်သူသုံးနေတာလဲ။',
 'My preferred name for this chat is Sample. Explain backup versus sync.'
];
test('approved compact guide contains neutral address, reasoning and optional follow-up rules',()=>{
 assert.equal(COMMUNICATION_GUIDE_ID,'cherry-communication-v1.1-candidate');
 for(const phrase of ['neutral address','do not guess the speaker','conversation-only','not identity proof or permission','essential reason even in brief explanations','specific follow-up naturally when helpful, not every time','not a human family member'])assert.ok(COMMUNICATION_GUIDE.includes(phrase));
 assert.doesNotMatch(COMMUNICATION_GUIDE,/ပါပါး|မာမား|သမီးလေး/);
});
test('every skill combination fits unchanged system suffix limit for both providers',()=>{
 let max=0;
 for(let mask=0;mask<8;mask++){
  const skills=SKILL_IDS.filter((_,i)=>mask&(1<<i));
  const r=request(prompts[1]),p=build(r,skills);
  for(const provider of ['cloudflare','groq']){
   const text=p.payloads[provider].messages[0].content;
   const base=buildPayload(provider,r).messages[0].content;
   assert.ok(text.startsWith(base));
   assert.equal(text.split(COMMUNICATION_GUIDE).length,2);
   const bytes=Buffer.byteLength(text.slice(base.length));
   assert.ok(bytes<=5000);max=Math.max(max,bytes);
   assert.deepEqual(p.payloads[provider].messages.slice(1),r.messages);
   assert.deepEqual(p.estimates[provider],reserveEstimateForPayload(provider,p.payloads[provider],r.maxTokens));
  }
  assert.equal(p.payloads.cloudflare.messages[0].content,p.payloads.groq.messages[0].content);
 }
 console.log('CommunicationGuide maxSuffixBytes='+max+' guideBytes='+Buffer.byteLength(COMMUNICATION_GUIDE));
});
test('all seven representative questions keep the same route preferences and original messages',()=>{
 for(const prompt of prompts){
  const r=request(prompt),s=snapshot(),p=plan(r,s,{...options,requestConsent:false}),old=oldPlan(r,s,{...options,requestConsent:false});
  assert.equal(p.meta.preferredProvider,old.meta.preferredProvider);
  assert.deepEqual(p.meta.skillIds,old.meta.skillIds);
  assert.equal(p.request.maxTokens,old.request.maxTokens);
  assert.equal(p.request.effort,old.request.effort);
  assert.deepEqual(p.request.messages,r.messages);
  assert.deepEqual(p.meta.eligibleProviders,['cloudflare']);
  assert.equal(p.payloads.cloudflare.messages[0].content,p.payloads.groq.messages[0].content);
 }
});
test('Groq direct planning fits unchanged quota or rejects rather than lowering quality floor',()=>{
 let fit=0,denied=0;
 for(const prompt of prompts){
  try{
   const p=plan(request(prompt),snapshot(),{...options,preferredProvider:'groq',allowAlternate:false});
   assert.equal(p.meta.preferredProvider,'groq');
   assert.ok(p.request.maxTokens>=2048&&p.request.maxTokens<=4096);
   assert.ok(p.meta.estimated.groq.units<=LIMITS.groqMinute);
   fit++;
  }catch(e){if(e.code!=='budget_insufficient')throw e;denied++;}
 }
 assert.ok(fit>0);
 assert.equal(fit+denied,prompts.length);
 console.log('CommunicationGroq fits='+fit+' budgetDenied='+denied+' total='+prompts.length);
});
test('consent, stale analytics, busy state and cancellation remain fail closed',()=>{
 const r=request(prompts[1]);
 assert.throws(()=>plan(r,snapshot(),{...options,preferredProvider:'groq',allowAlternate:false,requestConsent:false}),e=>e.code==='budget_insufficient');
 const stale=snapshot();stale.cloudflare.analyticsReadStatus='http_403';
 assert.throws(()=>plan(r,stale,options),e=>e.code==='analytics_unavailable');
 const busy=snapshot();busy.leaseActive=true;
 assert.throws(()=>plan(r,busy,options),e=>e.code==='busy');
 const abort=new AbortController();abort.abort();
 assert.throws(()=>plan(r,snapshot(),{...options,signal:abort.signal}),e=>e.code==='canceled');
});
test('unchanged real offline SecurityGate admits exact final candidate payload on each provider',async()=>{
 for(const provider of ['cloudflare','groq']){
  let state;
  const gate=new SecurityGate(cb=>{const r=cb(structuredClone(state));state=structuredClone(r.state);return r.value;},()=>now);
  const d=await gate.enroll(await gate.issuePairing(true,provider));
  const r=request('မင်္ဂလာပါ');
  if(provider==='cloudflare')await gate.refreshCloudflareUsage(d.deviceId,d.credential,{requestId:r.requestId},async()=>({neurons:12}));
  const s=await gate.admissionSnapshot(d.deviceId,d.credential);
  const p=plan(r,s,{...options,preferredProvider:provider,allowAlternate:false});
  const lease=await gate.begin(d.deviceId,d.credential,p.request,true,p.payloads,{preferredProvider:provider,allowAlternate:false},true);
  assert.equal(lease.provider,provider);assert.equal(lease.estimatedUnits,p.meta.estimated[provider].units);
  assert.equal(lease.fallbackProvider,null);
  await gate.finish(lease.leaseId,provider,{inputTokens:50,outputTokens:30},'complete');
 }
});

test('compare candidate and baseline Groq capacity by case, including tightest skill mix',()=>{
 const rows=[];
 for(const [i,prompt] of prompts.entries()){
  const r=request(prompt),opts={...options,preferredProvider:'groq',allowAlternate:false};
  const get=planner=>{try{const p=planner(r,snapshot(),opts);return {cap:p.request.maxTokens,units:p.meta.estimated.groq.units};}catch(e){if(e.code!=='budget_insufficient')throw e;return {denied:true};}};
  const before=get(oldPlan),after=get(plan);
  rows.push({case:i+1,before,after});
 }
 console.log('CommunicationBudgetComparison '+JSON.stringify(rows));
 // Do not silently promote a candidate that newly blocks a formerly eligible case.
 assert.ok(rows.every(x=>x.before.denied||!x.after.denied),'candidate newly denies an eligible baseline case');
});

test('Dev integration uses identical tested text and actual planner matches offline candidate',()=>{
 assert.equal(COMMUNICATION_GUIDE_V11,COMMUNICATION_GUIDE);
 for(const prompt of prompts){
  const r=request(prompt),s=snapshot(),opts={...options,requestConsent:false};
  assert.deepEqual(oldPlan(r,s,{...opts,communicationRevision:'v1.1'}),plan(r,s,opts));
 }
});
