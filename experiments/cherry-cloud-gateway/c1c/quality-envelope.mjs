// Offline C1c quality-envelope experiment. No dispatch, client route or quota mutation.
import {communicationPlans} from "./personality-v2.mjs";
import {buildPayload,validateRequest,ProtocolError} from "../protocol.mjs";
import {LIMITS,LEASE_MS,reserveEstimateForPayload} from "../security.mjs";
import {compileSkillLibrary,routeSkills,assembleSkillText} from "./skill-router.mjs";
import {selectRecentHistory} from "./prepare-request.mjs";
import {catalog,files} from "./skill-library.mjs";
import {COMMUNICATION_GUIDE_V11,COMMUNICATION_GUIDE_V12,COMMUNICATION_REVISIONS} from "./communication-guide.mjs";
import {buildStructuredTaskPayloads,sealStructuredTaskPlan} from "../c1f/structured-task.mjs";
const library=compileSkillLibrary(catalog,files);
export const QUALITY_ENVELOPE_ID="quality-envelope-v1";
const contextLimit=Object.freeze({cloudflare:256000,groq:131072});
const providers=["cloudflare","groq"];
const guide="Response policy: Decide the useful answer depth yourself. Be brief when sufficient, reason carefully and cover all requested parts when necessary. The completion ceiling is a maximum, not a target. Do not pad an answer merely to use the available budget.";
const check=(ok,code)=>{if(!ok)throw new ProtocolError(code);};
const nonnegative=n=>Number.isSafeInteger(n)&&n>=0;
const utf8=s=>new TextEncoder().encode(s).length;
const validAllowance=v=>v===null||(v&&nonnegative(v.remaining)&&nonnegative(v.resetAt));

function validateSnapshot(s){
 check(s&&nonnegative(s.now)&&nonnegative(s.accountAttempts)&&nonnegative(s.deviceAttempts)&&
   typeof s.leaseActive==="boolean"&&typeof s.secondaryAllowed==="boolean"&&
   ["auto",...providers].includes(s.diagnosticProvider),"state_unavailable");
 check(s.cloudflare&&nonnegative(s.cloudflare.reservedUnits)&&nonnegative(s.cloudflare.blockedUntil)&&
   s.groq&&nonnegative(s.groq.dayReservedTokens)&&nonnegative(s.groq.minuteReservedTokens)&&
   nonnegative(s.groq.minuteRequests)&&nonnegative(s.groq.retryAt)&&
   validAllowance(s.groq.minuteTokens)&&validAllowance(s.groq.dayRequests),"state_unavailable");
 return s;
}
function freshCloudflare(s){
 const c=s.cloudflare,day=Math.floor(s.now/86400000)*86400000;
 return c.analyticsReadStatus==="ok"&&nonnegative(c.analyticsReadAt)&&c.analyticsReadAt>=day&&
  c.analyticsReadAt<=s.now&&s.now-c.analyticsReadAt<=60000&&c.observedDay===day&&
  Number.isFinite(c.observedNeurons)&&c.observedNeurons>=0&&c.reservedUnits>=Math.ceil(c.observedNeurons);
}
function fits(s,provider,estimate,consent){
 if(estimate.inputEstimate+estimate.outputCap>contextLimit[provider])return false;
 if(provider==="cloudflare")return s.diagnosticProvider!=="groq"&&freshCloudflare(s)&&
  s.cloudflare.blockedUntil<=s.now&&estimate.units<=LIMITS.cloudflareDay-s.cloudflare.reservedUnits;
 const g=s.groq;
 if(s.diagnosticProvider==="cloudflare"||!s.secondaryAllowed||consent!==true||g.retryAt>s.now||
   g.minuteRequests>=LIMITS.groqRpm||estimate.units>LIMITS.groqDay-g.dayReservedTokens||
   estimate.units>LIMITS.groqMinute-g.minuteReservedTokens)return false;
 if(g.minuteTokens&&g.minuteTokens.resetAt>s.now&&g.minuteTokens.remaining<estimate.units)return false;
 if(g.dayRequests&&g.dayRequests.resetAt>s.now&&g.dayRequests.remaining<1)return false;
 return true;
}
function checkTiming(t){
 check(t&&[t.remainingMs,t.firstMs,t.idleMs,t.leaseMs].every(nonnegative),"deadline_too_short");
 check(t.remainingMs>=100000&&t.firstMs>=45000&&t.idleMs>=25000&&
   t.leaseMs<=LEASE_MS&&t.leaseMs>=105000,"deadline_too_short");
}
function candidate(request,cap,suffix){
 const effective=validateRequest({...request,maxTokens:cap});
 const payloads={},estimates={};
 for(const provider of providers){
  const payload=buildPayload(provider,effective);
  payload.messages[0].content+=suffix;
  payloads[provider]=payload;
  estimates[provider]=reserveEstimateForPayload(provider,payload,cap);
 }
 return {request:effective,payloads,estimates};
}

