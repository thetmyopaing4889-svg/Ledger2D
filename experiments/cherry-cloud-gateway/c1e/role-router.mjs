// C1e offline-only direct role router. Never imported by the default Worker.
// It classifies intent only; it does not dispatch, reserve quota, access data, or run tools.
import {validateRequest,ProtocolError} from "../protocol.mjs";

const fail=code=>{throw new ProtocolError(code);};
const check=(ok,code="invalid_request")=>{if(!ok)fail(code);};
const plain=v=>v!==null&&typeof v==="object"&&!Array.isArray(v);
const exact=(v,keys)=>plain(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const EVIDENCE_KINDS=Object.freeze(["structured_payload","attached_file","validated_records"]);
const NATIVE_KINDS=Object.freeze(["exact_lookup","arithmetic","deterministic_compare","validated_action"]);
const taskEvidenceBrand=new WeakSet();
const nativeActionBrand=new WeakSet();

function normalize(s){return s.normalize("NFC").toLowerCase().replace(/[\u200b\ufeff]/gu,"").replace(/\s+/gu," ").trim();}

// Server-only constructor. Call only after the server has validated the actual
// attached/structured payload and confirmed the user explicitly requested work.
// The returned in-memory brand cannot be recreated by deserializing client JSON.
export function createValidatedTaskEvidence(input){
 check(exact(input,["kind","itemCount","byteLength"]),"invalid_task_evidence");
 check(EVIDENCE_KINDS.includes(input.kind),"invalid_task_evidence");
 check(Number.isSafeInteger(input.itemCount)&&input.itemCount>=1&&input.itemCount<=1000,"invalid_task_evidence");
 check(Number.isSafeInteger(input.byteLength)&&input.byteLength>=1&&input.byteLength<=1_000_000,"invalid_task_evidence");
 const evidence=Object.freeze({kind:input.kind,itemCount:input.itemCount,byteLength:input.byteLength});
 taskEvidenceBrand.add(evidence);
 return evidence;
}

// Server-only constructor. The caller must resolve handlerId against the actual
// server-side registry; no client-provided boolean or handler name grants authority.
export function createRegisteredNativeAction(input,registeredHandlers){
 check(exact(input,["kind","handlerId"])&&NATIVE_KINDS.includes(input.kind)&&
   typeof input.handlerId==="string"&&/^[a-z][a-z0-9_-]{1,63}$/.test(input.handlerId),"invalid_native_action");
 check(registeredHandlers instanceof Set&&registeredHandlers.has(input.handlerId),"native_handler_unavailable");
 const action=Object.freeze({kind:input.kind,handlerId:input.handlerId});
 nativeActionBrand.add(action);
 return action;
}

const howToQuestion=/(?:ဘယ်လိုလုပ်(?:ရ|တာ)?|ဘယ်လိုစစ်(?:ရ|တာ)?|ဆိုတာဘာလဲ|မင်းဘယ်လိုထင်|တိုင်ပင်|အကြံ(?:ပေး)?|what is|how do i|how to|should i|advice)/u;
const explanationRequested=/(?:ရှင်းပြ(?:ပါ|ပေး)?|အကြောင်းရင်း|ဘာကြောင့်|ဘာကြောင့်|interpret|explain|why)/u;
const taskPatterns=Object.freeze([
 {kind:"data_compare",pattern:/(?:တိုက်စစ်(?:ပေး(?:ပါ)?|ပါ)(?=$|[\s၊။,.!?]|ပြီး)|နှိုင်းယှဉ်(?:ပေး(?:ပါ)?|ပါ)(?=$|[\s၊။,.!?]|ပြီး)|ထပ်နေ.{0,24}(?:ရှာ|ဖယ်ထုတ်)(?:ပေး(?:ပါ)?|ပါ)(?=$|[\s၊။,.!?])|duplicate.{0,24}(?:find|remove|extract)|\bcompare\b|\bdiff\b)/u},
 {kind:"data_transform",pattern:/(?:ပြောင်း(?:ပေး(?:ပါ)?|ပါ)(?=$|[\s၊။,.!?])|ခွဲထုတ်(?:ပေး(?:ပါ)?|ပါ)(?=$|[\s၊။,.!?])|စီစဉ်(?:ပေး(?:ပါ)?|ပါ)(?=$|[\s၊။,.!?])|ဖော်မတ်(?:ပြောင်း)?|\bconvert\b|\btransform\b|\bextract\b|\bsort\b)/u},
 {kind:"structured_multistep",pattern:/(?:အဆင့်ဆင့်လုပ်|အဆင့်ဆင့်လုပ်|ပြီးအောင်လုပ်|step[ -]by[ -]step)/u},
 {kind:"record_check",pattern:/(?:စစ်(?:ဆေး)?(?:ပေး(?:ပါ)?|ပါ)(?=$|[\s၊။,.!?]|ပြီး)|စစ်ပြီး(?=$|[\s၊။,.!?])|\baudit\b|\bvalidate\b|\bverify\b|\bcheck\b)/u}
]);

function classifyExplicitTask(query){
 const q=normalize(query);
 const matches=taskPatterns.filter(x=>x.pattern.test(q));
 const specific=matches.filter(x=>x.kind!=="record_check");
 // A specific compare/transform intent may also contain the generic Burmese
 // "စစ်ပေး" verb; prefer the one specific action, but abstain on two distinct ones.
 if(specific.length>1)return null;
 if(specific.length===0&&matches.length!==1)return null;
 const action=specific[0]??matches[0];
 // An explanatory/advice question without an explicit work verb stays conversational.
 // An explicit work verb plus an explanation request is a task with an optional explanation.
 const explicitBurmeseCommand=/(?:ပေး(?:ပါ)?|ပါ)(?=$|[\s၊။,.!?]|ပြီး)/u.test(q);
 const explicitEnglishCommand=/(?:\bplease\s+(?:check|verify|audit|validate|compare|convert|transform|extract|sort)\b|\bfor me\b)/u.test(q);
 if(howToQuestion.test(q)&&!explicitBurmeseCommand&&!explicitEnglishCommand)return null;
 const object=/(?:စာရင်း|ဒေတာ|အချက်အလက်|မှတ်တမ်း|ဇယား|ဖိုင်|file|data|record|table|csv|json|rows?|duplicate)/u.test(q);
 return object?{kind:action.kind,explanation:explanationRequested.test(q)}:null;
}

/**
 * Route one validated request.
 * - No task evidence or no explicit action+object: Gemma conversational lane.
 * - A server-branded, validated task payload plus explicit work intent: direct Groq lane.
 * - A server-branded action backed by a registered native handler: native lane.
 *
 * Provider admission remains SecurityGate.begin's responsibility. The returned
 * preference is advisory and is not proof of provider eligibility or execution.
 */
export function routeRole(input){
 check(exact(input,["request","evidence","nativeAction"]),"invalid_request");
 const request=validateRequest(input.request);
 const query=request.messages.at(-1).content;
 const evidence=input.evidence??null,nativeAction=input.nativeAction??null;
 check(!(evidence&&nativeAction),"ambiguous_route_metadata");
 if(evidence!==null)check(taskEvidenceBrand.has(evidence),"untrusted_task_evidence");
 if(nativeAction!==null)check(nativeActionBrand.has(nativeAction),"untrusted_native_action");

 if(nativeAction){
  return Object.freeze({
   lane:"native",providerPreference:null,reason:"registered_native_handler",
   taskId:request.taskId,taskKind:nativeAction.kind,handlerId:nativeAction.handlerId,
   resultMode:"direct_result",gemmaFollowUp:"none",minimumModelCalls:0,maximumModelCalls:0,
   executionStatus:"not_executed_by_router",admissionAuthority:"registered_native_handler"
  });
 }

 const intent=classifyExplicitTask(query);
 if(intent&&evidence){
  return Object.freeze({
   lane:"task",providerPreference:"groq",reason:"explicit_task_with_validated_evidence",
   taskId:request.taskId,taskKind:intent.kind,evidenceKind:evidence.kind,
   evidenceItemCount:evidence.itemCount,evidenceBytes:evidence.byteLength,
   resultMode:intent.explanation?"task_result_with_optional_explanation":"direct_result",
   gemmaFollowUp:intent.explanation?"optional_only_after_success":"none",
   minimumModelCalls:1,maximumModelCalls:intent.explanation?2:1,
   executionStatus:"not_dispatched_by_router",admissionAuthority:"SecurityGate.begin"
  });
 }
 if(intent&&!evidence){
  return Object.freeze({
   lane:"conversation",providerPreference:"cloudflare",reason:"task_evidence_missing",
   taskId:request.taskId,taskKind:intent.kind,resultMode:"assistant_text",
   gemmaFollowUp:"none",minimumModelCalls:1,maximumModelCalls:1,clarification:"request_required_evidence",
   executionStatus:"not_executed_by_router",admissionAuthority:"SecurityGate.begin"
  });
 }
 return Object.freeze({
  lane:"conversation",providerPreference:"cloudflare",
  reason:evidence?"no_unambiguous_explicit_task_intent":"conversation_default",
  taskId:request.taskId,taskKind:null,resultMode:"assistant_text",
  gemmaFollowUp:"none",minimumModelCalls:1,maximumModelCalls:1,
  executionStatus:"not_executed_by_router",admissionAuthority:"SecurityGate.begin"
 });
}
