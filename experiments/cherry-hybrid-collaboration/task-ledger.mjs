// C04/C05 synthetic-only, in-memory reference contract. No actual dispatch,
// quota reservation, runtime import, storage, user records, or provider text.
import {validateRequest,MODELS,ProtocolError} from '../cherry-cloud-gateway/protocol.mjs';
import {routeRole} from '../cherry-cloud-gateway/c1e/role-router.mjs';
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT,resolveCommunicationEvidence} from '../cherry-cloud-gateway/c1f/dev-auto.mjs';
import {planQualityEnvelope} from '../cherry-cloud-gateway/c1c/quality-envelope.mjs';
const check=(ok,code='invalid_request')=>{if(!ok)throw new ProtocolError(code);};
const exact=(v,keys)=>v!==null&&typeof v==='object'&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const id=v=>typeof v==='string'&&/^[A-Za-z0-9_-]{16,80}$/.test(v);
const integer=v=>Number.isSafeInteger(v)&&v>=0;
const fixtures=Object.freeze({
 arithmetic:Object.freeze({actualTotal:200,reportedTotal:210,difference:10}),
 pendingZero:Object.freeze({aStatus:'pending',bValue:0})
});
const fixtureFor=r=>r.messages.length===1&&r.messages[0].content===SYNTHETIC_TASK_PROMPT?'arithmetic':
 r.messages.length===1&&r.messages[0].content===SYNTHETIC_KNOWLEDGE_PROMPT?'pendingZero':null;
