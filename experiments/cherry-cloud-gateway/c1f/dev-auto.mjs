// C1g guarded Dev preparation: one exact synthetic task, no product data/tools.
import {createAutoChatPolicy} from "./auto-chat.mjs";
import {createValidatedTaskEvidence} from "../c1e/role-router.mjs";

export const SYNTHETIC_TASK_PROMPT="ဒီစာရင်းကို စစ်ပေးပါ။ Synthetic records: A=120, B=80, reported total=210. Calculate actual total and identify the difference. Give a brief result.";
export function resolveSyntheticEvidence(request){
 const messages=request.messages;
 if(messages.length!==1||messages[0].role!=="user"||messages[0].content!==SYNTHETIC_TASK_PROMPT)return null;
 // The entire prompt, including both known synthetic records and expected task,
 // has been matched exactly. No client-supplied descriptor grants task authority.
 return createValidatedTaskEvidence({kind:"validated_records",itemCount:2,
  byteLength:new TextEncoder().encode(SYNTHETIC_TASK_PROMPT).length});
}
// One additional invented knowledge check, enabled only with the Dev communication trial.
export const SYNTHETIC_KNOWLEDGE_PROMPT="ဒီစာရင်းကို စစ်ပေးပါ။ Synthetic: A=pending, B=0. Explain.";
export function resolveCommunicationEvidence(request){
 const existing=resolveSyntheticEvidence(request);
 if(existing)return existing;
 const m=request.messages;
 if(m.length!==1||m[0].role!=="user"||m[0].content!==SYNTHETIC_KNOWLEDGE_PROMPT)return null;
 return createValidatedTaskEvidence({kind:"validated_records",itemCount:2,
  byteLength:new TextEncoder().encode(SYNTHETIC_KNOWLEDGE_PROMPT).length});
}
export function devAutoOptions(env){
 if(env.DEV_GATEWAY_ENABLED!=="true"||env.FREE_ACCOUNTS_CONFIRMED!=="true"||
  env.C1G_AUTO_CHAT_ENABLED!=="true")return {};
 const trial=env.CHERRY_COMMUNICATION_V11_ENABLED==="true";
 const persona=trial&&env.CHERRY_COMMUNICATION_V12_ENABLED==="true";
 return {autoChat:createAutoChatPolicy({resolveEvidence:trial?resolveCommunicationEvidence:resolveSyntheticEvidence,
  communicationRevision:persona?"v1.2":trial?"v1.1":"legacy"}),
  autoTiming:Object.freeze({deadlineMs:110000,firstMs:45000,idleMs:25000})};
}
