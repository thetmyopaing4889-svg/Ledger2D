// Explicit offline/server-injected bridge only. The default Worker does not enable it.
import {ProtocolError,validateRequest} from "../protocol.mjs";
import {planQualityEnvelope} from "./quality-envelope.mjs";
import {COMMUNICATION_REVISIONS} from "./communication-guide.mjs";
const check=(ok,code)=>{if(!ok)throw new ProtocolError(code);};

export function createQualityBridge({minimumCompletionTokens,clock=()=>Date.now(),communicationRevision="legacy"}={}){
 check(Number.isSafeInteger(minimumCompletionTokens)&&minimumCompletionTokens>=64&&minimumCompletionTokens<=8192,"invalid_request");
 check(typeof clock==="function"&&(communicationRevision==="v2"||COMMUNICATION_REVISIONS.includes(communicationRevision)),"invalid_request");
 return async (input,context)=>{
  const request=validateRequest(input);
  check(request.maxTokens>=minimumCompletionTokens,"quality_ceiling_too_low");
  check(context&&typeof context.gate?.admissionSnapshot==="function","state_unavailable");
  const routePolicy=context.routePolicy;
  if(routePolicy!==undefined)check(routePolicy&&typeof routePolicy==="object"&&!Array.isArray(routePolicy)&&
   Object.keys(routePolicy).length===2&&Object.hasOwn(routePolicy,"preferredProvider")&&
   Object.hasOwn(routePolicy,"allowAlternate")&&["cloudflare","groq"].includes(routePolicy.preferredProvider)&&
   typeof routePolicy.allowAlternate==="boolean","invalid_request");
  check(!context.signal?.aborted,"canceled");
  const start=clock();
  check(Number.isSafeInteger(start)&&Number.isSafeInteger(context.now)&&start>=context.now&&
   Number.isSafeInteger(context.remainingMs),"deadline_too_short");
  const snapshot=await context.gate.admissionSnapshot(context.deviceId,context.credential);
  check(!context.signal?.aborted,"canceled");
  const end=clock();
  check(Number.isSafeInteger(end)&&end>=start,"deadline_too_short");
  const result=planQualityEnvelope(request,snapshot,{
   minimumCompletionTokens,communicationRevision,knowledgeQuestion:context.knowledgeQuestion,requestConsent:context.requestConsent,signal:context.signal,
   preferredProvider:routePolicy?.preferredProvider??null,
   allowAlternate:routePolicy?.allowAlternate??true,
   timing:{remainingMs:context.remainingMs-(end-context.now),firstMs:context.firstMs,
    idleMs:context.idleMs,leaseMs:context.leaseMs}
  });
  // SecurityGate.begin remains authoritative. Only advertise an alternate that
  // fits the same exact cap under this advisory snapshot; owner pins disable it.
  const prepared={mode:"adaptive",request:result.request,payloads:result.payloads};
  if(routePolicy!==undefined){
   const alternate=routePolicy.preferredProvider==="cloudflare"?"groq":"cloudflare";
   prepared.routePolicy={
    preferredProvider:routePolicy.preferredProvider,
    allowAlternate:routePolicy.allowAlternate===true&&snapshot.diagnosticProvider==="auto"&&
     result.meta.eligibleProviders.includes(alternate)
   };
  }
  return prepared;
 };
}
