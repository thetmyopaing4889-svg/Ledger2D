// C1c2 optional conversation-aware payload preparation. Not imported by the default Worker.
import {buildPayload,validateRequest,ProtocolError,EFFORT_ORDER} from "../protocol.mjs";
import {LIMITS,reserveEstimateForPayload} from "../security.mjs";
import {compileSkillLibrary,routeSkills,prepareConversationContext,assembleSkillText,SKILL_LIMITS} from "./skill-router.mjs";
import {catalog,files} from "./skill-library.mjs";

const library=compileSkillLibrary(catalog,files);
const CAP_LADDERS=Object.freeze({
  simple:Object.freeze([512]),
  standard:Object.freeze([2048,1536,1024]),
  complex:Object.freeze([4096,3072,2048]),
  deep:Object.freeze([8192,7168,6144,5120,4096])
});
const encoder=new TextEncoder();
const fail=code=>{throw new ProtocolError(code);};
const check=(ok,code="invalid_request")=>{if(!ok)fail(code);};
const utf8=value=>encoder.encode(value).length;
const normalize=value=>value.normalize("NFC").toLowerCase().replace(/\\s+/gu," ").trim();

export function selectResponseDepth(query,selectedIds){
  check(typeof query==="string"&&Array.isArray(selectedIds),"invalid_request");
  const q=normalize(query);
  const deep=/(အပြည့်အစုံ|အကုန်လုံး|အလွန်အသေးစိတ်|အသေးစိတ်အပြည့်|အသေးစိတ်ရှင်းပြ|deep dive|comprehensive|in depth|full detail)/u.test(q);
  const multi=/(ပြီးတော့|နောက်တစ်ချက်|ထပ်ပြီး|အဆင့်လိုက်|အဆင့်လိုက်|step by step|trade.off|အားသာချက်|အားနည်းချက်|နှိုင်းယှဉ်|ကွာခြားချက်|compare|versus)/u.test(q)||
    (q.match(/[?？]/gu)||[]).length>=2||selectedIds.length>=2;
  const concise=/(အတိုချုံး|တိုတို|brief|short answer|one sentence|one line|just the number|only the number)/u.test(q);
  if(deep)return "deep";
  if(multi)return "complex";
  if(concise)return "simple";
  return selectedIds.length>0?"standard":"simple";
}

// Request messages are already validated user/assistant alternation. Keep only
// the newest contiguous complete pairs; never truncate an individual message.
export function selectRecentHistory(messages){
  check(Array.isArray(messages)&&messages.length>=1,"invalid_request");
  const prior=messages.slice(0,-1);
  const count=Math.min(prior.length,SKILL_LIMITS.contextTurns);
  let candidate=prior.slice(-count);
  if(candidate.length%2!==0)candidate=candidate.slice(1);
  let start=candidate.length,total=0;
  while(start>=2){
    const pair=candidate.slice(start-2,start);
    const sizes=pair.map(x=>utf8(x.content));
    const pairBytes=sizes.reduce((n,x)=>n+x,0);
    if(sizes.some(x=>x>SKILL_LIMITS.contextTurnBytes)||total+pairBytes>SKILL_LIMITS.contextBytes)break;
    total+=pairBytes;
    start-=2;
  }
  return candidate.slice(start).map(x=>({role:x.role,content:x.content}));
}

function validateSnapshot(s){
  check(s&&typeof s==="object"&&!Array.isArray(s),"state_unavailable");
  check(Number.isSafeInteger(s.now)&&Number.isSafeInteger(s.accountAttempts)&&Number.isSafeInteger(s.deviceAttempts)&&
    typeof s.leaseActive==="boolean"&&typeof s.secondaryAllowed==="boolean"&&
    ["auto","cloudflare","groq"].includes(s.diagnosticProvider),"state_unavailable");
  check(s.cloudflare&&Number.isSafeInteger(s.cloudflare.reservedUnits)&&s.cloudflare.reservedUnits>=0&&
    Number.isSafeInteger(s.cloudflare.blockedUntil)&&s.groq&&
    Number.isSafeInteger(s.groq.dayReservedTokens)&&Number.isSafeInteger(s.groq.minuteReservedTokens)&&
    Number.isSafeInteger(s.groq.minuteRequests)&&Number.isSafeInteger(s.groq.retryAt),"state_unavailable");
  for(const k of ["minuteTokens","dayRequests"]){
    const v=s.groq[k];
    if(v!==null&&v!==undefined)check(Number.isSafeInteger(v.remaining)&&v.remaining>=0&&Number.isSafeInteger(v.resetAt),"state_unavailable");
  }
  return s;
}