// Shared payload construction for the fixed matched quality experiment and the
// normal offline planner. Only server-owned diagnostic code may choose skills.
function qualitySuffix(skillIds,communicationRevision="legacy"){
 check(COMMUNICATION_REVISIONS.includes(communicationRevision),"invalid_request");
 const skills=assembleSkillText(library,skillIds);
 const suffix="\n\n"+(communicationRevision==="v1.2"?COMMUNICATION_GUIDE_V12:communicationRevision==="v1.1"?COMMUNICATION_GUIDE_V11:guide)+(skills.text?"\n\n"+skills.text:"");
 check(utf8(suffix)<=5000,"invalid_request");
 return suffix;
}
export function buildQualityEnvelopePayloads(requestInput,skillIds){
 const request=validateRequest(requestInput);
 check(["complex","deep"].includes(request.effort)&&Array.isArray(skillIds),"invalid_request");
 return candidate(request,request.maxTokens,qualitySuffix(skillIds));
}

// Internal experiment only: trusted caller supplies a quality floor and upper envelope.
// Neither is inferred from keywords. A result is advisory, not admission or fallback permission.
export function planQualityEnvelope(requestInput,snapshot,{minimumCompletionTokens,timing,requestConsent=false,signal,
 preferredProvider=null,allowAlternate=true,communicationRevision="legacy",knowledgeQuestion,maxExamples=2}={}){
 const request=validateRequest(requestInput);
 check(["complex","deep"].includes(request.effort),"budget_insufficient");
 check(Number.isSafeInteger(minimumCompletionTokens)&&minimumCompletionTokens>=64&&
   minimumCompletionTokens<=request.maxTokens,"invalid_request");
 check(typeof requestConsent==="boolean","invalid_request");
 check(preferredProvider===null||["cloudflare","groq"].includes(preferredProvider),"invalid_request");
 check(typeof allowAlternate==="boolean","invalid_request");
 check(!signal?.aborted,"canceled");checkTiming(timing);
 const s=validateSnapshot(snapshot);
 check(!s.leaseActive,"busy");
 check(s.accountAttempts<LIMITS.attemptsDay&&s.deviceAttempts<LIMITS.deviceDay,"quota_exhausted");
 if(s.diagnosticProvider==="groq")check(s.secondaryAllowed&&requestConsent,"consent_required");
 // An owner diagnostic pin always overrides the role preference. Cloudflare
 // must have a fresh same-day usage observation when it is the selected primary.
 const pinned=s.diagnosticProvider!=="auto";
 const primary=pinned?s.diagnosticProvider:(preferredProvider??"cloudflare");
 if(primary==="cloudflare")check(freshCloudflare(s),"analytics_unavailable");
 const alternate=primary==="cloudflare"?"groq":"cloudflare";
 const providerOrder=pinned?[primary]:(allowAlternate?[primary,alternate]:[primary]);
 const history=selectRecentHistory(request.messages);
 const content=request.messages.at(-1).content;
 const v2=communicationRevision==="v2";
 check(Number.isInteger(maxExamples)&&maxExamples>=0&&maxExamples<=2,"invalid_request");
 if(v2&&knowledgeQuestion!==undefined){
  check(typeof knowledgeQuestion==="string"&&knowledgeQuestion.trim()&&knowledgeQuestion.length<=320,"invalid_request");
  let data;
  try{data=JSON.parse(content);}catch{throw new ProtocolError("invalid_request");}
  check(data?.question===knowledgeQuestion&&data.build===2205&&Array.isArray(data.evidence),"invalid_request");
 }
 const plans=v2?communicationPlans(knowledgeQuestion??content,history,knowledgeQuestion!==undefined,maxExamples):null;
 const ids=v2?plans[0].ids:routeSkills(content,{recentTurns:history}).selectedIds;
 const variants=plans??[{suffix:qualitySuffix(ids,communicationRevision),examples:[]}];
 // Check the full input with no optional examples first. An example may
 // never force a provider change or disqualify an otherwise viable fallback.
 let chosen=null,planningProvider=null,exampleIds=[];
 for(const provider of providerOrder){
  let variant=variants.at(-1);
  if(variants.length>1){
   const floor=candidate(request,minimumCompletionTokens,variant.suffix);
   if(!fits(s,provider,floor.estimates[provider],requestConsent))continue;
   const required=providerOrder.filter(p=>fits(s,p,floor.estimates[p],requestConsent));
   const ceiling=candidate(request,request.maxTokens,variant.suffix);
   const keep=providerOrder.filter(p=>fits(s,p,ceiling.estimates[p],requestConsent));
   for(const option of variants.slice(0,-1)){
    const trial=candidate(request,minimumCompletionTokens,option.suffix);
    if(!required.every(p=>fits(s,p,trial.estimates[p],requestConsent)))continue;
    const upper=candidate(request,request.maxTokens,option.suffix);
    if(!keep.every(p=>fits(s,p,upper.estimates[p],requestConsent)))continue;
    variant=option;break;
   }
  }
  let low=minimumCompletionTokens,high=request.maxTokens,best=null;
  while(low<=high){
   check(!signal?.aborted,"canceled");
   const mid=Math.floor((low+high)/2),trial=candidate(request,mid,variant.suffix);
   if(fits(s,provider,trial.estimates[provider],requestConsent)){best=trial;low=mid+1;}
   else high=mid-1;
  }
  if(best){chosen=best;planningProvider=provider;exampleIds=variant.examples;break;}
 }
 check(chosen,"budget_insufficient");
 check(!signal?.aborted,"canceled");
 const eligibleProviders=providerOrder.filter(p=>fits(s,p,chosen.estimates[p],requestConsent));
 return Object.freeze({policy:QUALITY_ENVELOPE_ID,request:chosen.request,payloads:chosen.payloads,
  meta:Object.freeze({preferredProvider:planningProvider,eligibleProviders,providerOrder:[...providerOrder],requestedProviderPreference:preferredProvider??"cloudflare",requestedCeiling:request.maxTokens,
   grantedCeiling:chosen.request.maxTokens,minimumCompletionTokens,
   ceilingReduced:chosen.request.maxTokens<request.maxTokens,effort:request.effort,
   skillIds:[...ids],...(v2?{exampleIds}:{}),messageCount:request.messages.length,
   estimated:chosen.estimates,actualUsage:null,advisory:true})});
}

