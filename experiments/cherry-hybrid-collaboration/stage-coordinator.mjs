// Offline synthetic-only coordinator. Finite mock SSE, not a live transport.
import {MODELS,ProtocolError,normalizeStream,validateRequest} from '../cherry-cloud-gateway/protocol.mjs';
import {planQualityEnvelope} from '../cherry-cloud-gateway/c1c/quality-envelope.mjs';
import {LEASE_MS,reserveEstimateForPayload} from '../cherry-cloud-gateway/security.mjs';
import {createOfflineTaskLedger} from './task-ledger.mjs';
const check=(ok,code)=>{if(!ok)throw new ProtocolError(code);};
const reason=e=>e instanceof ProtocolError?e.code:'state_unavailable';
const units=p=>p==='groq'?'token_estimate':'neuron_estimate';
const timing=remainingMs=>({remainingMs,firstMs:45000,idleMs:25000,leaseMs:LEASE_MS});
// Exact canonical JSON for a small synthetic fixture; reject duplicate keys,
// prose, extra fields, escaped aliases and noncanonical number representations.
// Facts are independently checked by the ledger, never trusted from model text.
function parseFacts(text,fixture){
 const value=JSON.parse(text);
 const keys=fixture==='arithmetic'?['actualTotal','reportedTotal','difference']:['aStatus','bValue'];
 if(!value||Array.isArray(value)||typeof value!=='object'||Object.keys(value).length!==keys.length||
    !keys.every(k=>Object.hasOwn(value,k)))throw new ProtocolError('invalid_result');
 // JSON.stringify preserves insertion order, rejects duplicate keys on roundtrip.
 if(JSON.stringify(value)!==text.trim())throw new ProtocolError('invalid_result');
 return value;
}
export function createSyntheticCoordinator({gate,deviceId,credential,clock,readConsent,readAnalytics,openFixture}){
 check(gate&&typeof clock==='function'&&typeof readConsent==='function'&&typeof readAnalytics==='function'&&typeof openFixture==='function','invalid_request');
 const ledger=createOfflineTaskLedger({clock,timingPolicy:'staged-candidate',maxTasks:1});
 let used=false,last=-1;
 const now=()=>{const n=clock();check(Number.isSafeInteger(n)&&n>=0&&n>=last,'invalid_clock');last=n;return n;};
 const allowed=(provider,signal,deadline)=>{
  check(!signal?.aborted,'canceled');check(now()<deadline,'task_deadline');
  check(readConsent(provider)===true,'consent_required');
 };
 async function stage({name,provider,request,payloads,deadline,signal,receipts}){
  let lease=null,opened=false,terminal=null,usage=null,body='',receipt=null;
  try{
   allowed(provider,signal,deadline);
   check(deadline-now()>=100000,'deadline_too_short');
   lease=await gate.begin(deviceId,credential,request,provider==='groq',payloads,{preferredProvider:provider,allowAlternate:false},true);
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
   opened=true;receipt.status='stream_opening';
   const chunks=await openFixture({stage:name,provider,request:structuredClone(request),payload:structuredClone(payloads[provider])});
   for await(const e of normalizeStream(provider,request,chunks)){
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
   const response=(status,why=null)=>({status,reason:why,result:structuredClone(result),explanationText,
    explanationAuthoritative:false,receipts:structuredClone(receipts)});
   try{
    const start=ledger.begin({request:r,conversationId,consent:{groq:readConsent('groq')===true,cloudflare:readConsent('cloudflare')===true},materialExplanation});
    if(start.mode!=='offline_task_proposal')return response('outside_fixture');
    allowed('groq',signal,start.task.taskDeadline);
    const s=await gate.admissionSnapshot(deviceId,credential);
    const p=planQualityEnvelope(r,s,{minimumCompletionTokens:2048,timing:timing(start.task.taskDeadline-now()),
     preferredProvider:'groq',allowAlternate:false,requestConsent:true,communicationRevision:'v1.2',signal});
    check(p.meta.preferredProvider==='groq','provider_mismatch');
    const a=await stage({name:'task',provider:'groq',request:p.request,payloads:p.payloads,deadline:start.task.taskDeadline,signal,receipts});
    if(!a.terminal)return response('task_unverified',a.reason);
    let facts=null;
    try{facts=parseFacts(a.body,start.task.fixture);}catch{}
    const recorded=ledger.recordTaskTerminal({...scope,event:a.terminal,result:facts});
    if(!recorded.result)return response('task_unverified',recorded.taskStatus);
    result=recorded.result;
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
    return response('verified_result_with_mock_explanation');
   }catch(e){return response(result?'direct_verified_result':'task_unverified',reason(e));}
  }
 });
}
