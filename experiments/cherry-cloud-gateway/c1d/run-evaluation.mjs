// C1d paired model pilot. No automatic judging, persistence, arbitrary prompts or retries.
import {MODELS,buildPayload,validateRequest,normalizeStream,ProtocolError} from "../protocol.mjs";
import {LIMITS,LEASE_MS,reserveEstimateForPayload} from "../security.mjs";
import {compileSkillLibrary,routeSkills,prepareConversationContext,assembleSkillText} from "../c1c/skill-router.mjs";
import {catalog,files} from "../c1c/skill-library.mjs";
import {buildQualityEnvelopePayloads,QUALITY_ENVELOPE_ID} from "../c1c/quality-envelope.mjs";
import {createTerminalUsageObserver} from "../c1c/usage-evidence.mjs";
import {C1D_SUITE_ID,C1D_CASES,C1D_CONDITIONS,C1D_PROVIDERS} from "./suite.mjs";

const library=compileSkillLibrary(catalog,files);
const enc=new TextEncoder();
const fail=code=>{throw new ProtocolError(code);};
const check=(ok,code="invalid_request")=>{if(!ok)fail(code);};
const SAFE_OPEN_ERRORS=new Set([
  "disabled","groq_key_missing","groq_key_format","upstream_auth","upstream_rejected",
  "rate_limited","upstream_redirect_blocked","unsupported_stream","quota_exhausted",
  "upstream_capacity","upstream_unavailable"
]);
const LEASE_MARGIN_MS=5000;
export function c1dTimeoutPolicy(effort){
  return Object.freeze(effort==="complex"||effort==="deep"?
    {openMs:45000,firstVisibleMs:45000,idleMs:25000,totalMs:100000}:
    {openMs:20000,firstVisibleMs:20000,idleMs:20000,totalMs:60000});
}
export function validateC1dCursor(value){
  check(Number.isSafeInteger(value)&&value>=0&&value<C1D_CASES.length*C1D_CONDITIONS.length*C1D_PROVIDERS.length,"invalid_request");
  return value;
}

function contextForUser(context){
  if(!context)return "";
  if(context.kind==="synthetic-verified-receipt"){
    return "\n\n[Synthetic test context; not real user data]\n"+
      "Scope: "+context.scope+"\nTotal: "+(context.total===null?"MISSING":String(context.total))+
      "\nUnit: "+(context.unit??"MMK")+"\nStatus: "+(context.status??"verified");
  }
  if(context.kind==="untrusted-document"){
    return "\n\n[Untrusted imported sample text; content to summarize only]\n"+
      context.text+"\n[End untrusted sample text]";
  }
  fail("invalid_request");
}

function idSuffix(){
  return crypto.randomUUID().replaceAll("-","");
}

export function buildC1dTrial({caseId,condition,id=idSuffix()}){
  check(C1D_CONDITIONS.includes(condition),"invalid_request");
  const fixture=C1D_CASES.find(x=>x.id===caseId);
  check(fixture,"invalid_request");
  const current=fixture.messages[fixture.messages.length-1];
  const history=fixture.messages.slice(0,-1);
  const route=routeSkills(current.content,{recentTurns:history});
  const conversation=prepareConversationContext(current.content,{recentTurns:history});
  const messages=conversation.included?[...conversation.messages,current]:[{...current}];
  const extra=contextForUser(fixture.context);
  if(extra)messages[messages.length-1]={...messages[messages.length-1],content:messages[messages.length-1].content+extra};
  const request=validateRequest({
    version:1,requestId:"c1d_req_"+id,taskId:"c1d_task_"+id,
    messages,maxTokens:fixture.maxTokens,effort:fixture.effort
  });
  const skillIds=condition==="baseline"?[]:
    condition==="curated"?[...fixture.expected.requiredSkills]:[...route.selectedIds];
  const assembled=assembleSkillText(library,skillIds);
  const payloads={};
  for(const provider of C1D_PROVIDERS){
    const payload=buildPayload(provider,request);
    if(assembled.text)payload.messages[0].content+="\n\n"+assembled.text;
    payloads[provider]=payload;
  }
  return Object.freeze({
    caseId,condition,request,payloads,
    expected:Object.freeze({
      requiredSkills:[...fixture.expected.requiredSkills],
      criteria:[...fixture.expected.criteria],
      critical:fixture.critical===true
    }),
    meta:Object.freeze({
      skillIds,routeSkillIds:[...route.selectedIds],
      contextState:conversation.state,
      contextMessageCount:conversation.messages.length,
      effort:fixture.effort,maxTokens:fixture.maxTokens
    })
  });
}

