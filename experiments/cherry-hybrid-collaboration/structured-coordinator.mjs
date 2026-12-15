// Exact synthetic structured coordinator. Shared by isolated tests and the
// separately guarded Dev route; runtime injects private transport and receipt hooks.
import {MODELS,ProtocolError,normalizeStream,validateRequest} from '../cherry-cloud-gateway/protocol.mjs';
import {planStructuredTaskEnvelope} from '../cherry-cloud-gateway/c1c/quality-envelope.mjs';
import {LEASE_MS,reserveEstimateForPayload} from '../cherry-cloud-gateway/security.mjs';
import {createOfflineTaskLedger} from './task-ledger.mjs';
import {openGroqStructuredTask} from './groq-structured-adapter.mjs';
import {groqRateHeaders} from '../cherry-cloud-gateway/gateway.mjs';
const check=(ok,code)=>{if(!ok)throw new ProtocolError(code);};
const reason=e=>e instanceof ProtocolError?e.code:'state_unavailable';
const units=p=>p==='groq'?'token_estimate':'neuron_estimate';
const timing=remainingMs=>({remainingMs,firstMs:45000,idleMs:25000,leaseMs:LEASE_MS});
function createCoordinator({gate,deviceId,credential,clock,readConsent,readAnalytics,openFixture,fetchFixture,
 diagnosticFloor=false,timingPolicy='single-window',runtime=null}){
 check(gate&&typeof clock==='function'&&typeof readConsent==='function'&&typeof readAnalytics==='function'&&typeof openFixture==='function'&&typeof fetchFixture==='function'&&typeof diagnosticFloor==='boolean','invalid_request');
 const ledger=createOfflineTaskLedger({clock,timingPolicy,maxTasks:1,snapshotMaxAgeMs:runtime?1000:0});
 let used=false,last=-1,claimId=null;
 const now=()=>{const n=clock();check(Number.isSafeInteger(n)&&n>=0&&n>=last,'invalid_clock');last=n;return n;};
 const allowed=(provider,signal,deadline)=>{
  check(!signal?.aborted,'canceled');check(now()<deadline,'task_deadline');
  check(readConsent(provider)===true,'consent_required');
 };
 async function stage({name,provider,request,payloads,deadline,signal,receipts,structuredPlan=null}){
  let lease=null,opened=false,terminal=null,usage=null,body='',receipt=null;
  try{
   allowed(provider,signal,deadline);
   check(deadline-now()>=100000,'deadline_too_short');
   lease=structuredPlan?await gate.beginStructuredTask(deviceId,credential,structuredPlan,readConsent('groq')===true):
    await gate.begin(deviceId,credential,request,false,payloads,{preferredProvider:provider,allowAlternate:false},true);
   receipt={schema:1,stage:name,taskId:request.taskId,requestId:request.requestId,provider:lease.provider,model:MODELS[lease.provider],
    status:'reserved_not_opened',reservation:{units:lease.estimatedUnits,unit:units(lease.provider)},reconciledLocal:null,providerTokens:null};
   receipts.push(receipt);
   check(lease.provider===provider&&lease.fallbackProvider===null,'provider_mismatch');
   check(lease.estimatedUnits===reserveEstimateForPayload(provider,payloads[provider],request.maxTokens).units,'estimate_mismatch');
   const limit=Math.min(deadline,lease.expires-5000);
   allowed(provider,signal,limit);
   check(limit-now()>=100000,'deadline_too_short');
   // Mark uncertainty before opening. The fixture callback may throw after
   // opening; do not infer that the remote stage stopped.
   if(runtime){
    await runtime.markDispatch(claimId,lease.leaseId,provider);
    allowed(provider,signal,limit);
   }
   if(structuredPlan){
    const controller=new AbortController();
    const abort=()=>controller.abort();
    signal?.addEventListener('abort',abort,{once:true});
    if(signal?.aborted)abort();
    let first=true;
    const wait=p=>new Promise((resolve,reject)=>{
     let timer;
     const stop=()=>end(reject,new ProtocolError('canceled'));
     const end=(fn,value)=>{clearTimeout(timer);controller.signal.removeEventListener('abort',stop);fn(value);};
     Promise.resolve(p).then(v=>end(resolve,v),e=>end(reject,e));
     if(controller.signal.aborted){stop();return;}
     const ms=Math.min(first?45000:25000,limit-now());first=false;
     if(ms<=0){end(reject,new ProtocolError('task_deadline'));controller.abort();return;}
     timer=setTimeout(()=>{end(reject,new ProtocolError('upstream_timeout'));controller.abort();},ms);
     controller.signal.addEventListener('abort',stop,{once:true});
    });
    try{
     allowed('groq',signal,limit);
     opened=true;receipt.status='nonstream_opening';
     const value=await openGroqStructuredTask({authorization:runtime?runtime.authorization:'Bearer synthetic-secret-only',plan:structuredPlan,
      fetcher:(url,init)=>{allowed('groq',signal,limit);return fetchFixture(url,init);},signal:controller.signal,wait,
      rateHeaders:groqRateHeaders,onGroqRate:rate=>wait(gate.noteGroqRate(lease.leaseId,rate))});
     allowed('groq',signal,limit);
     check(value.event.taskId===request.taskId&&value.event.requestId===request.requestId&&value.event.provider==='groq'&&value.event.model===MODELS.groq,'terminal_identity_mismatch');
     receipt.providerTokens={...value.usage};
     const settled=await gate.finish(lease.leaseId,provider,value.usage,value.event.status);
     receipt.reconciledLocal={units:settled.chargedUnits,unit:units(provider)};
     receipt.status=value.event.status;receipt.reason=value.event.reason;
     return {terminal:value.event,facts:value.facts};
    }finally{signal?.removeEventListener('abort',abort);controller.abort();}
   }
   opened=true;receipt.status='stream_opening';
   const input={stage:name,provider,request:structuredClone(request),payload:structuredClone(payloads[provider])};
   const chunks=runtime?await runtime.openStream(input,signal,limit):await openFixture(input);
   const events=normalizeStream(provider,request,chunks);
   for await(const e of events){
    allowed(provider,signal,limit);
    check(e.taskId===request.taskId&&e.requestId===request.requestId&&e.provider===provider&&e.model===MODELS[provider],'terminal_identity_mismatch');
    if(e.type==='text_delta'){body+=e.text;receipt.status='streaming';}
    if(e.type==='usage'&&e.status==='actual'){usage={inputTokens:e.inputTokens,outputTokens:e.outputTokens};receipt.providerTokens={...usage};}
    if(e.type==='error')throw new ProtocolError(e.code);
    if(e.type==='finish'){terminal=e;break;}
   }
   check(terminal,'interrupted_stream');
   allowed(provider,signal,limit);
   const settled=await gate.finish(lease.leaseId,provider,usage,terminal.status);
   receipt.reconciledLocal={units:settled.chargedUnits,unit:units(provider)};
   receipt.status=terminal.status;receipt.reason=terminal.reason;
   return {terminal,body};
  }catch(e){
   const code=reason(e);
   if(receipt){receipt.reason=code;receipt.status=opened?'unknown_terminal':'not_opened';}
   if(lease&&!opened){
    try{const settled=await gate.finish(lease.leaseId,lease.provider,null,'not_opened');
     receipt.reconciledLocal={units:settled.chargedUnits,unit:units(lease.provider)};
    }catch{receipt.status='unknown_terminal';}
   }
   return {reason:code};
  }
 }
 return Object.freeze({
  async run({request,conversationId,explanationRequestId,materialExplanation,signal}){
   check(!used,'duplicate_task');used=true;
   const r=validateRequest(request),scope={taskId:r.taskId,conversationId},receipts=[];
   let result=null,explanationText=null;
   const response=async(status,why=null)=>{
    const output={status,reason:why,result:structuredClone(result),explanationText,
     explanationAuthoritative:false,receipts:structuredClone(receipts)};
    if(runtime&&claimId){
     try{await runtime.save(claimId,{status,facts:result?.facts??null,receipts});}
     catch{output.reason='state_unavailable';output.explanationText=null;output.status=result?'direct_verified_result':'task_unverified';}
    }
    return output;
   };
   try{
    const start=ledger.begin({request:r,conversationId,consent:{groq:readConsent('groq')===true,cloudflare:readConsent('cloudflare')===true},materialExplanation});
    if(start.mode!=='offline_task_proposal')return response('outside_fixture');
    allowed('groq',signal,start.task.taskDeadline);
    if(runtime)claimId=await runtime.claim(r,start.task.fixture,explanationRequestId);
    const s=await gate.admissionSnapshot(deviceId,credential);
    const p=planStructuredTaskEnvelope(r,s,{minimumCompletionTokens:diagnosticFloor?512:2048,timing:timing(start.task.taskDeadline-now()),
     requestConsent:readConsent('groq')===true,communicationRevision:'v1.2',projectStructuredReasoning:runtime!==null,signal});
    check(p.meta.preferredProvider==='groq','provider_mismatch');
    const a=await stage({name:'task',provider:'groq',request:p.request,payloads:p.payloads,deadline:start.task.taskDeadline,signal,receipts,structuredPlan:p});
    if(!a.terminal)return response('task_unverified',a.reason);
    const recorded=ledger.recordTaskTerminal({...scope,event:a.terminal,result:a.facts});
    if(!recorded.result)return response('task_unverified',recorded.taskStatus);
    result=recorded.result;
    if(runtime)await runtime.save(claimId,{status:'verified',facts:result.facts,receipts});
    if(recorded.explanationStatus!=='eligible_after_success')return response('direct_verified_result');
    allowed('cloudflare',signal,recorded.deadline);
    await gate.refreshCloudflareUsage(deviceId,credential,{requestId:explanationRequestId},readAnalytics);
    const snapshot=await gate.admissionSnapshot(deviceId,credential);
    const next=ledger.prepareExplanation({...scope,requestId:explanationRequestId,cloudflareConsent:readConsent('cloudflare')===true,snapshot,signal});
    if(next.mode!=='offline_advisory_only')return response('direct_verified_result',next.reason);
    const b=await stage({name:'explanation',provider:'cloudflare',request:next.request,payloads:next.preparedPayloads,deadline:next.task.explanationDeadline,signal,receipts});
    if(!b.terminal)return response('direct_verified_result',b.reason);
    const end=ledger.recordExplanationTerminal({...scope,event:b.terminal});
    if(end.explanationStatus!=='mock_transport_complete')return response('direct_verified_result','unverified_explanation');
    explanationText=b.body;
    return response(runtime?'verified_result_with_explanation':'verified_result_with_mock_explanation');
   }catch(e){return response(result?'direct_verified_result':'task_unverified',reason(e));}
  }
 });
}

// Preserve the isolated regression interface. Runtime uses the owner-approved
// independent stage windows only for material, consented explanations.
export function createStructuredSyntheticCoordinator(options){return createCoordinator({...options,runtime:null});}
export function createStructuredRuntimeCoordinator(options,runtime){
 check(runtime&&typeof runtime.authorization==='string'&&['claim','markDispatch','save','openStream'].every(k=>typeof runtime[k]==='function'),'invalid_request');
 return createCoordinator({...options,openFixture:()=>{throw new ProtocolError('disabled');},diagnosticFloor:false,timingPolicy:'staged-candidate',runtime});
}
