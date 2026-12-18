import {agentReportTool,validReportAction,validateReportResult,verifiedAgent} from "./agent-report.mjs";
// Provider-neutral v7 registry and sealed read-only continuation state.
// No server storage, arbitrary code execution, or new native authority.
import {nativeTool,historyTool,validScope,validHistoryAction,validateNativeResult,validateHistoryResult} from "./native.mjs";
import {typedReadToolsV6,typedScopeForTool,validTypedAction,validateTypedResult} from "./typed-read.mjs";
import {compoundTool,validCompoundAction,validateCompoundResult} from "./compound-read.mjs";
import {entryDraftTool,validEntryDraftAction,validateEntryDraftResult} from "./entry-draft.mjs";
import {entryBatchTool,validEntryBatchAction,validateEntryBatchResult} from "./entry-batch.mjs";
import {entryCandidatesTool,entryMutationTool,validCandidateAction,validMutationAction,validateCandidateResult,validateMutationResult} from "./entry-mutation.mjs";
import {directoryProfileTool,validProfileAction,validateProfileResult} from "./directory-profile.mjs";
import {statementTool,validStatementAction,validateStatementResult,verifiedPair} from "./customer-statement.mjs";
const enc=new TextEncoder(),dec=new TextDecoder("utf-8",{fatal:true});
export const MAX_AGENT_TOOLS=12, MAX_AGENT_GRANT=56000, MAX_AGENT_BODY=92000;
const MAX_LIFETIME=10*60*1000, GRANT_LIFETIME=120000;
const bytes=x=>enc.encode(JSON.stringify(x)).length;
const exact=(v,keys)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const validSearch=a=>a&&typeof a==="object"&&!Array.isArray(a)&&Object.keys(a).every(k=>["query","document","line"].includes(k))&&
 typeof a.query==="string"&&!!a.query.trim()&&a.query.length<=240&&
 (a.document==null||(typeof a.document==="string"&&/^[A-Za-z0-9-]{1,80}$/.test(a.document)))&&
 (a.line==null||(a.document&&Number.isInteger(a.line)&&a.line>=1&&a.line<=100000));
