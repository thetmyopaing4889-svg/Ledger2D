// C1g: explicit v2 normal-chat adapter. No default activation or live inference.
import {ProtocolError,validateRequest} from "../protocol.mjs";
import {createRoleAwarePreparer} from "./role-preparer.mjs";
const check=(ok,code="invalid_request")=>{if(!ok)throw new ProtocolError(code);};

// These are server-owned experimental bounds, not response-length targets or
// client tiers. The existing complex payload provides Gemma thinking / GPT-OSS
// medium. The actual granted maximum is computed from the exact payload/quota.
export function createAutoChatPolicy({resolveEvidence,clock=()=>Date.now(),
 minimumCompletionTokens=2048,maximumCompletionTokens=4096,communicationRevision="legacy"}={}){
 check(Number.isSafeInteger(minimumCompletionTokens)&&Number.isSafeInteger(maximumCompletionTokens)&&
  minimumCompletionTokens>=64&&minimumCompletionTokens<=maximumCompletionTokens&&maximumCompletionTokens<=4096);
 const prepare=createRoleAwarePreparer({minimumCompletionTokens,resolveEvidence,clock,communicationRevision});
 return Object.freeze({
  normalizeRequest(input){
   const keys=["version","requestId","taskId","messages"];
   check(input&&typeof input==="object"&&!Array.isArray(input)&&input.version===2&&
    Object.keys(input).length===keys.length&&keys.every(k=>Object.hasOwn(input,k)));
   // Internal adapter only. Existing v1 events and IDs remain the wire response contract.
   return validateRequest({version:1,requestId:input.requestId,taskId:input.taskId,
    messages:input.messages,effort:"complex",maxTokens:maximumCompletionTokens});
  },
  async prepareRequest(request,context){
   check(!context?.signal?.aborted,"canceled");
   check(context&&typeof context.gate?.admissionSnapshot==="function","state_unavailable");
   // Authenticate before invoking any server-owned evidence resolver. The quality
   // bridge obtains its own current advisory snapshot after evidence resolution.
   const snapshot=await context.gate.admissionSnapshot(context.deviceId,context.credential);
   check(!snapshot.leaseActive,"busy");
   check(!context.signal?.aborted,"canceled");
   check(request.effort==="complex"&&request.maxTokens===maximumCompletionTokens);
   return prepare(request,context);
  }
 });
}