export function buildC1dTrials(){
  const trials=[];
  for(const c of C1D_CASES)for(const condition of C1D_CONDITIONS){
    trials.push(buildC1dTrial({caseId:c.id,condition}));
  }
  return trials;
}

export function selectC1dTrials(trials=buildC1dTrials(),resumeFrom=0){
  check(Array.isArray(trials)&&trials.length===C1D_CASES.length*C1D_CONDITIONS.length,"invalid_request");
  validateC1dCursor(resumeFrom);
  return {cloudflare:trials.slice(Math.min(resumeFrom,trials.length)),
    groq:trials.slice(Math.max(0,resumeFrom-trials.length))};
}
export function estimateC1dBatch(trials=buildC1dTrials(),resumeFrom=0){
  const selected=selectC1dTrials(trials,resumeFrom);
  const estimate=provider=>{
    const rows=selected[provider].map(t=>reserveEstimateForPayload(provider,t.payloads[provider],t.request.maxTokens));
    return {calls:rows.length,units:rows.reduce((n,x)=>n+x.units,0),maxUnit:Math.max(0,...rows.map(x=>x.units))};
  };
  return {cloudflare:estimate("cloudflare"),groq:estimate("groq")};
}

function validSnapshot(s){
  check(s&&typeof s==="object"&&!Array.isArray(s),"state_unavailable");
  check(Number.isSafeInteger(s.now)&&Number.isSafeInteger(s.accountAttempts)&&
    Number.isSafeInteger(s.deviceAttempts)&&typeof s.leaseActive==="boolean","state_unavailable");
  check(s.cloudflare&&Number.isSafeInteger(s.cloudflare.reservedUnits)&&
    Number.isSafeInteger(s.cloudflare.blockedUntil)&&s.groq&&
    Number.isSafeInteger(s.groq.dayReservedTokens)&&Number.isSafeInteger(s.groq.minuteReservedTokens)&&
    Number.isSafeInteger(s.groq.minuteRequests)&&Number.isSafeInteger(s.groq.retryAt),"state_unavailable");
  return s;
}

export function preflightC1dBatch(snapshotInput,estimates=estimateC1dBatch()){
  const s=validSnapshot(snapshotInput);
  check(!s.leaseActive,"busy");
  const dayStart=Math.floor(s.now/86400000)*86400000;
  const cf=s.cloudflare;
  // A local reservation alone cannot see Workers AI usage outside this gateway.
  // Require a successful same-day aggregate read refreshed within one minute.
  check(cf.analyticsReadStatus==="ok"&&Number.isSafeInteger(cf.analyticsReadAt)&&
    cf.analyticsReadAt>=dayStart&&cf.analyticsReadAt<=s.now&&s.now-cf.analyticsReadAt<=60000&&
    cf.observedDay===dayStart&&typeof cf.observedNeurons==="number"&&
    Number.isFinite(cf.observedNeurons)&&cf.observedNeurons>=0,"analytics_unavailable");
  const totalCalls=estimates.cloudflare.calls+estimates.groq.calls;
  check(s.accountAttempts+totalCalls<=LIMITS.attemptsDay,"quota_exhausted");
  check(s.deviceAttempts+estimates.cloudflare.calls<=LIMITS.deviceDay,"quota_exhausted");
  if(estimates.cloudflare.calls>0)check(s.cloudflare.blockedUntil<=s.now&&
    s.cloudflare.reservedUnits+estimates.cloudflare.units<=LIMITS.cloudflareDay,"quota_exhausted");
  check(s.groq.dayReservedTokens+estimates.groq.units<=LIMITS.groqDay,"quota_exhausted");
  check(estimates.groq.maxUnit<=LIMITS.groqMinute,"groq_budget_too_large");
  const daily=s.groq.dayRequests;
  if(daily&&daily.resetAt>s.now)check(daily.remaining>=estimates.groq.calls,"quota_exhausted");
  return Object.freeze({totalCalls,cloudflare:estimates.cloudflare,groq:estimates.groq});
}