export const searchTool={type:"function",function:{name:"search_cherry",description:"Search the private Build 2205 Cherry app documentation with Burmese or English topic. Optional exact document ID and line to read more.",parameters:{type:"object",properties:{query:{type:"string"},document:{type:"string"},line:{type:"integer"}},required:["query"],additionalProperties:false}}};
const discovery={type:"function",function:{name:"list_cherry_tools",description:"Optional: inspect the current approved tool catalogue and available read capabilities. You can call known tools directly without this step.",parameters:{type:"object",properties:{},required:[],additionalProperties:false}}};
const tools=Object.freeze([searchTool,nativeTool,historyTool,...typedReadToolsV6,discovery]);
const byName=new Map(tools.map(t=>[t.function.name,t]));
export function registry(allowHistory=true,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false){
 return [...tools.filter(t=>allowHistory||t!==historyTool),...(compound?[compoundTool]:[]),...(draft?[entryDraftTool]:[]),...(batch?[entryBatchTool]:[]),...(mutation?[entryCandidatesTool,entryMutationTool]:[]),...(profile?[directoryProfileTool]:[]),...(statement?[statementTool]:[]),...(report?[agentReportTool]:[])];
}
export function catalogue(allowHistory,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false){
 return registry(allowHistory,compound,draft,batch,mutation,profile,statement,report).map(t=>({name:t.function.name,description:t.function.description,access:t===discovery?"catalogue":t===searchTool?"knowledge_read":t===compoundTool?"compound_read":(t===entryDraftTool||t===entryBatchTool||t===entryMutationTool||t===directoryProfileTool)?"native_draft":"native_read"}));
}
export function parseAction(name,a,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false){
 if(name==="read_agent_report")return report&&validReportAction(a)?{scope:"agent_report"}:null;
 if(name==="read_customer_statement")return statement&&validStatementAction(a)?{scope:"customer_statement"}:null;
 if(name==="prepare_directory_profile")return profile&&validProfileAction(a)?{scope:"directory_profile"}:null;
 if(name==="read_entry_candidates")return mutation&&validCandidateAction(a)?{scope:"entry_candidates"}:null;
 if(name==="prepare_entry_mutation")return mutation&&validMutationAction(a)?{scope:"entry_mutation"}:null;
 if(name==="prepare_entry_batch")return batch&&validEntryBatchAction(a)?{scope:"entry_batch"}:null;
 if(name==="prepare_entry_draft")return draft&&validEntryDraftAction(a)?{scope:"entry_draft"}:null;
 if(name==="run_cherry_compound")return compound&&validCompoundAction(a)?{scope:"compound_read"}:null;
 if(!byName.has(name))return null;
 if(name==="search_cherry")return validSearch(a)?{scope:"knowledge"}:null;
 if(name==="list_cherry_tools")return exact(a,[])?{scope:"catalogue"}:null;
 if(name==="read_directory_count")return exact(a,["scope"])&&validScope(a.scope)?{scope:a.scope}:null;
 if(name==="search_chat_history")return validHistoryAction(a)?{scope:"history"}:null;
 const scope=typedScopeForTool(name);
 return scope&&validTypedAction(scope,a)?{scope}:null;
}
export const isNativeScope=s=>s!=="knowledge"&&s!=="catalogue";
export function remainingHistory(continuity,steps){
 return Math.max(0,continuity.historyBytes-steps.filter(s=>s.scope==="history").reduce((n,s)=>n+bytes(s.result),0));
}
export function validateAgentResult(result,entry,continuity,steps,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false){
 if(entry.scope==="agent_report")return report&&verifiedAgent(steps,entry.action)?validateReportResult(result,entry.action):null;
 if(entry.scope==="customer_statement")return statement&&verifiedPair(steps,entry.action)?validateStatementResult(result,entry.action):null;
 if(entry.scope==="directory_profile")return profile?validateProfileResult(result,entry.action):null;
 if(entry.scope==="entry_candidates")return mutation?validateCandidateResult(result,entry.action):null;
 if(entry.scope==="entry_mutation")return mutation?validateMutationResult(result,entry.action):null;
 if(entry.scope==="entry_batch")return batch?validateEntryBatchResult(result,entry.action):null;
 if(entry.scope==="entry_draft")return draft?validateEntryDraftResult(result,entry.action):null;
 if(entry.scope==="compound_read")return compound?validateCompoundResult(result,entry.action):null;
 const c={...continuity,historyBytes:remainingHistory(continuity,steps)};
 if(entry.scope==="history")return validateHistoryResult(result,entry.action,c,6);
 return validScope(entry.scope)?validateNativeResult(result,entry.scope):validateTypedResult(result,entry.scope,entry.action);
}
const stable=a=>a===null||typeof a!=="object"?JSON.stringify(a):Array.isArray(a)?"["+a.map(stable).join(",")+"]":"{"+Object.keys(a).sort().map(k=>JSON.stringify(k)+":"+stable(a[k])).join(",")+"}";
const signature=e=>e.call.function.name+":"+stable(e.scope==="knowledge"?{query:e.action.query.normalize("NFKC").trim().toLowerCase().replace(/\s+/g," "),document:e.action.document??null,line:e.action.line??null}:e.action);
export function validAgentEntry(e,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false){
 const call=e?.call;
 if(!call||typeof call.id!=="string"||!/^[A-Za-z0-9_-]{1,160}$/.test(call.id)||call.type!=="function"||typeof call.function?.arguments!=="string")return false;
 const descriptor=parseAction(call.function.name,e.action,compound,draft,batch,mutation,profile,statement,report);
 try{return !!descriptor&&descriptor.scope===e.scope&&stable(JSON.parse(call.function.arguments))===stable(e.action)}catch{return false}
}
export function canAdd(steps,entry,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false){
 return steps.length<MAX_AGENT_TOOLS&&validAgentEntry(entry,compound,draft,batch,mutation,profile,statement,report)&&
  (entry.scope!=="agent_report"||verifiedAgent(steps,entry.action))&&
  (entry.scope!=="customer_statement"||verifiedPair(steps,entry.action))&&!steps.some(x=>x.call.id===entry.call.id||signature(x)===signature(entry));
}
const b64=v=>btoa(String.fromCharCode(...new Uint8Array(v))).replace(/\+/g,"-").replace(/\//g,"_").replace(/=+$/,"");
const un64=s=>Uint8Array.from(atob(s.replace(/-/g,"+").replace(/_/g,"/")),x=>x.charCodeAt(0));
const key=async secret=>crypto.subtle.importKey("raw",await crypto.subtle.digest("SHA-256",enc.encode("cherry-agent-continuation-v7:"+secret)),{name:"AES-GCM"},false,["encrypt","decrypt"]);
const aad=enc.encode("cherry-agent-continuation-v7");
export async function sealAgentGrant(secret,state,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false){
 const now=Date.now();
 if(!canAdd(state.steps,state.pending,compound,draft,batch,mutation,profile,statement,report)||now>state.startedAt+MAX_LIFETIME)throw Error("invalid_agent_state");
 const plain=enc.encode(JSON.stringify({...state,expires:Math.min(now+GRANT_LIFETIME,state.startedAt+MAX_LIFETIME)}));
 if(plain.length>41000)throw Error("agent_transport_limit");
 const nonce=crypto.getRandomValues(new Uint8Array(12));
 const cipher=await crypto.subtle.encrypt({name:"AES-GCM",iv:nonce,additionalData:aad},await key(secret),plain);
 const grant=b64(nonce)+"."+b64(cipher);
 if(grant.length>MAX_AGENT_GRANT)throw Error("agent_transport_limit");
 return grant;
}
export async function openAgentGrant(secret,grant,digest,continuity,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false){
 try{
  if(typeof grant!=="string"||grant.length>MAX_AGENT_GRANT||!/^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(grant))return null;
  const [nonce,cipher]=grant.split(".").map(un64);
  if(nonce.length!==12)return null;
  const s=JSON.parse(dec.decode(await crypto.subtle.decrypt({name:"AES-GCM",iv:nonce,additionalData:aad},await key(secret),cipher)));
  const now=Date.now();
  if(s.digest!==digest||!Number.isSafeInteger(s.startedAt)||!Number.isSafeInteger(s.expires)||s.startedAt>now||s.expires<now||s.expires>s.startedAt+MAX_LIFETIME||
   !["cloudflare","groq"].includes(s.provider)||typeof s.switched!=="boolean"||!Array.isArray(s.steps)||s.steps.length>=MAX_AGENT_TOOLS||!canAdd(s.steps,s.pending,compound,draft,batch,mutation,profile,statement,report)||!isNativeScope(s.pending.scope))return null;
  const prior=[];
  for(const e of s.steps){
   if(!canAdd(prior,e,compound,draft,batch,mutation,profile,statement,report)|| (isNativeScope(e.scope)?!validateAgentResult(e.result,e,continuity,prior,compound,draft,batch,mutation,profile,statement,report):Object.hasOwn(e,"result")))return null;
   prior.push(e);
  }
  if(s.pending.scope==="history"&&remainingHistory(continuity,prior)<160)return null;
  return s;
 }catch{return null;}
}
