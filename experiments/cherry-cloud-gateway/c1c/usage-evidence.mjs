// C1c offline-only metadata inspector. No dispatch, storage, admission, or quota credits.
import {MODELS,ProtocolError,validateRequest,ssePayloads,normalizeStream} from "../protocol.mjs";
const enc=new TextEncoder();
const boundedCount=n=>Number.isSafeInteger(n)&&n>=0&&n<=10000000;
const same=(a,b)=>a.inputTokens===b.inputTokens&&a.outputTokens===b.outputTokens;
const check=(ok,code)=>{if(!ok)throw new ProtocolError(code);};
const knownFinish=r=>r==="stop"||r==="length";
function numericUsage(u){
 if(!u||typeof u!=="object"||Array.isArray(u)||!boundedCount(u.prompt_tokens)||!boundedCount(u.completion_tokens))return null;
 if(Object.hasOwn(u,"total_tokens")&&u.total_tokens!==u.prompt_tokens+u.completion_tokens)return null;
 return {inputTokens:u.prompt_tokens,outputTokens:u.completion_tokens};
}
function tracker(provider){
 let first=null,finish=null,terminal=null,observations=0,terminalCount=0,invalid=false,conflicting=false,done=false;
 function record(raw,source){
  if(raw===null||raw===undefined)return;
  observations++;
  const counts=numericUsage(raw);
  if(!counts){invalid=true;return;}
  if(first&&!same(first,counts))conflicting=true;
  if(!first)first=counts;
  if(source){terminalCount++;terminal={source,counts};}
 }
 return {
  observe(data){
   if(data==="[DONE]"){done=true;return;}
   if(done)return; // existing normalizer rejects any data after DONE
   let obj;try{obj=JSON.parse(data);}catch{return;}
   if(!obj||typeof obj!=="object"||Array.isArray(obj))return;
   const choices=Array.isArray(obj.choices)?obj.choices:null;
   const choice=choices?.length===1?choices[0]:null;
   const priorFinish=finish,frameFinish=choice?.finish_reason;
   const explicitFinal=knownFinish(priorFinish);
   const cfSummary=provider==="cloudflare"&&explicitFinal&&obj.response===""&&
    Object.keys(obj).length===2&&Object.hasOwn(obj,"usage");
   const emptyChoices=explicitFinal&&choices?.length===0;
   record(obj.usage,cfSummary?"cloudflare_final_summary":emptyChoices?"empty_choices_final_summary":null);
   record(obj.x_groq?.usage,provider==="groq"&&knownFinish(frameFinish)?"groq_finish_associated":null);
   if(frameFinish!=null)finish=frameFinish;
  },
  evidence(){
   return {observations,terminalCount,invalid,conflicting,done,finish,
    candidate:terminal?{source:terminal.source,counts:{...terminal.counts}}:null};
  }
 };
}

// Share one metadata-only observer with the matched experiment. No tee, raw
// stream persistence, provider calls, quota mutation, or admission authority.
export function createTerminalUsageObserver(provider,reservationUnits){
 check(Object.hasOwn(MODELS,provider),"invalid_request");
 check(Number.isSafeInteger(reservationUnits)&&reservationUnits>=0,"invalid_request");
 const monitor=tracker(provider);
 return {
  async *forward(chunks,signal){
   check(!signal?.aborted,"canceled");
   for await(const data of ssePayloads(chunks)){
    check(!signal?.aborted,"canceled");
    monitor.observe(data);
    yield enc.encode(data.split("\n").map(line=>"data: "+line+"\n").join("")+"\n");
   }
   check(!signal?.aborted,"canceled");
  },
  summarize({usage=null,terminalEvent=null,errorCode=null,canceled=false}={}){
   const reportedTokens=usage?.status==="actual"&&boundedCount(usage.inputTokens)&&boundedCount(usage.outputTokens)?
    {inputTokens:usage.inputTokens,outputTokens:usage.outputTokens}:null;
 const observed=monitor.evidence();
 const verifiedTerminal=terminalEvent!==null&&knownFinish(terminalEvent.reason)&&observed.done;
 let evidenceStatus;
 if(canceled||errorCode==="canceled")evidenceStatus="canceled";
 else if(errorCode)evidenceStatus="stream_error";
 else if(!verifiedTerminal)evidenceStatus="unverified_terminal";
 else if(observed.invalid)evidenceStatus="invalid_usage";
 else if(observed.conflicting)evidenceStatus="conflicting_usage";
 else if(observed.terminalCount>1)evidenceStatus="duplicate_terminal";
 else if(!observed.observations)evidenceStatus="missing_usage";
 else if(!observed.candidate)evidenceStatus="intermediate_only";
 else if(!reportedTokens||!same(reportedTokens,observed.candidate.counts))evidenceStatus="conflicting_usage";
 else evidenceStatus="terminal_candidate";
 const metadataIssue=observed.invalid?"invalid_usage":observed.conflicting?"conflicting_usage":observed.terminalCount>1?"duplicate_terminal":null;
 const derivedUnits=reportedTokens===null?null:provider==="cloudflare"?
  Math.ceil((reportedTokens.inputTokens*9091+reportedTokens.outputTokens*27273)/1000000):
  reportedTokens.inputTokens+reportedTokens.outputTokens;
 return Object.freeze({
  provider,answerStatus:canceled?"canceled":errorCode?"error":terminalEvent?.status??"unknown",
  finishReason:terminalEvent?.reason??null,errorCode,
  evidenceStatus,metadataIssue,usageObservations:observed.observations,
  terminalCandidates:observed.terminalCount,
  terminalSource:evidenceStatus==="terminal_candidate"?observed.candidate.source:null,
  reportedTokens:reportedTokens?Object.freeze(reportedTokens):null,
  reservationUnits,reportedDerivedUnits:derivedUnits,
  illustrativeConservativeUnits:Math.max(reservationUnits,derivedUnits??0),
  downwardReconciliationAllowed:false
 });
  }
 };
}

// The original normalizer still decides stream/answer status. Cancellation
// checks here are between events; no claim of upstream abort.
export async function inspectTerminalUsage(provider,requestInput,chunks,{reservationUnits,signal}={}){
 const request=validateRequest(requestInput);
 const observer=createTerminalUsageObserver(provider,reservationUnits);
 let usage=null,terminalEvent=null,errorCode=null;
 for await(const event of normalizeStream(provider,request,observer.forward(chunks,signal))){
  if(event.type==="usage")usage=event;
  else if(event.type==="finish")terminalEvent={status:event.status,reason:event.reason};
  else if(event.type==="error")errorCode=event.code;
 }
 return observer.summarize({usage,terminalEvent,errorCode,canceled:signal?.aborted===true});
}
