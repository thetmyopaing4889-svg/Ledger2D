// C1g guarded Dev preparation: one exact synthetic task, no product data/tools.
import {createAgent} from "./agent.mjs";
import {contextualKnowledgeRequest} from "./contextual-knowledge.mjs";
import {reviewedKnowledgeRequest} from "./reviewed-knowledge.mjs";
import {createAutoChatPolicy} from "./auto-chat.mjs";
import {createValidatedTaskEvidence} from "../c1e/role-router.mjs";
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT} from "./task-fixtures.mjs";
export {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT} from "./task-fixtures.mjs";

export function resolveSyntheticEvidence(request){
 const messages=request.messages;
 if(messages.length!==1||messages[0].role!=="user"||messages[0].content!==SYNTHETIC_TASK_PROMPT)return null;
 return createValidatedTaskEvidence({kind:"validated_records",itemCount:2,
  byteLength:new TextEncoder().encode(SYNTHETIC_TASK_PROMPT).length});
}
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
 const v2=persona&&env.CHERRY_COMMUNICATION_V2_ENABLED==="true";
 const pilot=v2&&env.CHERRY_CONTEXTUAL_KNOWLEDGE_ENABLED==="true"&&env.CHERRY_AGENT_PILOT_ENABLED==="true";
 return {...(pilot?{agentPilot:createAgent()}:{}),autoChat:createAutoChatPolicy({resolveEvidence:trial?resolveCommunicationEvidence:resolveSyntheticEvidence,
  communicationRevision:v2?"v2":persona?"v1.2":trial?"v1.1":"legacy"}),
  ...(persona&&env.CHERRY_REVIEWED_KNOWLEDGE_ENABLED==="true"?{knowledgeChat:reviewedKnowledgeRequest}:{}),
  ...(persona&&env.CHERRY_CONTEXTUAL_KNOWLEDGE_ENABLED==="true"?{contextualKnowledgeChat:v2?(input,signal)=>contextualKnowledgeRequest(input,signal,true):contextualKnowledgeRequest}:{}),
  autoTiming:Object.freeze({deadlineMs:110000,firstMs:45000,idleMs:25000})};
}