function validFacts(key,value){
 const expected=fixtures[key];
 return exact(value,Object.keys(expected))&&Object.keys(expected).every(k=>Object.is(value[k],expected[k]));
}
function terminalMatches(event,task,requestId,provider){
 const base=['version','taskId','requestId','provider','model','type'];
 const shape=event?.type==='finish'?['status','reason']:['code','partial'];
 check(exact(event,[...base,...shape])&&event.version===1&&event.taskId===task.taskId&&event.requestId===requestId&&
  event.provider===provider&&event.model===MODELS[provider],'terminal_identity_mismatch');
 check(event.type==='finish'?(['complete','incomplete'].includes(event.status)&&typeof event.reason==='string'):
  (['error','canceled'].includes(event.type)&&typeof event.code==='string'&&typeof event.partial==='boolean'),'invalid_terminal');
 return event.type==='finish'&&event.status==='complete'&&event.reason==='stop';
}
// Only trusted synthetic test code may call this seam. All receipts and
// admission snapshots are simulated; no method is an HTTP/client interface.
export function createOfflineTaskLedger({clock,maxTasks=32,timingPolicy='single-window',snapshotMaxAgeMs=0}={}){
 check(typeof clock==='function'&&Number.isSafeInteger(maxTasks)&&maxTasks>=1&&maxTasks<=128&&['single-window','staged-candidate'].includes(timingPolicy)&&integer(snapshotMaxAgeMs)&&snapshotMaxAgeMs<=1000);
 const tasks=new Map(),requests=new Set();let last=-1;
 const time=()=>{const n=clock();check(integer(n)&&n>=last&&n<=Number.MAX_SAFE_INTEGER-220000,'invalid_clock');last=n;return n;};
 const get=(taskId,conversationId)=>{
  const t=tasks.get(taskId);check(t&&t.conversationId===conversationId,'task_scope_denied');return t;
 };
 const copy=t=>structuredClone(t);
 const usable=(t,deadline=t.deadline)=>{check(time()<deadline,'task_deadline');};
 return Object.freeze({
  begin({request,conversationId,consent,materialExplanation}){
   const r=validateRequest(request);
   check(id(conversationId)&&exact(consent,['groq','cloudflare'])&&typeof consent.groq==='boolean'&&typeof consent.cloudflare==='boolean'&&
    typeof materialExplanation==='boolean');
   const route=routeRole({request:r,evidence:resolveCommunicationEvidence(r),nativeAction:null});
   if(route.lane!=='task')return {mode:'unchanged_conversation',providerPreference:route.providerPreference};
   const fixture=fixtureFor(r);check(fixture!==null,'unsupported_fixture');
   check(consent.groq,'consent_required');
   check(!tasks.has(r.taskId)&&!requests.has(r.requestId),'duplicate_task');
   check(tasks.size<maxTasks,'ledger_full');
   const now=time();
   const eligible=route.gemmaFollowUp==='optional_only_after_success'&&materialExplanation;
   const staged=timingPolicy==='staged-candidate'&&eligible&&consent.cloudflare;
   const t={taskId:r.taskId,conversationId,taskRequestId:r.requestId,fixture,createdAt:now,deadline:now+(staged?220000:110000),taskDeadline:now+110000,explanationDeadline:null,
    taskStatus:'awaiting_mock_terminal',result:null,explanationStatus:eligible?'eligible_after_success':'not_needed',
    explanationRequestId:null,cloudflareConsent:consent.cloudflare};
   tasks.set(r.taskId,t);requests.add(r.requestId);
   return {mode:'offline_task_proposal',providerPreference:'groq',task:copy(t)};
  },
  recordTaskTerminal({taskId,conversationId,event,result}){
   const t=get(taskId,conversationId);
   check(t.taskStatus==='awaiting_mock_terminal','task_already_recorded');
   // Expiry, mismatched identity or malformed terminal never authorizes explanation.
   usable(t,t.taskDeadline);
   const complete=terminalMatches(event,t,t.taskRequestId,'groq');
   if(!complete||!validFacts(t.fixture,result)){
    t.taskStatus=complete?'invalid_result':'unverified_task';t.explanationStatus='blocked_task';
   }else{
    t.taskStatus='verified_synthetic_result';
    t.result={facts:{...fixtures[t.fixture]},provenance:{kind:'synthetic_fixture_validation',fixture:t.fixture,provider:'groq',requestId:t.taskRequestId}};
   }
   return copy(t);
  },
  prepareExplanation({taskId,conversationId,requestId,cloudflareConsent,snapshot,signal}){
   const t=get(taskId,conversationId);
   check(t.taskStatus==='verified_synthetic_result','task_not_verified');
   check(t.explanationStatus==='eligible_after_success','explanation_not_eligible');
   check(id(requestId)&&!requests.has(requestId),'duplicate_request');
   check(typeof cloudflareConsent==='boolean');
   // A denied or failed explanation cannot become an implicit retry.
   requests.add(requestId);t.explanationRequestId=requestId;t.explanationStatus='denied';
   try{
    const now=time(),remaining=Math.min(110000,t.deadline-now);
    check(!signal?.aborted,'canceled');
    check(t.cloudflareConsent&&cloudflareConsent,'consent_required');
    check(remaining>0,'task_deadline');
    check(snapshot&&integer(snapshot.now)&&snapshot.now<=now&&now-snapshot.now<=snapshotMaxAgeMs&&['auto','cloudflare'].includes(snapshot.diagnosticProvider),'explanation_snapshot_unavailable');
    const data={facts:t.result.facts,provenance:t.result.provenance};
    const r=validateRequest({version:1,requestId,taskId,effort:'complex',maxTokens:4096,messages:[{role:'user',
     content:'Explain these independently validated synthetic facts in natural Burmese. Preserve exact facts; pending is a status, zero is a numeric value. Do not infer verification, actual records, actions or capabilities. Evidence: '+JSON.stringify(data)}]});
    const plan=planQualityEnvelope(r,snapshot,{minimumCompletionTokens:2048,
     timing:{remainingMs:remaining,firstMs:45000,idleMs:25000,leaseMs:120000},
     preferredProvider:'cloudflare',allowAlternate:false,requestConsent:false,communicationRevision:'v1.2',signal});
    check(plan.meta.preferredProvider==='cloudflare'&&plan.meta.eligibleProviders.length===1&&plan.meta.eligibleProviders[0]==='cloudflare','explanation_provider_mismatch');
    t.explanationStatus='planned_not_dispatched';t.explanationDeadline=now+remaining;
    return {mode:'offline_advisory_only',provider:'cloudflare',allowAlternate:false,request:structuredClone(plan.request),
     payload:structuredClone(plan.payloads.cloudflare),preparedPayloads:structuredClone(plan.payloads),estimate:structuredClone(plan.meta.estimated.cloudflare),task:copy(t)};
   }catch(e){
    t.explanationStatus=e.code==='canceled'?'canceled':'denied';
    return {mode:'direct_verified_result',reason:e.code??'state_unavailable',task:copy(t)};
   }
  },
  recordExplanationTerminal({taskId,conversationId,event}){
   const t=get(taskId,conversationId);check(t.explanationStatus==='planned_not_dispatched','explanation_not_planned');
   usable(t,t.explanationDeadline);
   const complete=terminalMatches(event,t,t.explanationRequestId,'cloudflare');
   // Terminal receipt is NOT semantic validation of generated explanation.
   t.explanationStatus=complete?'mock_transport_complete':'unverified_explanation';
   return copy(t);
  },
  cancel({taskId,conversationId}){
   const t=get(taskId,conversationId);
   if(t.taskStatus==='awaiting_mock_terminal')t.taskStatus='canceled_task';
   if(['eligible_after_success','planned_not_dispatched'].includes(t.explanationStatus))t.explanationStatus='canceled';
   return copy(t);
  },
  snapshot({taskId,conversationId}){return copy(get(taskId,conversationId));}
 });
}
