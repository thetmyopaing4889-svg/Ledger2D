// B1a: private state/authorization contract. No model invocation or public endpoint.
import {matchesAgent} from "./c1f/agent-payload.mjs";
import {buildPayload,validateRequest,ProtocolError,canFallback} from "./protocol.mjs";
import {buildStructuredTaskPayloads,isStructuredTaskPlan,structuredTaskFixture} from "./c1f/structured-task.mjs";
export const LEASE_MS=120000;
const DAY=86400000, MIN=60000, LEASE=LEASE_MS, ANALYTICS_LAG=300000;
export const FALLBACK_TEST_PROMPT="1250 + 3750 = ? Answer only the number.";
const utcDayStart=now=>Math.floor(now/DAY)*DAY;
const freshCf=(s,now)=>s.cfReadStatus?.status==="ok"&&Number.isSafeInteger(s.cfReadStatus.at)&&
  s.cfReadStatus.at>=utcDayStart(now)&&s.cfReadStatus.at<=now&&now-s.cfReadStatus.at<=MIN&&
  s.cfUsage?.day===utcDayStart(now)&&Number.isFinite(s.cfUsage.neurons)&&s.cfUsage.neurons>=0;
const hex64=/^[0-9a-f]{64}$/;
const idPattern=/^[A-Za-z0-9_-]{16,80}$/;
const check=(ok,code)=>{if(!ok)throw new ProtocolError(code);};
// Conservative local ceilings, not a substitute for the provider's live org limits.
// Keep RPM and total attempts below plausible Free-tier changes; provider headers still win.
export const LIMITS=Object.freeze({cloudflareDay:8000,groqDay:150000,groqMinute:6000,
  groqRpm:8,attemptsDay:80,deviceDay:60,maxDevices:5,pairingMs:300000});
