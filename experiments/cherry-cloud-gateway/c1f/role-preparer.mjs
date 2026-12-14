// C1f optional server-injected role-aware preparer. Not imported by the default Worker.
import {ProtocolError} from "../protocol.mjs";
import {prepareC1cRequest} from "../c1c/prepare-request.mjs";
import {routeRole} from "../c1e/role-router.mjs";

const check=(ok,code="invalid_request")=>{if(!ok)throw new ProtocolError(code);};

// resolveEvidence must be server-side and may return only a descriptor created by
// createValidatedTaskEvidence after validating the actual task payload. This
// callback is never populated from an untrusted client route/provider field.
export function createRoleAwarePreparer({mode="adaptive",resolveEvidence}={}){
 check(mode==="fixed"||mode==="adaptive","invalid_request");
 check(typeof resolveEvidence==="function","invalid_request");
 return async (request,context)=>{
  check(!context?.signal?.aborted,"canceled");
  const evidence=await resolveEvidence(request,context);
  check(!context?.signal?.aborted,"canceled");
  const route=routeRole({request,evidence,nativeAction:null});
  const prepared=await prepareC1cRequest(request,context,mode);
  check(!context?.signal?.aborted,"canceled");
  return {
   mode:prepared.mode,
   request:prepared.request,
   payloads:prepared.payloads,
   routePolicy:{
    preferredProvider:route.providerPreference,
    // Both model lanes can answer the generic C1e tasks; the atomic gate still
    // rechecks consent, capability budget and quota before choosing an alternate.
    allowAlternate:true
   }
  };
 };
}