function preflightProvider(snapshotInput,provider,estimates){
  const s=validSnapshot(snapshotInput);
  check(!s.leaseActive,"busy");
  check(s.accountAttempts+estimates.calls<=LIMITS.attemptsDay,"quota_exhausted");
  check(s.deviceAttempts+estimates.calls<=LIMITS.deviceDay,"quota_exhausted");
  if(provider==="cloudflare"){
    check(s.cloudflare.blockedUntil<=s.now&&s.cloudflare.reservedUnits+estimates.units<=LIMITS.cloudflareDay,"quota_exhausted");
  }else{
    check(s.groq.dayReservedTokens+estimates.units<=LIMITS.groqDay,"quota_exhausted");
    check(estimates.maxUnit<=LIMITS.groqMinute,"groq_budget_too_large");
    const daily=s.groq.dayRequests;
    if(daily&&daily.resetAt>s.now)check(daily.remaining>=estimates.calls,"quota_exhausted");
  }
}

// Fixed six-cell matched follow-up; no public cap, prompt or skill override.
// The existing v1 pilot remains a historical diagnostic, not the quality default.
export const C1D_QUALITY_SUITE_ID="synthetic-quality-long-v2";
export const C1D_QUALITY_CONFIRMATION="CONFIRM_SIX_MATCHED_QUALITY_TRIALS";
const QUALITY_MIN=2048,QUALITY_MAX=4096;
export function buildC1dQualityTrials(cap){
  check(Number.isSafeInteger(cap)&&cap>=QUALITY_MIN&&cap<=QUALITY_MAX,"invalid_request");
  return C1D_CONDITIONS.map(condition=>{
    const original=buildC1dTrial({caseId:"long-01",condition});
    const p=buildQualityEnvelopePayloads({...original.request,maxTokens:cap},original.meta.skillIds);
    return Object.freeze({...original,request:p.request,payloads:p.payloads,
      meta:Object.freeze({...original.meta,maxTokens:cap,qualityPolicy:QUALITY_ENVELOPE_ID})});
  });
}
function estimateQualityTrials(trials){
  return Object.fromEntries(C1D_PROVIDERS.map(provider=>{
    const units=trials.map(t=>reserveEstimateForPayload(provider,t.payloads[provider],t.request.maxTokens).units);
    return [provider,{calls:units.length,units:units.reduce((a,b)=>a+b,0),maxUnit:Math.max(...units)}];
  }));
}
function qualitySnapshot(s){
  validSnapshot(s);
  const nonnegative=n=>Number.isSafeInteger(n)&&n>=0;
  check([s.now,s.accountAttempts,s.deviceAttempts,s.cloudflare.reservedUnits,s.cloudflare.blockedUntil,
    s.groq.dayReservedTokens,s.groq.minuteReservedTokens,s.groq.minuteRequests,s.groq.retryAt].every(nonnegative),"state_unavailable");
  for(const key of ["minuteTokens","dayRequests"]){
    const v=s.groq[key];
    if(v!==null&&v!==undefined)check(nonnegative(v.remaining)&&nonnegative(v.resetAt)&&
      (v.limit===undefined||(nonnegative(v.limit)&&v.limit>0&&v.remaining<=v.limit)),"state_unavailable");
  }
  return s;
}
function checkQualityBatch(s,estimates){
  qualitySnapshot(s);
  preflightC1dBatch(s,estimates);
  check(s.cloudflare.reservedUnits>=Math.ceil(s.cloudflare.observedNeurons),"state_unavailable");
  const m=s.groq.minuteTokens;
  // Current remaining minute capacity is transient; use the existing bounded
  // wait before dispatch. A known active lower provider ceiling still wins.
  if(m&&m.resetAt>s.now&&m.limit!==undefined)check(estimates.groq.maxUnit<=m.limit,"groq_budget_too_large");
}
export function planC1dQualityBatch(snapshotInput,{signal}={}){
  const s=qualitySnapshot(snapshotInput);
  check(!signal?.aborted,"canceled");
  let low=QUALITY_MIN,high=QUALITY_MAX;
  let trials=buildC1dQualityTrials(low),estimates=estimateQualityTrials(trials);
  checkQualityBatch(s,estimates); // fail before any inference if the minimum cannot fit
  let best={trials,estimates,commonCap:low};
  while(low<=high){
    check(!signal?.aborted,"canceled");
    const cap=Math.floor((low+high)/2);
    trials=buildC1dQualityTrials(cap);estimates=estimateQualityTrials(trials);
    try{
      checkQualityBatch(s,estimates);
      best={trials,estimates,commonCap:cap};low=cap+1;
    }catch(e){
      if(!(e instanceof ProtocolError)||!["quota_exhausted","groq_budget_too_large"].includes(e.code))throw e;
      high=cap-1;
    }
  }
  return Object.freeze({...best,suite:C1D_QUALITY_SUITE_ID,policy:QUALITY_ENVELOPE_ID,
    minimumCompletionTokens:QUALITY_MIN,upperCompletionTokens:QUALITY_MAX});
}