function commonCapacity(s){
  return !s.leaseActive&&s.accountAttempts<LIMITS.attemptsDay&&s.deviceAttempts<LIMITS.deviceDay;
}
function cloudflareFits(s,units){
  return s.diagnosticProvider!=="groq"&&s.cloudflare.blockedUntil<=s.now&&
    s.cloudflare.reservedUnits+units<=LIMITS.cloudflareDay;
}
function groqFits(s,units,consent){
  if(s.diagnosticProvider==="cloudflare"||!s.secondaryAllowed||consent!==true)return false;
  if(s.groq.retryAt>s.now||s.groq.dayReservedTokens+units>LIMITS.groqDay||
      s.groq.minuteReservedTokens+units>LIMITS.groqMinute||s.groq.minuteRequests>=LIMITS.groqRpm)return false;
  if(s.groq.minuteTokens&&s.groq.minuteTokens.resetAt>s.now&&s.groq.minuteTokens.remaining<units)return false;
  if(s.groq.dayRequests&&s.groq.dayRequests.resetAt>s.now&&s.groq.dayRequests.remaining<1)return false;
  return true;
}
function anyProviderFits(snapshot,estimates,consent){
  if(!commonCapacity(snapshot))return false;
  return cloudflareFits(snapshot,estimates.cloudflare.units)||groqFits(snapshot,estimates.groq.units,consent);
}
function makePayload(provider,request,skillSuffix){
  const payload=buildPayload(provider,request);
  if(skillSuffix)payload.messages=[{role:"system",content:payload.messages[0].content+skillSuffix},...payload.messages.slice(1)];
  return payload;
}
function makePayloads(request,skillSuffix){
  return {
    cloudflare:makePayload("cloudflare",request,skillSuffix),
    groq:makePayload("groq",request,skillSuffix)
  };
}

export async function prepareC1cRequest(requestInput,context={},mode="fixed"){
  check(mode==="fixed"||mode==="adaptive","invalid_request");
  const request=validateRequest(requestInput);
  check(context&&typeof context==="object"&&!Array.isArray(context),"invalid_request");
  check(!context.signal?.aborted,"canceled");
  if(Number.isFinite(context.remainingMs))check(context.remainingMs>0,"deadline_too_short");

  const current=request.messages[request.messages.length-1];
  const history=selectRecentHistory(request.messages);
  const route=routeSkills(current.content,{recentTurns:history});
  const conversation=prepareConversationContext(current.content,{recentTurns:history});
  const effectiveMessages=conversation.included?[...conversation.messages,current]:[current];
  const selected=assembleSkillText(library,route.selectedIds);
  const skillSuffix=selected.text?"\\n\\n"+selected.text:"";
  check(utf8(skillSuffix)<=5000,"invalid_request");

  let effectiveRequest,payloads,depth=request.effort,cap=request.maxTokens;
  if(mode==="fixed"){
    effectiveRequest=validateRequest({...request,messages:effectiveMessages});
    payloads=makePayloads(effectiveRequest,skillSuffix);
  }else{
    check(context.gate&&typeof context.gate.admissionSnapshot==="function","state_unavailable");
    const snapshot=validateSnapshot(await context.gate.admissionSnapshot(context.deviceId,context.credential));
    check(!context.signal?.aborted,"canceled");
    if(Number.isFinite(context.remainingMs))check(context.remainingMs>0,"deadline_too_short");
    if(snapshot.diagnosticProvider==="groq"&&(!snapshot.secondaryAllowed||context.requestConsent!==true))fail("consent_required");
    if(snapshot.leaseActive)fail("busy");
    if(snapshot.accountAttempts>=LIMITS.attemptsDay||snapshot.deviceAttempts>=LIMITS.deviceDay)fail("quota_exhausted");

    depth=selectResponseDepth(current.content,route.selectedIds);
    const ceilingRank=EFFORT_ORDER.indexOf(request.effort),depthRank=EFFORT_ORDER.indexOf(depth);
    check(ceilingRank>=0&&depthRank>=0&&depthRank<=ceilingRank,"budget_insufficient");
    const candidates=CAP_LADDERS[depth].filter(x=>x<=request.maxTokens);
    check(candidates.length>0,"budget_insufficient");
    for(const candidate of candidates){
      const candidateRequest=validateRequest({...request,messages:effectiveMessages,effort:depth,maxTokens:candidate});
      const candidatePayloads=makePayloads(candidateRequest,skillSuffix);
      const estimates={
        cloudflare:reserveEstimateForPayload("cloudflare",candidatePayloads.cloudflare,candidate),
        groq:reserveEstimateForPayload("groq",candidatePayloads.groq,candidate)
      };
      if(anyProviderFits(snapshot,estimates,context.requestConsent)){
        effectiveRequest=candidateRequest;
        payloads=candidatePayloads;
        cap=candidate;
        break;
      }
    }
    check(effectiveRequest,"budget_insufficient");
  }
  check(!context.signal?.aborted,"canceled");
  return Object.freeze({
    mode,request:effectiveRequest,payloads,
    meta:Object.freeze({
      skillIds:route.selectedIds,contextState:conversation.state,
      contextMessageCount:conversation.messages.length,depth,cap
    })
  });
}

export function createC1cPreparer({mode="fixed"}={}){
  check(mode==="fixed"||mode==="adaptive","invalid_request");
  return async (request,context)=> {
    const result=await prepareC1cRequest(request,context,mode);
    return {mode:result.mode,request:result.request,payloads:result.payloads};
  };
}