// Server-only exact-fixture planner. It applies the same selected skills,
// communication guide, timing and quota fit as the ordinary quality envelope,
// then transforms only the Groq task payload to strict non-stream JSON Schema.
// Stage-specific projection of the existing response-reasoning skill: the
// structured provider returns facts only, while the explanation provider uses
// the original full applicable skills. Keep the exact canonical skill library.
const structuredReasoningProjection="Skill: response-reasoning (v0.1.2; structured task stage)\nIdentify the actual requested outcome and confirmed constraints. Reason carefully, cover all requested facts and verify completeness. Match depth to need; resolve missing material context or abstain. No padding, invented certainty or redundant model call. User-facing language, examples, explanations and next steps belong only to the later explanation when needed.";
export function planStructuredTaskEnvelope(requestInput,snapshot,{minimumCompletionTokens,timing,requestConsent=false,
 signal,communicationRevision='v1.2',projectStructuredReasoning=false}={}){
 const request=validateRequest(requestInput);
 check(['complex','deep'].includes(request.effort),'budget_insufficient');
 check(Number.isSafeInteger(minimumCompletionTokens)&&minimumCompletionTokens>=64&&
  minimumCompletionTokens<=request.maxTokens,'invalid_request');
 check(typeof requestConsent==='boolean','invalid_request');
 check(requestConsent,'consent_required');
 check(!signal?.aborted,'canceled');checkTiming(timing);
 const s=validateSnapshot(snapshot);
 check(!s.leaseActive,'busy');
 check(s.accountAttempts<LIMITS.attemptsDay&&s.deviceAttempts<LIMITS.deviceDay,'quota_exhausted');
 check(s.diagnosticProvider!=='cloudflare','provider_pinned');
 if(s.diagnosticProvider==='groq')check(s.secondaryAllowed,'consent_required');
 const history=selectRecentHistory(request.messages);
 const route=routeSkills(request.messages.at(-1).content,{recentTurns:history});
 const fullSuffix=qualitySuffix(route.selectedIds,communicationRevision);
 check(typeof projectStructuredReasoning==='boolean','invalid_request');
 const suffix=projectStructuredReasoning&&route.selectedIds.includes('response-reasoning')?
  fullSuffix.replace(library['response-reasoning'].excerpt,structuredReasoningProjection):fullSuffix;
 let low=minimumCompletionTokens,high=request.maxTokens,best=null;
 while(low<=high){
  check(!signal?.aborted,'canceled');
  const cap=Math.floor((low+high)/2),trial=candidate(request,cap,suffix);
  const payloads=buildStructuredTaskPayloads(trial.request,trial.payloads);
  const estimates={
   cloudflare:reserveEstimateForPayload('cloudflare',payloads.cloudflare,cap),
   groq:reserveEstimateForPayload('groq',payloads.groq,cap)
  };
  if(fits(s,'groq',estimates.groq,true)){best={request:trial.request,basePayloads:trial.payloads,payloads,estimates};low=cap+1;}
  else high=cap-1;
 }
 check(best,'budget_insufficient');check(!signal?.aborted,'canceled');
 return sealStructuredTaskPlan({request:best.request,basePayloads:best.basePayloads,payloads:best.payloads,
  meta:Object.freeze({policy:'structured-task-envelope-v1',preferredProvider:'groq',eligibleProviders:Object.freeze(['groq']),
   providerOrder:Object.freeze(['groq']),requestedProviderPreference:'groq',requestedCeiling:request.maxTokens,
   grantedCeiling:best.request.maxTokens,minimumCompletionTokens,ceilingReduced:best.request.maxTokens<request.maxTokens,
   effort:request.effort,skillIds:Object.freeze([...route.selectedIds]),messageCount:request.messages.length,
   communicationRevision,projectStructuredReasoning,estimated:Object.freeze(best.estimates),actualUsage:null,advisory:true,allowAlternate:false})});
}
export async function prepareQualityEnvelope(request,context,policy){
 check(context&&context.gate&&typeof context.gate.admissionSnapshot==="function","state_unavailable");
 check(!context.signal?.aborted,"canceled");
 const snapshot=await context.gate.admissionSnapshot(context.deviceId,context.credential);
 check(!context.signal?.aborted,"canceled");
 return planQualityEnvelope(request,snapshot,{...policy,timing:context.timing,
  requestConsent:context.requestConsent,signal:context.signal});
}