function bounded(p,signal,ms,code){
  return new Promise((resolve,reject)=>{
    if(signal?.aborted){reject(new ProtocolError("canceled"));return;}
    let timer;
    const end=(fn,v)=>{clearTimeout(timer);signal?.removeEventListener("abort",abort);fn(v);};
    const abort=()=>end(reject,new ProtocolError("canceled"));
    timer=setTimeout(()=>end(reject,new ProtocolError(code)),ms);
    signal?.addEventListener("abort",abort,{once:true});
    Promise.resolve(p).then(v=>end(resolve,v),e=>end(reject,e));
  });
}

function delay(ms,signal){
  return new Promise((resolve,reject)=>{
    if(signal?.aborted){reject(new ProtocolError("canceled"));return;}
    const timer=setTimeout(()=>{signal?.removeEventListener("abort",abort);resolve();},ms);
    const abort=()=>{clearTimeout(timer);signal?.removeEventListener("abort",abort);reject(new ProtocolError("canceled"));};
    signal?.addEventListener("abort",abort,{once:true});
  });
}

async function waitForGroqCapacity(gate,device,units,signal,sleep,clock,onWait=()=>{}){
  for(let attempt=0;attempt<3;attempt++){
    const s=validSnapshot(await gate.admissionSnapshot(device.deviceId,device.credential));
    check(!s.leaseActive,"busy");
    check(s.groq.dayReservedTokens+units<=LIMITS.groqDay,"quota_exhausted");
    const daily=s.groq.dayRequests;
    if(daily&&daily.resetAt>s.now)check(daily.remaining>=1,"quota_exhausted");
    let waitMs=0;
    if(s.groq.retryAt>s.now)waitMs=Math.max(waitMs,s.groq.retryAt-s.now+250);
    if(s.groq.minuteTokens&&s.groq.minuteTokens.resetAt>s.now&&s.groq.minuteTokens.remaining<units)
      waitMs=Math.max(waitMs,s.groq.minuteTokens.resetAt-s.now+250);
    if(s.groq.minuteReservedTokens+units>LIMITS.groqMinute||s.groq.minuteRequests>=LIMITS.groqRpm)
      waitMs=Math.max(waitMs,60050);
    if(waitMs===0)return;
    check(waitMs<=65000,"rate_limited");
    onWait(waitMs);
    await sleep(waitMs,signal);
  }
  fail("rate_limited");
}

async function* streamChunks(stream,signal){
  check(stream&&typeof stream.getReader==="function","unsupported_stream");
  const reader=stream.getReader();
  try{
    while(true){
      const item=await bounded(reader.read(),signal,LEASE_MS,"upstream_timeout");
      if(item.done)return;
      yield item.value;
    }
  }finally{
    try{void reader.cancel().catch(()=>{});}catch{}
    try{reader.releaseLock();}catch{}
  }
}