export function randomSecret(){
  return Array.from(crypto.getRandomValues(new Uint8Array(32)),v=>v.toString(16).padStart(2,"0")).join("");
}
export async function digestSecret(value){
  check(typeof value==="string"&&hex64.test(value),"unauthorized");
  return Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(value))),
    v=>v.toString(16).padStart(2,"0")).join("");
}
const equalHash=(a,b)=>{
  if(typeof a!=="string"||typeof b!=="string"||!hex64.test(a)||!hex64.test(b))return false;
  let v=0;for(let i=0;i<64;i++)v|=a.charCodeAt(i)^b.charCodeAt(i);return v===0;
};
// Conservative development estimate, not an authoritative tokenizer or billing usage.
// Reserve against the exact final provider payload, including injected skill/context text.
export function reserveEstimateForPayload(provider,payload,outputCap){
  check(provider==="cloudflare"||provider==="groq","invalid_request");
  check(payload!==null&&typeof payload==="object"&&!Array.isArray(payload),"invalid_request");
  check(Number.isInteger(outputCap)&&outputCap>=64&&outputCap<=8192&&payload.max_completion_tokens===outputCap,"invalid_request");
  let serialized;
  try{serialized=JSON.stringify(payload);}catch{throw new ProtocolError("invalid_request");}
  check(typeof serialized==="string","invalid_request");
  const input=new TextEncoder().encode(serialized).length+512;
  const units=provider==="cloudflare"?Math.ceil((input*9091+outputCap*27273)/1000000):input+outputCap;
  return {units,inputEstimate:input,outputCap};
}
function preparedStructuredEstimates(request,plan){
  check(isStructuredTaskPlan(plan)&&JSON.stringify(plan.request)===JSON.stringify(request),"invalid_request");
  const expected=buildStructuredTaskPayloads(request,plan.basePayloads);
  check(JSON.stringify(plan.payloads)===JSON.stringify(expected),"invalid_request");
  return {
    cloudflare:reserveEstimateForPayload("cloudflare",expected.cloudflare,request.maxTokens),
    groq:reserveEstimateForPayload("groq",expected.groq,request.maxTokens)
  };
}
function preparedEstimates(request,payloads){
  // The sealed pair is built only by the opt-in experiment. Raw client objects
  // cannot opt into this contract. Reserve every byte including tool schemas.
  if(matchesAgent(request,payloads))return Object.fromEntries(["cloudflare","groq"].map(provider=>
    [provider,reserveEstimateForPayload(provider,payloads[provider],request.maxTokens)]));
  check(payloads!==null&&typeof payloads==="object"&&!Array.isArray(payloads)&&
    Object.keys(payloads).length===2&&Object.hasOwn(payloads,"cloudflare")&&Object.hasOwn(payloads,"groq"),"invalid_request");
  const result={};
  for(const provider of ["cloudflare","groq"]){
    const base=buildPayload(provider,request),payload=payloads[provider];
    check(payload!==null&&typeof payload==="object"&&!Array.isArray(payload)&&
      Object.keys(payload).length===Object.keys(base).length&&Object.keys(payload).every(k=>Object.hasOwn(base,k)),"invalid_request");
    check(Array.isArray(payload.messages)&&payload.messages.length===base.messages.length&&
      payload.messages[0]?.role==="system"&&typeof payload.messages[0].content==="string"&&
      payload.messages[0].content.startsWith(base.messages[0].content)&&
      Object.keys(payload.messages[0]).length===2&&
      new TextEncoder().encode(payload.messages[0].content.slice(base.messages[0].content.length)).length<=5000,"invalid_request");
    check(JSON.stringify(payload.messages.slice(1))===JSON.stringify(base.messages.slice(1)),"invalid_request");
    for(const key of Object.keys(base)){
      if(key==="messages")continue;
      check(JSON.stringify(payload[key])===JSON.stringify(base[key]),"invalid_request");
    }
    result[provider]=reserveEstimateForPayload(provider,payload,request.maxTokens);
  }
  return result;
}
export function reserveEstimate(provider,request){
  const r=validateRequest(request);
  return reserveEstimateForPayload(provider,buildPayload(provider,r),r.maxTokens);
}
function initial(){return {version:1,devices:[],pairing:null,attempts:[],seen:[],lease:null,lastNow:0};}
// All mutation callbacks are synchronous and atomic, state excludes prompts/results/keys.
// Adapter must commit only successful callbacks. No in-memory production fallback.
export class SecurityGate{
  constructor(atomic,clock=()=>Date.now()){this.atomic=atomic;this.clock=clock;}
  change(fn){
    return this.atomic(s=>{
      const state=s??initial(),now=this.clock();
      check(state.version===1 && Number.isSafeInteger(now) && now>=state.lastNow,"state_unavailable");
      state.lastNow=now;
      // Retain cross-midnight reservations for the current billing day even
      // if they age out of the independent rolling security window.
      const dayStart=utcDayStart(now);
      state.attempts=state.attempts.filter(x=>x.at>now-DAY||
        (x.provider==="cloudflare"&&(x.finishedAt??x.at+LEASE)>=dayStart));
      if(state.cloudflareBlockedUntil!=null){
        check(Number.isSafeInteger(state.cloudflareBlockedUntil)&&state.cloudflareBlockedUntil%DAY===0,"state_unavailable");
        if(state.cloudflareBlockedUntil<=now)delete state.cloudflareBlockedUntil;
      }
      if(state.cfUsage&&state.cfUsage.day!==dayStart)delete state.cfUsage;
      if(state.cfRefreshAt!=null&&utcDayStart(state.cfRefreshAt)!==dayStart)delete state.cfRefreshAt;
      if(state.groqRate){
        // Preserve the last observed snapshot after reset for owner diagnostics.
        // Admission and reservation still check resetAt > now; expired values
        // never block requests or represent current provider allowance.
        if(state.groqRate.retryAt<=now)delete state.groqRate.retryAt;
      }
      if(state.fallbackTest?.state==="armed"&&state.fallbackTest.expires<=now)state.fallbackTest.state="expired";
      state.seen=state.seen.filter(x=>x.at>now-DAY);
      if(state.pairing && state.pairing.expires<=now)state.pairing=null;
      if(state.lease && state.lease.expires<=now)state.lease=null;
      return {state,value:fn(state,now)};
    });
  }
  // Called only by a future separately authenticated owner control plane.
  async issuePairing(secondaryAllowed=false,diagnosticProvider="auto"){
    check(typeof secondaryAllowed==="boolean" && ["auto","cloudflare","groq"].includes(diagnosticProvider),"invalid_request");
    check(diagnosticProvider!=="groq" || secondaryAllowed,"consent_required");
    const secret=randomSecret(),hash=await digestSecret(secret);
    await this.change((s,now)=>{
      check(s.devices.length<LIMITS.maxDevices,"device_limit");
      s.pairing={hash,expires:now+LIMITS.pairingMs,secondaryAllowed,diagnosticProvider};
    });
    return secret;
  }
  async enroll(pairing){
    const hash=await digestSecret(pairing),credential=randomSecret(),
      credentialHash=await digestSecret(credential),deviceId=randomSecret();
    await this.change((s,now)=>{
      check(s.pairing&&equalHash(hash,s.pairing.hash),"unauthorized");
      check(s.devices.length<LIMITS.maxDevices,"device_limit");
      s.devices.push({id:deviceId,hash:credentialHash,secondaryAllowed:s.pairing.secondaryAllowed,
        diagnosticProvider:s.pairing.diagnosticProvider??"auto"});
      s.pairing=null;
    });
    return {deviceId,credential};
  }
  listDevices(){
    return this.change(s=>s.devices.map(d=>({deviceId:d.id,secondaryAllowed:d.secondaryAllowed,diagnosticProvider:d.diagnosticProvider??"auto"})));
  }
  // Authenticated, prompt-free capacity snapshot for an offline/pre-dispatch planner.
  // The later begin() transaction rechecks every limit atomically; this snapshot is advisory only.
  async admissionSnapshot(deviceId,credential){
    const hash=await digestSecret(credential);
    return this.change((s,now)=>{
      const device=s.devices.find(d=>d.id===deviceId&&equalHash(d.hash,hash));
      check(device,"unauthorized");
      const attempts=s.attempts.filter(x=>x.at>now-DAY);
      const sum=rows=>rows.reduce((n,x)=>n+x.units,0);
      const dayStart=utcDayStart(now);
      const cfToday=s.attempts.filter(x=>x.provider==="cloudflare"&&(x.at>=dayStart||(x.finishedAt??x.at+LEASE)>=dayStart));
      const cfLocal=sum(cfToday),snapshot=s.cfUsage;
      const cfRecent=snapshot?sum(cfToday.filter(x=>(x.finishedAt??x.at+LEASE)>=snapshot.at-ANALYTICS_LAG)):0;
      const cfReserved=Math.max(cfLocal,snapshot?Math.ceil(snapshot.neurons)+cfRecent:0);
      const groq=attempts.filter(x=>x.provider==="groq"),groqRecent=groq.filter(x=>x.at>now-MIN);
      return {
        now,accountAttempts:attempts.length,
        deviceAttempts:attempts.filter(x=>x.device===deviceId).length,
        leaseActive:!!s.lease,
        secondaryAllowed:device.secondaryAllowed===true,
        diagnosticProvider:device.diagnosticProvider??"auto",
        cloudflare:{
          reservedUnits:cfReserved,
          blockedUntil:s.cloudflareBlockedUntil??0,
          analyticsReadStatus:s.cfReadStatus?.status??"not_attempted",
          analyticsReadAt:s.cfReadStatus?.at??null,
          observedDay:snapshot?.day??null,
          observedNeurons:snapshot?.neurons??null
        },
        groq:{
          dayReservedTokens:sum(groq),minuteReservedTokens:sum(groqRecent),minuteRequests:groqRecent.length,
          retryAt:s.groqRate?.retryAt??0,
          minuteTokens:s.groqRate?.minuteTokens?{...s.groqRate.minuteTokens}:null,
          dayRequests:s.groqRate?.dayRequests?{...s.groqRate.dayRequests}:null
        }
      };
    });
  }
  // Revocation is an owner-only internal method, not callable by a model or client.
  revoke(deviceId){
    return this.change(s=>{
      s.devices=s.devices.filter(d=>d.id!==deviceId);
      if(s.fallbackTest?.deviceId===deviceId&&s.fallbackTest.state==="armed")s.fallbackTest.state="revoked";
      // Keep any active lease until release/expiry; no second inference overlap.
      return {revoked:true};
    });
  }
  // Authenticated, on-demand refresh only, one shared attempt per minute.
  // No external I/O in the atomic transaction, no prompt or credential passed to the reader.
  async refreshCloudflareUsage(deviceId,credential,request,readUsage){
    const hash=await digestSecret(credential);
    const claim=this.change((s,now)=>{
      const device=s.devices.find(d=>d.id===deviceId&&equalHash(d.hash,hash));
      check(device,"unauthorized");
      check(!s.seen.some(x=>x.device===deviceId&&x.id===request.requestId),"duplicate_request");
      check(!s.lease,"busy");
      if((device.diagnosticProvider??"auto")==="groq"||(s.cloudflareBlockedUntil??0)>now)return null;
      if(s.cfRefreshAt!=null&&now-s.cfRefreshAt<MIN)return null;
      s.cfRefreshAt=now;return {at:now,day:utcDayStart(now)};
    });
    if(!claim)return;
    let value;
    try{value=await readUsage(claim.day);}
    catch(e){value={status:e instanceof ProtocolError&&e.code==="analytics_timeout"?"analytics_timeout":"analytics_transport_error"};}
    const valid=value&&Number.isFinite(value.neurons)&&value.neurons>=0&&value.neurons<=1e12;
    const allowed=new Set(["http_401","http_403","http_429","http_5xx","http_error","redirect_blocked",
      "missing_body","response_too_large","invalid_json","invalid_graphql_response","graphql_forbidden",
      "graphql_rate_limited","graphql_query_error","graphql_temporary_error","graphql_error",
      "invalid_account_shape","invalid_rows","invalid_neuron_value","analytics_timeout","analytics_transport_error"]);
    const readStatus=valid?"ok":allowed.has(value?.status)?value.status:"invalid_result";
    this.change((s,now)=>{
      if(utcDayStart(now)!==claim.day||s.cfRefreshAt!==claim.at)return;
      // Persist only a bounded diagnostic category, never provider error text or response bodies.
      s.cfReadStatus={status:readStatus,at:claim.at};
      if(!valid)return;
      // A delayed/lower/unchanged aggregate cannot erase a same-day high-water mark
      // or pretend older local reservations have appeared in analytics.
      if(!s.cfUsage||value.neurons>s.cfUsage.neurons){
        s.cfUsage={day:claim.day,at:claim.at,neurons:value.neurons};
      }
    });
  }
  cloudflareUsageStatus(){
    return this.change((s,now)=>{
      const day=utcDayStart(now),today=s.attempts.filter(x=>x.provider==="cloudflare"&&
        (x.at>=day||(x.finishedAt??x.at+LEASE)>=day));
      const local=today.reduce((n,x)=>n+x.units,0),snapshot=s.cfUsage;
      const recent=snapshot?today.filter(x=>(x.finishedAt??x.at+LEASE)>=snapshot.at-ANALYTICS_LAG).reduce((n,x)=>n+x.units,0):0;
      return {source:snapshot?"account_analytics_plus_reservations":"local_estimate",
        observedNeurons:snapshot?.neurons??null,observedAt:snapshot?.at??null,
        localReservedNeurons:local,routingEstimate:Math.max(local,snapshot?Math.ceil(snapshot.neurons)+recent:0),
        safetyLimit:LIMITS.cloudflareDay,freeLimit:10000,resetAt:day+DAY,blockedUntil:s.cloudflareBlockedUntil??null,
        analyticsReadStatus:s.cfReadStatus?.status??"not_attempted",analyticsReadAt:s.cfReadStatus?.at??null};
    });
  }
  // Owner-only, one-shot diagnostic for an enrolled automatic device. No
  // client-selected failure codes, no actual quota exhaustion, no prompt storage.
  armFallbackTest(deviceId){
    return this.change((s,now)=>{
      check(typeof deviceId==="string"&&hex64.test(deviceId),"invalid_request");
      check(s.devices.some(d=>d.id===deviceId&&d.secondaryAllowed&&(d.diagnosticProvider??"auto")==="auto"),"consent_required");
      check(!s.lease,"busy");
      check(s.fallbackTest?.state!=="armed","busy");
      s.fallbackTest={deviceId,state:"armed",at:now,expires:now+300000};
      return {state:"armed",expires:now+300000};
    });
  }
  fallbackTestStatus(){
    return this.change(s=>{
      const t=s.fallbackTest;
      return t?{state:t.state,at:t.at,expires:t.expires,devicePrefix:t.deviceId.slice(0,12)}:{state:"not_armed"};
    });
  }
  async begin(deviceId,credential,request,secondaryConsent=true,preparedPayloads=null,routePolicy=null,requireFreshCloudflare=false,payloadContract='standard',requiredProvider=null){
    check(typeof secondaryConsent==='boolean'&&typeof requireFreshCloudflare==='boolean'&&
      ['standard','groq-structured-task-v1'].includes(payloadContract)&&
      (requiredProvider===null||requiredProvider==='groq'),'invalid_request');
    check(payloadContract==='standard'?requiredProvider===null:
      (requiredProvider==='groq'&&routePolicy?.preferredProvider==='groq'&&routePolicy?.allowAlternate===false&&preparedPayloads!==null),'invalid_request');
    if(routePolicy!==null){
      check(routePolicy&&typeof routePolicy==="object"&&!Array.isArray(routePolicy)&&
        Object.keys(routePolicy).length===2&&Object.hasOwn(routePolicy,"preferredProvider")&&
        Object.hasOwn(routePolicy,"allowAlternate")&&
        ["cloudflare","groq"].includes(routePolicy.preferredProvider)&&
        typeof routePolicy.allowAlternate==="boolean","invalid_request");
    }
    const r=validateRequest(request),hash=await digestSecret(credential);
    check(typeof deviceId==="string"&&hex64.test(deviceId),"unauthorized");
    const estimates=preparedPayloads===null?{cloudflare:reserveEstimate("cloudflare",r),groq:reserveEstimate("groq",r)}:
      payloadContract==='groq-structured-task-v1'?preparedStructuredEstimates(r,preparedPayloads):preparedEstimates(r,preparedPayloads);
    const cf=estimates.cloudflare,g=estimates.groq;
    const leaseId=randomSecret();
    return this.change((s,now)=>{
      const device=s.devices.find(d=>d.id===deviceId&&equalHash(d.hash,hash));
      check(device,"unauthorized");
      check(!s.seen.some(x=>x.device===deviceId&&x.id===r.requestId),"duplicate_request");
      check(!s.lease,"busy");
      check(s.seen.length<200,"quota_exhausted");
      const mode=device.diagnosticProvider??"auto";
      const allowGroq=device.secondaryAllowed&&secondaryConsent&&mode!=="cloudflare";
      check(mode!=="groq"||allowGroq,"consent_required");
      // Owner diagnostic pins override role preference. In normal automatic mode,
      // the server-prepared role preference chooses the first provider to try.
      const preferred=mode==="groq"?"groq":mode==="cloudflare"?"cloudflare":
        routePolicy?.preferredProvider??"cloudflare";
      const allowAlternate=mode==="auto"&&(routePolicy?.allowAlternate??true);
      if(requireFreshCloudflare&&preferred==="cloudflare")check(freshCf(s,now),"analytics_unavailable");
      const cfAvailable=(!requireFreshCloudflare||freshCf(s,now))&&this.available(s,now,deviceId,"cloudflare",cf.units);
      const groqAvailable=allowGroq&&this.available(s,now,deviceId,"groq",g.units);
      let provider=null;
      if(mode==="cloudflare")provider=cfAvailable?"cloudflare":null;
      else if(mode==="groq")provider=groqAvailable?"groq":null;
      else if(preferred==="groq")provider=groqAvailable?"groq":allowAlternate&&cfAvailable?"cloudflare":null;
      else provider=cfAvailable?"cloudflare":allowAlternate&&groqAvailable?"groq":null;
      // A structured Groq task is Groq-only. Owner diagnostic pins are
      // checked inside this same transaction before any request/charge is recorded.
      if(requiredProvider==='groq'&&mode==='cloudflare')check(false,"provider_pinned");
      // Never silently reduce the requested quality to fit another provider.
      if(!provider){
        const groqRequired=(mode==="groq"||(mode==="auto"&&preferred==="groq"&&!allowAlternate));
        check(!(groqRequired&&!allowGroq),"consent_required");
        const groqOnlyOrNeeded=mode==="groq"||(mode==="auto"&&preferred==="groq")||
          (mode==="auto"&&preferred==="cloudflare"&&!cfAvailable);
        check(!(allowGroq&&groqOnlyOrNeeded&&g.units>LIMITS.groqMinute),"groq_budget_too_large");
        check(false,"quota_exhausted");
      }
      check(requiredProvider===null||provider===requiredProvider,"provider_mismatch");
      const fallbackProvider=allowAlternate?(provider==="cloudflare"?(allowGroq?"groq":null):"cloudflare"):null;
      const primaryAllowed=fallbackProvider==="cloudflare";
      s.seen.push({device:deviceId,id:r.requestId,at:now});
      s.lease={id:leaseId,device:deviceId,requestId:r.requestId,taskId:r.taskId,
        expires:now+LEASE,provider,secondaryAllowed:allowGroq,primaryAllowed,
        fallbackProvider,cloudflareUnits:cf.units,groqUnits:g.units};
      if(requireFreshCloudflare)s.lease.requireFreshCloudflare=true;
      this.charge(s,now,deviceId,provider,provider==="cloudflare"?cf.units:g.units,leaseId);
      const t=s.fallbackTest;
      const simulatePrimaryFailure=provider==="cloudflare"&&mode==="auto"&&allowGroq&&
        t?.state==="armed"&&t.deviceId===deviceId&&t.expires>now&&
        r.effort==="simple"&&r.maxTokens<=512&&r.messages.length===1&&r.messages[0].content===FALLBACK_TEST_PROMPT;
      if(simulatePrimaryFailure){t.state="injected";t.leaseId=leaseId;t.at=now;}
      return {leaseId,provider,secondaryAllowed:allowGroq,primaryAllowed,fallbackProvider,
        expires:s.lease.expires,estimatedUnits:provider==="cloudflare"?cf.units:g.units,simulatePrimaryFailure};
    });
  }
  // Server-only structured task admission. Client requests cannot choose this
  // contract; exact fixture payloads are rebuilt and checked before atomic charge.
  async beginStructuredTask(deviceId,credential,plan,secondaryConsent){
    check(isStructuredTaskPlan(plan)&&typeof secondaryConsent==='boolean','invalid_request');
    const r=validateRequest(plan.request);
    return this.begin(deviceId,credential,r,secondaryConsent,plan,
      {preferredProvider:'groq',allowAlternate:false},false,'groq-structured-task-v1','groq');
  }
  // Private Dev structured task journal. No prompt, credential or model prose
  // is persisted. The 24h replay boundary matches the existing request window.
  async claimStructuredTask(deviceId,credential,request,fixture,explanationRequestId){
    const r=validateRequest(request),hash=await digestSecret(credential);
    check(['arithmetic','pendingZero'].includes(fixture)&&structuredTaskFixture(r)===fixture&&typeof explanationRequestId==='string'&&idPattern.test(explanationRequestId)&&explanationRequestId!==r.requestId,"invalid_request");
    const claimId=randomSecret();
    return this.change((s,now)=>{
      const device=s.devices.find(d=>d.id===deviceId&&equalHash(d.hash,hash));
      check(device,"unauthorized");
      check(device.secondaryAllowed===true&&(device.diagnosticProvider??"auto")!=="cloudflare","consent_required");
      check(!s.lease,"busy");
      const tasks=(s.structuredTasks??[]).filter(t=>t.at>now-DAY);
      check(!tasks.some(t=>t.device===deviceId&&(t.taskId===r.taskId||[t.requestId,t.explanationRequestId].includes(r.requestId)||[t.requestId,t.explanationRequestId].includes(explanationRequestId))),"duplicate_request");
      check(tasks.length<200,"quota_exhausted");
      tasks.push({claimId,device:deviceId,taskId:r.taskId,requestId:r.requestId,explanationRequestId,fixture,at:now,stages:[],status:"claimed",facts:null});
      s.structuredTasks=tasks;
      return claimId;
    });
  }
  async markStructuredDispatch(deviceId,credential,claimId,leaseId,provider){
    const hash=await digestSecret(credential);
    return this.change((s,now)=>{
      const d=s.devices.find(x=>x.id===deviceId&&equalHash(x.hash,hash));
      check(d,"unauthorized");
      check(provider==="groq"||provider==="cloudflare","invalid_request");
      check(provider==="groq"?d.secondaryAllowed===true&&(d.diagnosticProvider??"auto")!=="cloudflare":(d.diagnosticProvider??"auto")!=="groq","consent_required");
      const t=s.structuredTasks?.find(x=>x.claimId===claimId&&x.device===deviceId),l=s.lease;
      check(t&&t.at>now-DAY&&l&&l.id===leaseId&&l.device===deviceId&&l.taskId===t.taskId&&l.provider===provider&&
        l.requestId===(provider==="groq"?t.requestId:t.explanationRequestId),"stale_lease");
      check(!t.stages.some(x=>x.provider===provider),"duplicate_request");
      check(provider==="groq"?t.status==="claimed":t.status==="verified"&&t.fixture==="pendingZero","invalid_request");
      t.stages.push({provider,requestId:l.requestId,status:"dispatch_intent"});
      return true;
    });
  }
  saveStructuredOutcome(deviceId,claimId,{status,facts=null,receipts=[]}){
    return this.change((s,now)=>{
      const t=s.structuredTasks?.find(x=>x.claimId===claimId&&x.device===deviceId);
      check(t&&t.at>now-DAY,"state_unavailable");
      check(["verified","direct_verified_result","task_unverified","verified_result_with_explanation"].includes(status),"invalid_request");
      check(Array.isArray(receipts)&&receipts.length<=2&&new Set(receipts.map(r=>r.provider)).size===receipts.length,"invalid_request");
      check(!["direct_verified_result","task_unverified","verified_result_with_explanation"].includes(t.status),"duplicate_request");
      if(facts!==null){
        const expected=t.fixture==="arithmetic"?{actualTotal:200,reportedTotal:210,difference:10}:{aStatus:"pending",bValue:0};
        check(t.stages.some(x=>x.provider==="groq")&&facts&&Object.keys(facts).length===Object.keys(expected).length&&Object.keys(expected).every(k=>Object.is(facts[k],expected[k])),"invalid_result");
        t.facts={...expected};
      }
      check(status==="task_unverified"?t.facts===null:t.facts!==null,"invalid_result");
      if(status==="verified_result_with_explanation")check(t.stages.some(x=>x.provider==="cloudflare"),"invalid_result");
      const unitsOk=v=>v===null||Number.isSafeInteger(v)&&v>=0&&v<=100000000;
      t.receipts=receipts.map(r=>{
        check(r.taskId===t.taskId&&["groq","cloudflare"].includes(r.provider)&&r.requestId===(r.provider==="groq"?t.requestId:t.explanationRequestId),"invalid_request");
        check(["complete","incomplete","unknown_terminal","not_opened"].includes(r.status),"invalid_request");
        const reserved=r.reservation?.units??null,reconciled=r.reconciledLocal?.units??null;
        const input=r.providerTokens?.inputTokens??null,output=r.providerTokens?.outputTokens??null;
        check([reserved,reconciled,input,output].every(unitsOk),"invalid_request");
        return {provider:r.provider,requestId:r.requestId,status:r.status,reserved,reconciled,input,output};
      });
      t.status=status;return true;
    });
  }
  available(s,now,device,provider,units){
    const a=s.attempts.filter(x=>x.at>now-DAY), matching=a.filter(x=>x.provider===provider);
    const sum=arr=>arr.reduce((n,x)=>n+x.units,0);
    if(a.length>=LIMITS.attemptsDay || a.filter(x=>x.device===device).length>=LIMITS.deviceDay)return false;
    if(provider==="cloudflare"){
      if((s.cloudflareBlockedUntil??0)>now)return false;
      const dayStart=utcDayStart(now);
      // Charge a reservation against both days when completion is uncertain
      // across midnight. Older state without finishedAt remains conservative.
      const today=s.attempts.filter(x=>x.provider==="cloudflare"&&
        (x.at>=dayStart||(x.finishedAt??x.at+LEASE)>=dayStart));
      const local=sum(today),snapshot=s.cfUsage;
      // Analytics may lag: add recent/after-observation reservations (possible
      // overlap is intentional), keep independent local cap and 2k headroom.
      const recent=snapshot?sum(today.filter(x=>(x.finishedAt??x.at+LEASE)>=snapshot.at-ANALYTICS_LAG)):0;
      const estimate=Math.max(local,snapshot?Math.ceil(snapshot.neurons)+recent:0);
      return estimate+units<=LIMITS.cloudflareDay;
    }
    const recent=matching.filter(x=>x.at>now-MIN),rate=s.groqRate;
    if((rate?.retryAt??0)>now)return false;
    if(rate?.minuteTokens?.resetAt>now&&rate.minuteTokens.remaining<units)return false;
    if(rate?.dayRequests?.resetAt>now&&rate.dayRequests.remaining<1)return false;
    return sum(matching)+units<=LIMITS.groqDay && sum(recent)+units<=LIMITS.groqMinute && recent.length<LIMITS.groqRpm;
  }
  charge(s,now,device,provider,units,leaseId){
    s.attempts.push({at:now,device,provider,units,leaseId});
    // Reserve from the last observation until a new trusted response arrives.
    if(provider==="groq"){
      const rate=s.groqRate;
      if(rate?.minuteTokens?.resetAt>now)rate.minuteTokens.remaining=Math.max(0,rate.minuteTokens.remaining-units);
      if(rate?.dayRequests?.resetAt>now)rate.dayRequests.remaining=Math.max(0,rate.dayRequests.remaining-1);
    }
  }
  // Only a real Groq response for the current lease may update these counters.
  // Header token allowance is TPM, never TPD; retain independent daily cap.
  noteGroqRate(leaseId,rate){
    return this.change((s,now)=>{
      const l=s.lease;check(l&&l.id===leaseId&&l.provider==="groq","stale_lease");
      const next=s.groqRate??{};
      for(const k of ["minuteTokens","dayRequests"]){
        const v=rate[k];
        if(v==null)continue;
        check(Number.isSafeInteger(v.limit)&&v.limit>0&&v.limit<=1e9&&
          Number.isSafeInteger(v.remaining)&&v.remaining>=0&&v.remaining<=v.limit&&
          Number.isSafeInteger(v.resetMs)&&v.resetMs>=0&&v.resetMs<=DAY,"invalid_usage");
        next[k]={limit:v.limit,remaining:v.remaining,resetAt:now+Math.max(1000,v.resetMs),observedAt:now};
      }
      if(rate.headerStatus!=null){
        const allowed=["valid","missing","invalid"];
        check(["minuteTokens","dayRequests"].every(k=>allowed.includes(rate.headerStatus[k])),"invalid_usage");
        next.headerStatus={minuteTokens:rate.headerStatus.minuteTokens,dayRequests:rate.headerStatus.dayRequests,observedAt:now};
      }
      if(rate.retryMs!=null){
        check(Number.isSafeInteger(rate.retryMs)&&rate.retryMs>=0&&rate.retryMs<=DAY,"invalid_usage");
        next.retryAt=Math.max(next.retryAt??0,now+Math.max(1000,rate.retryMs));
      }
      s.groqRate=next;
    });
  }
  groqUsageStatus(){
    return this.change((s,now)=>{
      const all=s.attempts.filter(x=>x.provider==="groq"&&x.at>now-DAY);
      const recent=all.filter(x=>x.at>now-MIN);
      const sum=a=>a.reduce((n,x)=>n+x.units,0);
      return {source:"local_rolling_reservations_and_provider_headers",
        dayReservedTokens:sum(all),daySafetyLimit:LIMITS.groqDay,
        minuteReservedTokens:sum(recent),minuteSafetyLimit:LIMITS.groqMinute,
        dayAttempts:all.length,minuteAttempts:recent.length,
        providerMinuteTokens:s.groqRate?.minuteTokens?{...s.groqRate.minuteTokens,expired:s.groqRate.minuteTokens.resetAt<=now}:null,
        providerDayRequests:s.groqRate?.dayRequests?{...s.groqRate.dayRequests,expired:s.groqRate.dayRequests.resetAt<=now}:null,
        headerStatus:s.groqRate?.headerStatus??null,
        retryAt:s.groqRate?.retryAt??null};
    });
  }
  // Confirmed provider 3036 only; called internally before any fallback.
  // Never persist a generic 429, temporary capacity failure or local estimate.
  noteCloudflareQuota(leaseId){
    return this.change((s,now)=>{
      const l=s.lease;
      check(l&&l.id===leaseId&&l.provider==="cloudflare","stale_lease");
      s.cloudflareBlockedUntil=utcDayStart(now)+DAY;
      return {blockedUntil:s.cloudflareBlockedUntil};
    });
  }
  // Called only by trusted gateway orchestration after stopping/closing prior attempt.
  // Never expose this method as a client endpoint; event state must come from server.
  fallback(leaseId,{code,visible,toolStarted,canceled,targetProvider=null}){
    return this.change((s,now)=>{
      const l=s.lease;
      check(l&&l.id===leaseId,"stale_lease");
      check(s.devices.some(d=>d.id===l.device&&d.secondaryAllowed),"unauthorized");
      check(typeof visible==="boolean"&&typeof toolStarted==="boolean"&&typeof canceled==="boolean","invalid_request");
      const target=targetProvider??(l.provider==="cloudflare"?"groq":null);
      check(target==="cloudflare"||target==="groq","fallback_denied");
      check(l.fallbackProvider===target,"fallback_denied");
      check(canFallback({provider:l.provider,targetProvider:target,code,visible,toolStarted,canceled,
        secondaryAllowed:l.secondaryAllowed,primaryAllowed:l.primaryAllowed===true}),"fallback_denied");
      if(target==="cloudflare"&&l.requireFreshCloudflare===true)check(freshCf(s,now),"analytics_unavailable");
      const units=target==="groq"?l.groqUnits:l.cloudflareUnits;
      if(target==="groq")check(units<=LIMITS.groqMinute,"groq_budget_too_large");
      check(this.available(s,now,l.device,target,units),"quota_exhausted");
      this.charge(s,now,l.device,target,units,l.id);
      l.provider=target;l.fallbackProvider=null;l.fallbackUsed=true;
      if(target==="groq"&&s.fallbackTest?.leaseId===leaseId&&s.fallbackTest.state==="injected"){
        s.fallbackTest.state="groq_selected";s.fallbackTest.at=now;
      }
      return {provider:target,leaseId:l.id,estimatedUnits:units,expires:l.expires};
    });
  }
  // Charge at least the estimate even on timeout/cancel/unknown usage. Never refund.
  // Reconcile only trusted provider usage; no values accepted from public clients.
  finish(leaseId,provider,usage,completion){
    return this.change((s,now)=>{
      const l=s.lease;
      check(l&&l.id===leaseId&&l.provider===provider,"stale_lease");
      const a=s.attempts.find(x=>x.leaseId===leaseId&&x.provider===provider);
      check(a,"state_unavailable");
      if(usage!=null){
        const {inputTokens,outputTokens}=usage;
        check([inputTokens,outputTokens].every(x=>Number.isSafeInteger(x)&&x>=0&&x<=10000000),"invalid_usage");
        const actual=provider==="cloudflare"?Math.ceil((inputTokens*9091+outputTokens*27273)/1000000):inputTokens+outputTokens;
        a.units=Math.max(a.units,actual);
      }
      a.finishedAt=now;
      if(provider==="groq"&&s.fallbackTest?.leaseId===leaseId&&s.fallbackTest.state==="groq_selected"){
        s.fallbackTest.state=completion==="complete"?"groq_complete":"groq_not_complete";
        s.fallbackTest.at=now;
      }
      s.lease=null;return {released:true,chargedUnits:a.units};
    });
  }
}
// Cloudflare SQLite Durable Object storage adapter. Only synchronous transaction,
// no external I/O or model call in the transaction. Private binding only later.
export function durableAtomic(storage){
  return callback=>storage.transactionSync(()=>{
    const result=callback(storage.kv.get("security-v1"));
    storage.kv.put("security-v1",result.state);
    return result.value;
  });
}
