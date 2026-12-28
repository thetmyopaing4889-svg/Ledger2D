import {resumeMatches,resumeResultMatches} from "./page-resume.mjs";
import {researchPageMatches} from "./research-detail.mjs";
import {warningPageMatches} from "./quick-review-detail.mjs";
import {validDiscovery,loadedTool,nativeArgs} from "./deferred-tools.mjs";
import {agentDrawPageMatches} from "./agent-draw-report.mjs";
import {commissionPageMatches} from "./commission-detail.mjs";
import {ruleTool,validRuleAction,validateRuleResult} from "./session-rule.mjs";
import {payoutTool,validPayoutAction,validatePayoutResult} from "./payout-change.mjs";
import {currentMatches} from "./read-outcome.mjs";
import {commissionTool,commissionToolV32,commissionToolV33,bulkCommission,validCommissionAction,validateCommissionResult} from "./commission-change.mjs";
import {agentHistoryPageMatches} from "./agent-entry-history.mjs";
import {drawOverviewPageMatches} from "./draw-overview.mjs";
import {periodPageMatches} from "./period-breakdown.mjs";
import {settlementScopes,settlementTools,settlementToolsV36,settlementToolsV41,validSettlementAction,settlementEvidence,validateSettlementPreview} from "./settlement-preview.mjs";
import {voucherTool,voucherToolV39,validVoucherAction,voucherEvidence,validateVoucherResult} from "./voucher-preview.mjs";
import {dashboardTool,dashboardToolV21,dashboardToolV22,dashboardToolV23,dashboardToolV25,dashboardToolV28,dashboardToolV29,dashboardToolV30,dashboardToolV37,dashboardToolV40,dashboardToolV42,dashboardToolV43,dashboardToolV45,dashboardToolV46,dashboardToolV47,dashboardToolV48,dashboardToolV49,dashboardToolV50,dashboardToolV51,dashboardToolV52,dashboardToolV54,dashboardToolV55,dashboardToolV27,dashboardToolV26,validDashboardAction,verifiedDashboard,validateDashboardResult} from "./dashboard-read.mjs";
import {agentReportTool,validReportAction,validateReportResult,verifiedAgent} from "./agent-report.mjs";
// Provider-neutral v7 registry and sealed read-only continuation state.
// No server storage, arbitrary code execution, or new native authority.
import {nativeTool,historyTool,validScope,validHistoryAction,validateNativeResult,validateHistoryResult} from "./native.mjs";
import {calendarTool,validCalendarAction,typedReadToolsV6,typedScopeForTool,validTypedAction,validateTypedResult} from "./typed-read.mjs";
import {compoundTool,validCompoundAction,validateCompoundResult} from "./compound-read.mjs";
import {entryDraftTool,validEntryDraftAction,validateEntryDraftResult} from "./entry-draft.mjs";
import {entryBatchTool,validEntryBatchAction,validateEntryBatchResult} from "./entry-batch.mjs";
import {entryCandidatesTool,entryCandidatesToolV18,entryCandidatesToolV38,entryCandidatesToolV39,verifiedCandidatePage,candidatePageMatches,entryMutationTool,validCandidateAction,validMutationAction,validateCandidateResult,validateMutationResult} from "./entry-mutation.mjs";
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
export function registry(allowHistory=true,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false,reviewed=false,voucher=false,settlement=false,quick=false,inventory=false,period=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false,commission=false,forward=false,payout=false,rules=false){
 return [...tools.filter(t=>allowHistory||t!==historyTool),...(compound?[compoundTool]:[]),...(draft?[entryDraftTool]:[]),...(batch?[entryBatchTool]:[]),...(mutation?[reviewed==="latest"?entryCandidatesToolV39:reviewed==="recorded"?entryCandidatesToolV38:reviewed?entryCandidatesToolV18:entryCandidatesTool,entryMutationTool]:[]),...(profile?[directoryProfileTool]:[]),...(statement?[statementTool]:[]),...(report?[agentReportTool]:[]),...(reviewed?[inventory==="smartImport"?dashboardToolV55:inventory==="extendedViews"?dashboardToolV54:inventory==="successDetail"?dashboardToolV52:inventory==="researchDetail"?dashboardToolV51:inventory==="historyStats"?dashboardToolV50:inventory==="homeGrid"?dashboardToolV49:inventory==="digitView"?dashboardToolV48:inventory==="quickPlan"?dashboardToolV47:inventory==="quickDetail"?dashboardToolV46:inventory==="customerReport"?dashboardToolV45:inventory==="drawReport"?dashboardToolV43:inventory==="commissionDetail"?dashboardToolV42:inventory==="history"?dashboardToolV40:period==="year"?dashboardToolV37:handoff?dashboardToolV30:details?dashboardToolV29:analytics?dashboardToolV28:settings?dashboardToolV27:overview?dashboardToolV26:operations?dashboardToolV25:period?dashboardToolV23:inventory?dashboardToolV22:quick?dashboardToolV21:dashboardTool]:[]),...(voucher?[voucher==="snapshot"?voucherToolV39:voucherTool]:[]),...(settlement?(settlement==="optional"?settlementToolsV41:settlement==="proposal"?settlementToolsV36:settlementTools):[]),...(operations?[calendarTool]:[]),...(commission?[forward==="bulk"?commissionToolV33:forward?commissionToolV32:commissionTool]:[]),...(payout?[payoutTool]:[]),...(rules?[ruleTool]:[])];
}
export function catalogue(allowHistory,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false,reviewed=false,voucher=false,settlement=false,quick=false,inventory=false,period=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false,commission=false,forward=false,payout=false,rules=false){
 return registry(allowHistory,compound,draft,batch,mutation,profile,statement,report,reviewed,voucher,settlement,quick,inventory,period,operations,overview,settings,analytics,details,handoff,commission,forward,payout,rules).map(t=>({name:t.function.name,description:t.function.description,access:t===discovery?"catalogue":t===searchTool?"knowledge_read":t===compoundTool?"compound_read":(t===entryDraftTool||t===entryBatchTool||t===entryMutationTool||t===directoryProfileTool||(t===voucherTool||t===voucherToolV39)||(settlementTools.includes(t)||settlementToolsV36.includes(t)||settlementToolsV41.includes(t))||(t===commissionTool||t===commissionToolV32||t===commissionToolV33||t===payoutTool||t===ruleTool))?"native_draft":"native_read"}));
}
export function parseAction(name,a,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false,reviewed=false,voucher=false,settlement=false,quick=false,inventory=false,period=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false,commission=false,forward=false,payout=false,rules=false,deferred=false){
 if(name==="prepare_session_rule_change")return rules&&validRuleAction(a)?{scope:"session_rule_change"}:null;
 if(name==="prepare_payout_change")return payout&&validPayoutAction(a)?{scope:"payout_change"}:null;
 if(name==="prepare_commission_change")return commission&&validCommissionAction(a,forward)?{scope:"commission_change"}:null;
 if(name==="read_draw_calendar")return operations&&validCalendarAction(a)?{scope:"draw_calendar"}:null;
 const i=settlementTools.findIndex(t=>t.function.name===name);
 if(i>=0)return settlement&&validSettlementAction(settlementScopes[i],a,settlement==="optional"?"optional":settlement==="proposal")?{scope:settlementScopes[i]}:null;
 if(name==="prepare_voucher")return voucher&&validVoucherAction(a,voucher==="snapshot")?{scope:"voucher_preview"}:null;
 if(name==="read_dashboard_detail")return reviewed&&validDashboardAction(a,quick,inventory,period,operations,overview,settings,analytics,details,handoff,commission,forward)?{scope:"dashboard_detail"}:null;
 if(name==="read_agent_report")return report&&validReportAction(a)?{scope:"agent_report"}:null;
 if(name==="read_customer_statement")return statement&&validStatementAction(a)?{scope:"customer_statement"}:null;
 if(name==="prepare_directory_profile")return profile&&validProfileAction(a)?{scope:"directory_profile"}:null;
 if(name==="read_entry_candidates")return mutation&&validCandidateAction(a,reviewed)?{scope:"entry_candidates"}:null;
 if(name==="prepare_entry_mutation")return mutation&&validMutationAction(a)?{scope:"entry_mutation"}:null;
 if(name==="prepare_entry_batch")return batch&&validEntryBatchAction(a)?{scope:"entry_batch"}:null;
 if(name==="prepare_entry_draft")return draft&&validEntryDraftAction(a)?{scope:"entry_draft"}:null;
 if(name==="run_cherry_compound")return compound&&validCompoundAction(a)?{scope:"compound_read"}:null;
 if(!byName.has(name))return null;
 if(name==="search_cherry")return validSearch(a)?{scope:"knowledge"}:null;
 if(name==="list_cherry_tools")return (deferred?validDiscovery(a,inventory==="smartImport"):exact(a,[]))?{scope:"catalogue"}:null;
 if(name==="read_directory_count")return exact(a,["scope"])&&validScope(a.scope)?{scope:a.scope}:null;
 if(name==="search_chat_history")return validHistoryAction(a)?{scope:"history"}:null;
 const scope=typedScopeForTool(name);
 return scope&&validTypedAction(scope,a)?{scope}:null;
}
export const isNativeScope=s=>s!=="knowledge"&&s!=="catalogue";
export function remainingHistory(continuity,steps){
 return Math.max(0,continuity.historyBytes-steps.filter(s=>s.scope==="history").reduce((n,s)=>n+bytes(s.result),0));
}
export function validateAgentResult(result,entry,continuity,steps,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false,reviewed=false,voucher=false,settlement=false,quick=false,inventory=false,period=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false,commission=false,forward=false,payout=false,rules=false,pageResume=null){
 if(pageResume){
  if(!reviewed||!resumeMatches(pageResume,entry))return null;
  const checked=validateDashboardResult(result,entry.action,quick,inventory,period,operations,overview,settings,analytics,details,handoff,commission,forward);
  return checked&&resumeResultMatches(pageResume,checked)?checked:null;
 }
 if(entry.scope==="session_rule_change")return rules&&verifiedRule(steps,entry.action)?validateRuleResult(result,entry.action):null;
 if(entry.scope==="payout_change")return payout&&verifiedAgent(steps,entry.action)?validatePayoutResult(result,entry.action):null;
 if(entry.scope==="commission_change")return commission&&verifiedCommissionPair(steps,entry.action)?validateCommissionResult(result,entry.action,forward):null;
 if(entry.scope==="draw_calendar")return operations?validateTypedResult(result,entry.scope,entry.action):null;
 if(settlementScopes.includes(entry.scope))return settlement?validateSettlementPreview(result,entry.scope,entry.action,steps,settlement==="optional"?"optional":settlement==="proposal"):null;
 if(entry.scope==="voucher_preview")return voucher?validateVoucherResult(result,entry.action,steps,voucher==="snapshot"):null;
 if(entry.scope==="dashboard_detail"){ const checked=reviewed&&verifiedDashboard(steps,entry.action)?validateDashboardResult(result,entry.action,quick,inventory,period,operations,overview,settings,analytics,details,handoff,commission,forward):null;return checked&&periodPageMatches(steps,entry.action,checked)&&drawOverviewPageMatches(steps,entry.action,checked)&&agentHistoryPageMatches(steps,entry.action,checked)&&commissionPageMatches(steps,entry.action,checked)&&agentDrawPageMatches(steps,entry.action,checked)&&warningPageMatches(steps,entry.action,checked)&&researchPageMatches(steps,entry.action,checked)?checked:null; }
 if(entry.scope==="agent_report")return report&&verifiedAgent(steps,entry.action)?validateReportResult(result,entry.action):null;
 if(entry.scope==="customer_statement")return statement&&verifiedPair(steps,entry.action)?validateStatementResult(result,entry.action):null;
 if(entry.scope==="directory_profile")return profile?validateProfileResult(result,entry.action):null;
 if(entry.scope==="entry_candidates"){const checked=mutation?validateCandidateResult(result,entry.action,reviewed):null;return checked&&(!["recorded","latest"].includes(reviewed)||candidatePageMatches(steps,entry.action,checked))?checked:null;}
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
export function validAgentEntry(e,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false,reviewed=false,voucher=false,settlement=false,quick=false,inventory=false,period=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false,commission=false,forward=false,payout=false,rules=false,deferred=false){
 const call=e?.call;
 if(!call||typeof call.id!=="string"||!/^[A-Za-z0-9_-]{1,160}$/.test(call.id)||call.type!=="function"||typeof call.function?.arguments!=="string")return false;
 const descriptor=parseAction(call.function.name,e.action,compound,draft,batch,mutation,profile,statement,report,reviewed,voucher,settlement,quick,inventory,period,operations,overview,settings,analytics,details,handoff,commission,forward,payout,rules,deferred);
 try{return !!descriptor&&descriptor.scope===e.scope&&stable(nativeArgs(call.function.name,JSON.parse(call.function.arguments),inventory==="smartImport"))===stable(e.action)}catch{return false}
}
const verifiedCommissionPair=(steps,a)=>bulkCommission(a)?verifiedAgent(steps,a):verifiedPair(currentMatches(steps),a)&&currentMatches(steps).some(({result:r})=>r.kind==="customer"&&r.matches[0].id===a.customerId&&r.matches[0].agentId===a.agentId);
const verifiedRule=(steps,a)=>Object.hasOwn(a,"customerId")?verifiedCommissionPair(steps,a):verifiedAgent(steps,a);
function verifiedProfileTarget(steps,a){
 if(a.operation==="create")return a.kind==="agent"||verifiedAgent(steps,a);
 return currentMatches(steps).some(({result:r})=>r.kind===a.kind&&r.matches[0].id===a.targetId&&
  (a.kind==="agent"||r.matches[0].agentId===a.agentId));
}
const isHandoff=e=>e?.scope==="dashboard_detail"&&["SCREEN_HANDOFF","SMART_IMPORT"].includes(e.action?.view);
const isDraft=e=>["entry_draft","entry_batch","entry_mutation","directory_profile","voucher_preview","commission_change","payout_change","session_rule_change",...settlementScopes].includes(e?.scope);
export function canAdd(steps,entry,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false,reviewed=false,voucher=false,settlement=false,quick=false,inventory=false,period=false,intent=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false,commission=false,forward=false,payout=false,rules=false,deferred=false,pageResume=null){
 if(pageResume)return steps.length===0&&resumeMatches(pageResume,entry)&&validAgentEntry(entry,compound,draft,batch,mutation,profile,statement,report,reviewed,voucher,settlement,quick,inventory,period,operations,overview,settings,analytics,details,handoff,commission,forward,payout,rules,deferred);
 return steps.length<MAX_AGENT_TOOLS&&validAgentEntry(entry,compound,draft,batch,mutation,profile,statement,report,reviewed,voucher,settlement,quick,inventory,period,operations,overview,settings,analytics,details,handoff,commission,forward,payout,rules,deferred)&&
  (!deferred||loadedTool(steps,entry.call.function.name,inventory==="smartImport"))&&
  (inventory!=="smartImport"||entry.scope!=="directory_profile"||verifiedProfileTarget(steps,entry.action))&&
  (entry.scope!=="commission_change"||verifiedCommissionPair(steps,entry.action)&&!steps.some(isDraft))&&
  (entry.scope!=="payout_change"||verifiedAgent(steps,entry.action)&&!steps.some(isDraft))&&
  (entry.scope!=="session_rule_change"||verifiedRule(steps,entry.action)&&!steps.some(isDraft))&&
  (!isDraft(entry)||!steps.some(e=>["commission_change","payout_change","session_rule_change"].includes(e.scope)))&&
  (!isHandoff(entry)||!steps.some(e=>isHandoff(e)||isDraft(e)))&&
  (!isDraft(entry)||!steps.some(isHandoff))&&
  (entry.scope!=="agent_report"||verifiedAgent(steps,entry.action))&&
  (entry.scope!=="dashboard_detail"||verifiedDashboard(steps,entry.action))&&
  (entry.scope!=="entry_candidates"||!["recorded","latest"].includes(reviewed)||verifiedCandidatePage(steps,entry.action))&&
  (entry.scope!=="voucher_preview"||voucherEvidence(steps,entry.action,voucher==="snapshot")!==null)&&
  (!settlementScopes.includes(entry.scope)||settlementEvidence(entry.scope,entry.action,steps,settlement==="optional"?"optional":settlement==="proposal"))&&
  ((entry.scope!=="customer_statement"&&!(entry.scope==="entry_candidates"&&(intent||entry.action.latestCount)))||verifiedPair(steps,entry.action))&&!steps.some(x=>x.call.id===entry.call.id||signature(x)===signature(entry));
}
const b64=v=>btoa(String.fromCharCode(...new Uint8Array(v))).replace(/\+/g,"-").replace(/\//g,"_").replace(/=+$/,"");
const un64=s=>Uint8Array.from(atob(s.replace(/-/g,"+").replace(/_/g,"/")),x=>x.charCodeAt(0));
const key=async secret=>crypto.subtle.importKey("raw",await crypto.subtle.digest("SHA-256",enc.encode("cherry-agent-continuation-v7:"+secret)),{name:"AES-GCM"},false,["encrypt","decrypt"]);
const aad=enc.encode("cherry-agent-continuation-v7");
export async function sealAgentGrant(secret,state,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false,reviewed=false,voucher=false,settlement=false,quick=false,inventory=false,period=false,intent=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false,commission=false,forward=false,payout=false,rules=false,deferred=false,pageResume=null){
 const now=Date.now();
 if(!canAdd(state.steps,state.pending,compound,draft,batch,mutation,profile,statement,report,reviewed,voucher,settlement,quick,inventory,period,intent,operations,overview,settings,analytics,details,handoff,commission,forward,payout,rules,deferred,pageResume)||now>state.startedAt+MAX_LIFETIME)throw Error("invalid_agent_state");
 const plain=enc.encode(JSON.stringify({...state,expires:Math.min(now+GRANT_LIFETIME,state.startedAt+MAX_LIFETIME)}));
 if(plain.length>41000)throw Error("agent_transport_limit");
 const nonce=crypto.getRandomValues(new Uint8Array(12));
 const cipher=await crypto.subtle.encrypt({name:"AES-GCM",iv:nonce,additionalData:aad},await key(secret),plain);
 const grant=b64(nonce)+"."+b64(cipher);
 if(grant.length>MAX_AGENT_GRANT)throw Error("agent_transport_limit");
 return grant;
}
export async function openAgentGrant(secret,grant,digest,continuity,compound=false,draft=false,batch=false,mutation=false,profile=false,statement=false,report=false,reviewed=false,voucher=false,settlement=false,quick=false,inventory=false,period=false,intent=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false,commission=false,forward=false,payout=false,rules=false,deferred=false,pageResume=null){
 try{
  if(typeof grant!=="string"||grant.length>MAX_AGENT_GRANT||!/^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(grant))return null;
  const [nonce,cipher]=grant.split(".").map(un64);
  if(nonce.length!==12)return null;
  const s=JSON.parse(dec.decode(await crypto.subtle.decrypt({name:"AES-GCM",iv:nonce,additionalData:aad},await key(secret),cipher)));
  const now=Date.now();
  if(s.digest!==digest||!Number.isSafeInteger(s.startedAt)||!Number.isSafeInteger(s.expires)||s.startedAt>now||s.expires<now||s.expires>s.startedAt+MAX_LIFETIME||
   !(["cloudflare","groq"].includes(s.provider)||(inventory==="smartImport"&&s.provider==="sandbase"))||typeof s.switched!=="boolean"||!Array.isArray(s.steps)||s.steps.length>=MAX_AGENT_TOOLS||!canAdd(s.steps,s.pending,compound,draft,batch,mutation,profile,statement,report,reviewed,voucher,settlement,quick,inventory,period,intent,operations,overview,settings,analytics,details,handoff,commission,forward,payout,rules,deferred,pageResume)||!isNativeScope(s.pending.scope))return null;
  const prior=[];
  for(const e of s.steps){
   if(!canAdd(prior,e,compound,draft,batch,mutation,profile,statement,report,reviewed,voucher,settlement,quick,inventory,period,intent,operations,overview,settings,analytics,details,handoff,commission,forward,payout,rules,deferred,pageResume)|| (isNativeScope(e.scope)?!validateAgentResult(e.result,e,continuity,prior,compound,draft,batch,mutation,profile,statement,report,reviewed,voucher,settlement,quick,inventory,period,operations,overview,settings,analytics,details,handoff,commission,forward,payout,rules,pageResume):Object.hasOwn(e,"result")))return null;
   prior.push(e);
  }
  if(s.pending.scope==="history"&&remainingHistory(continuity,prior)<160)return null;
  return s;
 }catch{return null;}
}