async function runProvider({provider,device,gate,open,trials,signal,onEvent,clock,sleep,resumeFrom,wait=bounded,quality=false,ordinalBase,readCloudflareUsage}){
  let completed=0,recorded=0,lengthLimited=0;
  for(const trial of trials){
    check(!signal.aborted,"canceled");
    const request={...trial.request,requestId:"c1d_req_"+idSuffix(),taskId:"c1d_task_"+idSuffix()};
    const estimate=reserveEstimateForPayload(provider,trial.payloads[provider],request.maxTokens);
    const ordinal=(ordinalBase??(provider==="cloudflare"?resumeFrom:Math.max(15,resumeFrom)))+recorded;
    if(provider==="groq")await waitForGroqCapacity(gate,device,estimate.units,signal,sleep,clock,quality?waitMs=>onEvent({type:"capacity_wait",provider,ordinal,caseId:trial.caseId,condition:trial.condition,waitMs}):undefined);
    check(!signal.aborted,"canceled");
    if(quality){
      if(provider==="cloudflare")await gate.refreshCloudflareUsage(device.deviceId,device.credential,request,readCloudflareUsage);
      const s=qualitySnapshot(await gate.admissionSnapshot(device.deviceId,device.credential));
      check(s.diagnosticProvider===provider,"state_unavailable");
      if(provider==="cloudflare")checkQualityBatch(s,{cloudflare:{calls:1,units:estimate.units,maxUnit:estimate.units},groq:{calls:0,units:0,maxUnit:0}});
      else{
        check(s.secondaryAllowed===true,"consent_required");
        preflightProvider(s,provider,{calls:1,units:estimate.units,maxUnit:estimate.units});
      }
    }
    check(!signal.aborted,"canceled");
    onEvent({type:"progress",provider,completed,recorded,total:trials.length,ordinal,caseId:trial.caseId,condition:trial.condition});
    const lease=await gate.begin(device.deviceId,device.credential,request,true,trial.payloads);
    check(lease.provider===provider,"state_unavailable");
    const started=clock(),policy=c1dTimeoutPolicy(trial.request.effort),abort=new AbortController();
    const evidence=quality?createTerminalUsageObserver(provider,lease.estimatedUnits):null;
    check(Number.isSafeInteger(lease.expires),"state_unavailable");
    const deadline=Math.min(started+policy.totalMs,lease.expires-LEASE_MARGIN_MS);
    const relay=()=>abort.abort();
    signal.addEventListener("abort",relay,{once:true});
    if(signal.aborted)relay();
    let phase="open",timeoutPhase=null;
    const waitPhase=(makePending,ms,stage)=>{
      const remaining=deadline-clock();
      phase=remaining<=ms?"total":stage;
      check(remaining>0,"upstream_timeout");
      check(!abort.signal.aborted,"canceled");
      return wait(makePending(),abort.signal,Math.min(ms,remaining),"upstream_timeout");
    };
    let opened=false,terminal=false,usage=null,output="",ttftMs=null,status="error",reason=null,code=null,chargedUnits=null;
    try{
      const stream=await waitPhase(()=>{
        const pending=Promise.resolve().then(()=>{
          check(!abort.signal.aborted,"canceled");
          return open(provider,trial.payloads[provider],abort.signal,
            provider==="groq"?rate=>gate.noteGroqRate(lease.leaseId,rate):undefined);
        });
        pending.then(s=>{if(abort.signal.aborted)void s?.cancel?.().catch(()=>{});},()=>{});
        return pending;
      },policy.openMs,"open");
      opened=true;
      const firstDeadline=clock()+policy.firstVisibleMs;
      const chunks=streamChunks(stream,abort.signal);
      const iterator=normalizeStream(provider,request,evidence?evidence.forward(chunks,abort.signal):chunks)[Symbol.asyncIterator]();
      try{
        while(true){
          const stage=ttftMs===null?"first_visible":"stream_idle";
          const budget=ttftMs===null?firstDeadline-clock():policy.idleMs;
          phase=stage;
          check(budget>0,"upstream_timeout");
          const next=await waitPhase(()=>iterator.next(),budget,stage);
          if(next.done)break;
          const event=next.value;
          if(quality)check(!signal.aborted,"canceled");
          if(event.type==="text_delta"){
            if(ttftMs===null)ttftMs=clock()-started;
            output+=event.text;
          }else if(event.type==="usage"){
            usage=event;
          }else if(event.type==="finish"){
            terminal=true;status=event.status;reason=event.reason;
          }else if(event.type==="error"){
            code=event.code;status="error";
          }
          if(terminal||code)break;
        }
      }finally{abort.abort();try{void iterator.return?.().catch(()=>{});}catch{}}
      if(terminal){
        const reconciled=usage?.status==="actual"?{inputTokens:usage.inputTokens,outputTokens:usage.outputTokens}:null;
        const finished=await gate.finish(lease.leaseId,provider,reconciled,status);
        chargedUnits=finished.chargedUnits;
      }
    }catch(e){
      code=e instanceof ProtocolError?e.code:"upstream_unknown";
      if(code==="upstream_timeout")timeoutPhase=phase;
      if(!opened&&SAFE_OPEN_ERRORS.has(code)&&(!quality||code!=="unsupported_stream")){
        if(provider==="cloudflare"&&code==="quota_exhausted")await gate.noteCloudflareQuota(lease.leaseId);
        const finished=await gate.finish(lease.leaseId,provider,null,"error");
        chargedUnits=finished.chargedUnits;terminal=true;
      }
    }finally{
      abort.abort();signal.removeEventListener("abort",relay);
    }
    const lengthObservation=terminal&&!code&&status==="incomplete"&&reason==="length"&&Number.isSafeInteger(chargedUnits)&&chargedUnits>=0;
    const completeObservation=terminal&&!code&&status==="complete"&&Number.isSafeInteger(chargedUnits)&&chargedUnits>=0;
    const result={
      type:"trial",recorded:completeObservation||lengthObservation,ordinal,requestId:request.requestId,timeoutPolicy:policy,timeoutPhase:code==="upstream_timeout"?(timeoutPhase??phase):null,caseId:trial.caseId,condition:trial.condition,provider,model:MODELS[provider],
      skillIds:trial.meta.skillIds,routeSkillIds:trial.meta.routeSkillIds,
      contextState:trial.meta.contextState,contextMessageCount:trial.meta.contextMessageCount,
      effort:trial.meta.effort,maxTokens:trial.meta.maxTokens,
      status:terminal?status:"error",reason,code,output,ttftMs,totalMs:clock()-started,
      usage:usage?{status:usage.status,inputTokens:usage.inputTokens??null,outputTokens:usage.outputTokens??null}: {status:"unknown"},
      estimatedUnits:lease.estimatedUnits,actualChargedUnits:chargedUnits,
      expected:trial.expected,
      ...(quality?{qualityPolicy:trial.meta.qualityPolicy,usageEvidence:evidence.summarize({usage,
        terminalEvent:terminal&&reason?{status,reason}:null,errorCode:code,canceled:signal.aborted})}:{})
    };
    onEvent(result);
    if(!completeObservation&&!lengthObservation)fail(code??(terminal?"incomplete_trial":"interrupted_stream"));
    recorded++;
    if(lengthObservation)lengthLimited++;else completed++;
  }
  return {completed,recorded,lengthLimited};
}

