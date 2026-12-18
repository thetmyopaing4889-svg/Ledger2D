// v16. Only validated phone results reach these helpers. Neither tool text nor
// user-provided names, values or step IDs are copied into system guidance.
import {directoryResolution,directoryScopes} from "./directory-read.mjs";

const lookupTools=new Set(["read_directory_identity","read_session_summary"]);

// Keep other roles independent. A failed name resolution can invalidate any
// earlier match for that role, including candidates outside the returned rows.
// A blocked dependency did not run and supplies no observation.
export function currentMatches(steps){
 const byRole={agent:new Map(),customer:new Map()};
 function observe(r,args){
  if(!directoryScopes.includes(r?.scope))return;
  const rows=byRole[r.kind??args?.kind];
  if(!rows)return;
  if(directoryResolution(r)!=="matched")rows.clear();
  else rows.set(r.matches[0].id,{result:r});
 }
 for(const {action,result:r} of steps){
  if(r?.scope==="compound_read"){
   if(r.status!=="ok"){
    for(const s of action.steps)if(lookupTools.has(s.tool))byRole[s.args.kind].clear();
   }else r.steps.forEach((s,i)=>observe(s.result,action?.steps[i]?.args));
  }else if(r?.scope==="agent_report"&&r.status==="unavailable"){
   byRole.agent.delete(action.agentId);
  }else if(r?.scope==="customer_statement"&&r.status==="unavailable"){
   byRole.agent.delete(action.agentId);
   byRole.customer.delete(action.customerId);
  }else observe(r,action);
 }
 return [...byRole.agent.values(),...byRole.customer.values()];
}

function payment(r){
 return r.payout===null?"payout_unknown":r.payout==="0"?"payout_zero":"payout_recorded";
}
function state(r){
 if(r.status==="unavailable")return "unavailable";
 if(directoryScopes.includes(r.scope)){
  const match=directoryResolution(r);
  if(match!=="matched"||r.scope==="directory_identity")return match;
  return r.summary.entryCount===0?"no_entries":payment(r.summary);
 }
 if(r.scope==="agent_report"){
  if(r.action.view==="COMMISSION"){
   if(!r.rows)return "no_commission_rows";
   if(r.conflicts)return "reconcile";
   return (r.confirmed===0?"no_confirmation":r.confirmed<r.rows?"some_confirmed":"all_confirmed")+
    (r.orphans?"+orphan":"")+(r.rebate==="0"?"+rebate_zero":"")+(r.net==="0"?"+net_zero":"");
  }
  return !r.draws?"no_entries":!r.completed?"all_pending":(r.pending?"agent_partial":"agent_complete")+"+"+payment(r);
 }
 if(r.scope==="customer_statement"){
  if(!r.draws)return "no_entries";
  if(!r.completed)return "all_pending";
  return (r.pending?"partial":"complete")+"+"+payment(r)+(r.customerWinLoss==="0"?"+balance_zero":"");
 }
 if(r.scope==="draw_result")return r.conflict?"conflict":r.savedDigit===null?"no_saved_winner":"winner_saved";
 if(r.scope==="calculation")return r.value==="0"?"calculated_zero":"calculated";
 if(["agents","customers","both"].includes(r.scope))
  return [r.agents,r.customers].filter(v=>v!=null).every(v=>v===0)?"count_zero":"counts";
 return "returned";
}

export function readGuidance(steps){
 const outcomes=[];
 let hasCommission=false;
 for(const [i,{result:r}] of steps.entries()){
  if(!r||!["directory_identity","session_summary","customer_statement","agent_report","compound_read","draw_result","agents","customers","both"].includes(r.scope))continue;
  const observations=r.scope==="compound_read"&&r.status==="ok"?r.steps.map(s=>s.result):[r];
  if(observations.some(x=>x?.scope==="session_summary"&&x.status==="ok"&&x.matchCount===1&&x.summary.entryCount>0))
   hasCommission=true;
  const label=r.scope==="compound_read"&&r.status==="ok"
   ?"["+r.steps.map(s=>s.status==="blocked"?"blocked":state(s.result)).join(", ")+"]":state(r);
  outcomes.push((i+1)+" "+r.scope+"="+label);
 }
 if(!outcomes.length)return "";
 const summary=outcomes.join("; ");
 const notes=[" Verified read outcomes by tool position (compound items in order): "+summary+".",
  "Use the latest evidence for each requested scope. State only supported results in natural Burmese. Do not recite these labels."];
 if(/unavailable|blocked/.test(summary))notes.push("unavailable means the phone could not verify it. blocked was not run. Explain the gap. Keep independent results separate. Never substitute a prior value, zero or a partial total. A fresh request must recheck identities.");
 if(/not_found|ambiguous/.test(summary))notes.push("not_found means no exact identity for this lookup. Check the spelling or labelled ID. For ambiguous ask which labelled ID. Never guess, combine, or treat either outcome as zero.");
 if(hasCommission)notes.push("Session commission is saved ကော်မရှင် before customer rebates. This also applies to sums of that field. It cannot establish ပြန်ပေးကော်မရှင် or အသားတင်ကော်မရှင်. Do not infer either from a current rate, memory or zero payout. Ask which figure is meant if unclear. Use the separate commission review for rebate-adjusted net. A stored allocation does not prove payment.");
 if(summary.includes("no_entries"))notes.push("no_entries means the person was verified but this period has no entries. Do not report a settled zero.");
 if(/all_pending|payout_unknown|no_saved_winner|conflict/.test(summary))notes.push("Do not infer an outcome for a pending or conflicting draw. A missing saved result or null payout is unknown, never zero or a loss.");
 if(summary.includes("agent_report=")){
  notes.push("For the requested agent only, state date range and session. REPORT commission is saved before customer rebates. Completed commission, payout, မိမိရရန် (userReceives) and မိမိပေးရန် (userPays) exclude pending draws. Never claim payment or final settlement while pending.");
  if(/no_commission_rows|reconcile|confirmed|no_confirmation/.test(summary))notes.push("COMMISSION gross is ရရှိကော်မရှင်. rebate is the recorded ပြန်ပေးကော်မရှင်, net is အသားတင်ကော်မရှင်. No rows means no records. If confirmed is less than rows, disclose missing confirmations. Missing rebate is not a confirmed zero. Net reflects only recorded allocations. If conflicts exist say ပြန်စစ်ရန်, never compute a missing net or treat an orphan as current. No proof of payment.");
 }
 if(/customer_statement=partial/.test(summary))notes.push("Separate completed and pending draws. Payout and customer balance cover completed draws only, never a final balance.");
 if(summary.includes("_zero"))notes.push("Report each confirmed zero for that field alone. Zero payout does not imply zero win/loss. A saved digit 00 is a result.");
 return notes.join(" ");
}
