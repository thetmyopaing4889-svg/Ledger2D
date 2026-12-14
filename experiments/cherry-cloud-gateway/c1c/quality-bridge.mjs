// Explicit offline/server-injected bridge only. The default Worker does not enable it.
import {ProtocolError,validateRequest} from "../protocol.mjs";
import {planQualityEnvelope} from "./quality-envelope.mjs";
const check=(ok,code)=>{if(!ok)throw new ProtocolError(code);};

export function createQualityBridge({minimumCompletionTokens,clock=()=>Date.now()}={}){
 check(Number.isSafeInteger(minimumCompletionTokens)&&minimumCompletionTokens>=64&&minimumCompletionTokens<=8192,"invalid_request");
 check(typeof clock==="function","invalid_request");
 return async (input,context)=>{
  const request=validateRequest(input);
  check(request.maxTokens>=minimumCompletionTokens,"quality_ceiling_too_low");
  check(context&&typeof context.gate?.admissionSnapshot==="function","state_unavailable");
  check(!context.signal?.aborted,"canceled");
  const start=clock();
  check(Number.isSafeInteger(start)&&Number.isSafeInteger(context.now)&&start>=context.now&&
   Number.isSafeInteger(context.remainingMs),"deadline_too_short");
  const snapshot=await context.gate.admissionSnapshot(context.deviceId,context.credential);
  check(!context.signal?.aborted,"canceled");
  const end=clock();
  check(Number.isSafeInteger(end)&&end>=start,"deadline_too_short");
  const result=planQualityEnvelope(request,snapshot,{
   minimumCompletionTokens,requestConsent:context.requestConsent,signal:context.signal,
   timing:{remainingMs:context.remainingMs-(end-context.now),firstMs:context.firstMs,
    idleMs:context.idleMs,leaseMs:context.leaseMs}
  });
  // The existing handler checks the complete prepared contract and then atomically
  // rechecks admission. No additional authority, provider preference or state mutation.
  return {mode:"adaptive",request:result.request,payloads:result.payloads};
 };
}