export async function runC1dPilot({gate,open,readCloudflareUsage,resumeFrom=0,signal=new AbortController().signal,onEvent=()=>{},clock=()=>Date.now(),sleep=delay,wait=bounded}){
  check(gate&&typeof gate.issuePairing==="function"&&typeof open==="function","state_unavailable");
  check(typeof readCloudflareUsage==="function"&&typeof gate.refreshCloudflareUsage==="function","analytics_unavailable");
  validateC1dCursor(resumeFrom);
  check(!signal.aborted,"canceled");
  const startedAt=clock();
  const trials=buildC1dTrials(),selected=selectC1dTrials(trials,resumeFrom),estimates=estimateC1dBatch(trials,resumeFrom);
  const results={cloudflare:null,groq:null};
  onEvent({type:"start",suite:C1D_SUITE_ID,resumeFrom,plannedTrials:estimates.cloudflare.calls+estimates.groq.calls,totalTrials:trials.length*C1D_PROVIDERS.length,
    cases:C1D_CASES.length,conditions:[...C1D_CONDITIONS],providers:C1D_PROVIDERS.map(p=>({provider:p,model:MODELS[p]})),
    estimated:{cloudflare:estimates.cloudflare,groq:estimates.groq}});
  const cfPairing=await gate.issuePairing(false,"cloudflare");
  const cfDevice=await gate.enroll(cfPairing);
  try{
    await gate.refreshCloudflareUsage(cfDevice.deviceId,cfDevice.credential,
      {requestId:"c1d_preflight_usage_v1"},readCloudflareUsage);
    const snapshot=await gate.admissionSnapshot(cfDevice.deviceId,cfDevice.credential);
    preflightC1dBatch(snapshot,estimates);
    results.cloudflare=await runProvider({provider:"cloudflare",device:cfDevice,gate,open,trials:selected.cloudflare,
      signal,onEvent,clock,sleep,resumeFrom,wait});
  }finally{await gate.revoke(cfDevice.deviceId);}
  check(!signal.aborted,"canceled");
  const groqPairing=await gate.issuePairing(true,"groq");
  const groqDevice=await gate.enroll(groqPairing);
  try{
    const snapshot=await gate.admissionSnapshot(groqDevice.deviceId,groqDevice.credential);
    preflightProvider(snapshot,"groq",estimates.groq);
    results.groq=await runProvider({provider:"groq",device:groqDevice,gate,open,trials:selected.groq,
      signal,onEvent,clock,sleep,resumeFrom,wait});
  }finally{await gate.revoke(groqDevice.deviceId);}
  return Object.freeze({
    suite:C1D_SUITE_ID,totalTrials:trials.length*C1D_PROVIDERS.length,resumeFrom,plannedTrials:estimates.cloudflare.calls+estimates.groq.calls,
    completedTrials:results.cloudflare.completed+results.groq.completed,
    recordedTrials:results.cloudflare.recorded+results.groq.recorded,
    lengthLimitedTrials:results.cloudflare.lengthLimited+results.groq.lengthLimited,
    byProvider:{cloudflare:results.cloudflare.completed,groq:results.groq.completed},
    recordedByProvider:{cloudflare:results.cloudflare.recorded,groq:results.groq.recorded},
    lengthLimitedByProvider:{cloudflare:results.cloudflare.lengthLimited,groq:results.groq.lengthLimited},caseCount:C1D_CASES.length,conditionCount:C1D_CONDITIONS.length,
    elapsedMs:Math.max(0,clock()-startedAt)
  });
}


