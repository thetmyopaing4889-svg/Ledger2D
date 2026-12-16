// C1f.1 offline role-aware quality preparer. Never imported by the default Worker.
import {ProtocolError} from "../protocol.mjs";
import {createQualityBridge} from "../c1c/quality-bridge.mjs";
import {routeRole} from "../c1e/role-router.mjs";

const check=(ok,code="invalid_request")=>{if(!ok)throw new ProtocolError(code);};

// resolveEvidence is server-owned. It may return only a descriptor branded by
// createValidatedTaskEvidence after the actual task payload has been validated.
// The public client cannot choose a provider, route policy, or evidence descriptor.
export function createRoleAwarePreparer(options={}){
 check(options&&typeof options==="object"&&!Array.isArray(options),"invalid_request");
 check(Object.keys(options).every(k=>["minimumCompletionTokens","resolveEvidence","clock","communicationRevision"].includes(k)),"invalid_request");
 const {minimumCompletionTokens,resolveEvidence,clock,communicationRevision="legacy"}=options;
 check(typeof resolveEvidence==="function","invalid_request");
 const prepareQuality=createQualityBridge({minimumCompletionTokens,clock,communicationRevision});
 return async (request,context)=>{
  check(!context?.signal?.aborted,"canceled");
  const evidence=await resolveEvidence(request,context);
  check(!context?.signal?.aborted,"canceled");
  // Only the authenticated v4 adapter supplies this field. Never parse
  // a caller-controlled prefix or JSON text to discover an intent.
  const question=communicationRevision==="v2"?context.knowledgeQuestion:undefined;
  const intent=question===undefined?request:{...request,messages:[{role:"user",content:question}]};
  const route=routeRole({request:intent,evidence:question===undefined?evidence:null,nativeAction:null});
  check(["cloudflare","groq"].includes(route.providerPreference),"invalid_request");
  return prepareQuality(request,{
   ...context,
   routePolicy:{preferredProvider:route.providerPreference,allowAlternate:true}
  });
 };
}