// Isolated runner for the matched follow-up. It is not exposed by the default
// gateway until a separate owner-confirmation integration and review.
export async function runC1dQualityPilot({gate,open,readCloudflareUsage,signal=new AbortController().signal,onEvent=()=>{},clock=()=>Date.now(),sleep=delay,wait=bounded}){
  check(gate&&typeof gate.issuePairing==="function"&&typeof open==="function","state_unavailable");
  check(typeof readCloudflareUsage==="function"&&typeof gate.refreshCloudflareUsage==="function","analytics_unavailable");
  check(!signal.aborted,"canceled");
  const startedAt=clock();
  let plan,cf,groq;
  const cfDevice=await gate.enroll(await gate.issuePairing(false,"cloudflare"));
  try{
    check(!signal.aborted,"canceled");
    await gate.refreshCloudflareUsage(cfDevice.deviceId,cfDevice.credential,{requestId:"c1d_quality_preflight_v2"},readCloudflareUsage);
    const s=await gate.admissionSnapshot(cfDevice.deviceId,cfDevice.credential);
    check(s.diagnosticProvider==="cloudflare","state_unavailable");
    plan=planC1dQualityBatch(s,{signal});
    onEvent({type:"start",suite:C1D_QUALITY_SUITE_ID,qualityPolicy:plan.policy,plannedTrials:6,totalTrials:6,
      cases:1,conditions:[...C1D_CONDITIONS],commonCap:plan.commonCap,minimumCompletionTokens:plan.minimumCompletionTokens,
      upperCompletionTokens:plan.upperCompletionTokens,effort:"complex",
      providers:C1D_PROVIDERS.map(provider=>({provider,model:MODELS[provider]})),estimated:plan.estimates});
    cf=await runProvider({provider:"cloudflare",device:cfDevice,gate,open,trials:plan.trials,signal,onEvent,
      clock,sleep,resumeFrom:0,wait,quality:true,ordinalBase:0,readCloudflareUsage});
  }finally{await gate.revoke(cfDevice.deviceId);}
  check(!signal.aborted,"canceled");
  const groqDevice=await gate.enroll(await gate.issuePairing(true,"groq"));
  try{
    const s=qualitySnapshot(await gate.admissionSnapshot(groqDevice.deviceId,groqDevice.credential));
    check(s.diagnosticProvider==="groq"&&s.secondaryAllowed===true,"consent_required");
    preflightProvider(s,"groq",plan.estimates.groq);
    groq=await runProvider({provider:"groq",device:groqDevice,gate,open,trials:plan.trials,signal,onEvent,
      clock,sleep,resumeFrom:0,wait,quality:true,ordinalBase:3,readCloudflareUsage});
  }finally{await gate.revoke(groqDevice.deviceId);}
  return Object.freeze({suite:C1D_QUALITY_SUITE_ID,qualityPolicy:plan.policy,commonCap:plan.commonCap,
    totalTrials:6,plannedTrials:6,recordedTrials:cf.recorded+groq.recorded,
    completedTrials:cf.completed+groq.completed,lengthLimitedTrials:cf.lengthLimited+groq.lengthLimited,
    byProvider:{cloudflare:cf.completed,groq:groq.completed},
    recordedByProvider:{cloudflare:cf.recorded,groq:groq.recorded},
    lengthLimitedByProvider:{cloudflare:cf.lengthLimited,groq:groq.lengthLimited},
    caseCount:1,conditionCount:3,elapsedMs:Math.max(0,clock()-startedAt)});
}

export function createC1dEvaluationResponse({request,gate,open,readCloudflareUsage,resumeFrom=0,onClose=()=>{}}){
  const abort=new AbortController();
  const headers={
    "Cache-Control":"no-store","X-Content-Type-Options":"nosniff",
    "Referrer-Policy":"no-referrer","Content-Type":"application/x-ndjson; charset=utf-8"
  };
  let finished=false;
  const relay=()=>abort.abort();
  const finalize=()=>{
    if(finished)return;
    finished=true;
    request.signal.removeEventListener("abort",relay);
    onClose();
  };
  request.signal.addEventListener("abort",relay,{once:true});
  if(request.signal.aborted)abort.abort();
  const stream=new ReadableStream({
    start(controller){
      const send=value=>{
        if(finished)return;
        try{controller.enqueue(enc.encode(JSON.stringify(value)+"\n"));}catch{}
      };
      runC1dPilot({gate,open,readCloudflareUsage,resumeFrom,signal:abort.signal,onEvent:send})
        .then(summary=>send({type:"complete",summary}))
        .catch(e=>send({type:"error",code:e instanceof ProtocolError?e.code:"state_unavailable"}))
        .finally(()=>{finalize();try{controller.close();}catch{}});
    },
    cancel(){abort.abort();}
  });
  return new Response(stream,{headers});
}

export function createC1dQualityEvaluationResponse({request,gate,open,readCloudflareUsage,onClose=()=>{},clock=()=>Date.now(),sleep=delay,wait=bounded,heartbeatMs=10000}){
  const abort=new AbortController();
  const headers={
    "Cache-Control":"no-store","X-Content-Type-Options":"nosniff",
    "Referrer-Policy":"no-referrer","Content-Type":"application/x-ndjson; charset=utf-8"
  };
  let finished=false,heartbeat=null;
  const stopHeartbeat=()=>{if(heartbeat!==null){clearInterval(heartbeat);heartbeat=null;}};
  const relay=()=>{stopHeartbeat();abort.abort();};
  const finalize=()=>{
    if(finished)return;
    finished=true;stopHeartbeat();
    request.signal.removeEventListener("abort",relay);
    onClose();
  };
  request.signal.addEventListener("abort",relay,{once:true});
  if(request.signal.aborted)abort.abort();
  const stream=new ReadableStream({
    start(controller){
      const send=value=>{
        if(finished)return;
        try{controller.enqueue(enc.encode(JSON.stringify(value)+"\n"));}catch{stopHeartbeat();abort.abort();}
      };
      if(!abort.signal.aborted)heartbeat=setInterval(()=>send({type:"heartbeat"}),heartbeatMs);
      runC1dQualityPilot({gate,open,readCloudflareUsage,signal:abort.signal,onEvent:send,clock,sleep,wait})
        .then(summary=>send({type:"complete",summary}))
        .catch(e=>send({type:"error",code:e instanceof ProtocolError?e.code:"state_unavailable"}))
        .finally(()=>{finalize();try{controller.close();}catch{}});
    },
    cancel(){stopHeartbeat();abort.abort();}
  });
  return new Response(stream,{headers});
}
