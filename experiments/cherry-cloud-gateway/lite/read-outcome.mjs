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
 if(["voucher_preview","agent_settlement_preview","customer_settlement_preview"].includes(r.scope))return "jpeg_prepared";
 if(r.scope==="session_rule_change")return "session_rule_prepared";
 if(r.scope==="payout_change")return "payout_prepared";
 if(r.scope==="commission_change")return r.action.mode==="BULK_FORWARD"?"commission_bulk_forward":r.action.mode==="BULK_DRAW"?"commission_bulk_draw":r.action.mode==="FORWARD"?"commission_schedule":"commission_change";
 if(r.scope==="dashboard_detail"){
  switch(r.action.view){
   case "AGENT_PROFILE":case "CUSTOMER_PROFILE":return "profile_rates";
   case "AGENT_DIGIT_GROUPS":return "allocated_digit_ledger+grouped_digit";
   case "QUICK_REVIEW_ALL_AGENTS":return "quick_review_detail+all_recorded_agents";
   case "HISTORY_RESEARCH_ALL":return "history_research+all_history";
   case "HISTORY_LONG_STATISTICS":return "native_history_statistics";
   case "SMART_IMPORT":return "smart_import_ready";
   case "SUCCESS_RANKING":return "native_archive_ranking";
  }
 }
 if(r.scope==="dashboard_detail"&&r.action.view==="SCREEN_HANDOFF")return "screen_handoff";
 if(r.scope==="dashboard_detail"&&["HISTORY_RESEARCH_EVIDENCE","HISTORY_RESEARCH_AUDIT"].includes(r.action.view))return "native_research_detail";
 if(r.scope==="dashboard_detail"&&["HISTORY_STATISTICS","HISTORY_RESULT_ROWS"].includes(r.action.view))return "native_history_statistics";
 if(r.scope==="dashboard_detail"&&r.action.view==="HISTORY_DETAIL")return "history_detail";
 if(r.scope==="dashboard_detail"&&["RULE_INDEX","RULE_EVIDENCE"].includes(r.action.view))return "rule_read";
 if(r.scope==="dashboard_detail"&&r.action.view==="HISTORY_ANALYSIS")return "history_analysis";
 if(r.scope==="dashboard_detail"&&r.action.view==="HISTORY_RESEARCH")return "history_research";
 if(r.scope==="dashboard_detail"&&["SUCCESS_DRAW_HISTORY","SUCCESS_DRAW_DETAIL"].includes(r.action.view))return "success_detail";
 if(r.scope==="dashboard_detail"&&r.action.view==="SUCCESS_ARCHIVE")return "success_archive";
 if(r.scope==="dashboard_detail"&&r.action.view==="APP_SETTINGS")return "app_settings";
 if(r.scope==="dashboard_detail"&&r.action.view==="HISTORY_RECOVERY")return "history_recovery";
 if(r.scope==="dashboard_detail"&&r.action.view==="HOME_WEEKLY_GRID")return "weekly_grid";
 if(r.scope==="dashboard_detail"&&r.action.view==="HOME_WEEKLY_SUMMARY")return r.summary.resultKnown?"home_weekly_confirmed":"home_weekly_pending";
 if(r.scope==="dashboard_detail"&&r.action.view==="TODAY_LEDGER")return "today_ledger";
 if(r.scope==="dashboard_detail"&&r.action.view==="HOME_COMMISSION")return r.net.throughTotal===null?"home_commission_review":"home_commission";
 if(r.scope==="dashboard_detail"&&["AGENT_PERIOD","CUSTOMER_PERIOD"].includes(r.action.view))return r.summary.drawRows===0?"period_no_entries":r.summary.pending?"period_pending":"period_complete";
 if(r.scope==="dashboard_detail"&&["AGENT_LIST","CUSTOMER_LIST"].includes(r.action.view))return r.nextAfterId===null?"directory_page_end":"directory_page_more";
 if(r.scope==="dashboard_detail"&&["CUSTOMER_DRAW_REPORT","CUSTOMER_WEEK_REPORT"].includes(r.action.view))return "customer_workspace_report";
 if(r.scope==="dashboard_detail"&&r.action.view==="AGENT_DRAW_REPORT")return r.reportState==="PENDING"?"agent_draw_pending":r.reportState==="PROVISIONAL"?"agent_draw_before":"agent_draw_after";
 if(r.scope==="dashboard_detail"&&r.action.view==="COMMISSION_DETAIL")return r.rowCount===0?"commission_detail_empty":r.conflicts?"commission_detail_conflict":"commission_detail_page";
 if(r.scope==="dashboard_detail"&&r.action.view==="AGENT_ENTRY_HISTORY")return r.entryCount===0?"agent_history_empty":"agent_history_page";
 if(r.scope==="dashboard_detail"&&r.action.view==="AGENT_DIGIT_LEDGER")return "allocated_digit_ledger";
 if(r.scope==="dashboard_detail"&&r.action.view==="CUSTOMER_DIGIT_VIEW")return "customer_digit_view";
 if(r.scope==="dashboard_detail"&&r.action.view==="QUICK_REVIEW_PLAN")return "quick_review_plan";
 if(r.scope==="dashboard_detail"&&["QUICK_REVIEW_DETAIL","CUSTOMER_LIMIT_WARNINGS","CUSTOMER_LIMIT_WARNING_PAGE"].includes(r.action.view))return "quick_review_detail";
 if(r.scope==="dashboard_detail"&&r.action.view==="QUICK_REVIEW")return r.baseline.stake==="0"?"risk_no_entries":r.missingRate?"risk_missing_rate":"risk_scenarios";
 if(r.scope==="dashboard_detail")return r.action.view==="TERMS"?"saved_terms":r.digits.length?"recorded_digits":"no_recorded_digits";
 if(r.scope==="customer_statement"){
  if(!r.draws)return "no_entries";
  if(!r.completed)return "all_pending";
  return (r.pending?"partial":"complete")+"+"+payment(r)+(r.customerWinLoss==="0"?"+balance_zero":"");
 }
 if(r.scope==="draw_calendar")return "range_snapshot";
 if(r.scope==="draw_result")return r.conflict?"conflict":r.savedDigit===null?"no_saved_winner":"winner_saved";
 if(r.scope==="calculation")return r.value==="0"?"calculated_zero":"calculated";
 if(["agents","customers","both"].includes(r.scope))
  return [r.agents,r.customers].filter(v=>v!=null).every(v=>v===0)?"count_zero":"counts";
 return "returned";
}

// Derive reconciliation labels only from a validated snapshot. OFF and user-closed
// are separate from a disagreement among actual two-digit values.
export function drawReview(rows){
 const flags={digitConflict:[],closureWithDigit:[],missingSaved:[],manualLock:[]};
 for(const row of rows){
  const key=row.date+" "+row.session;
  if(row.conflict)flags.digitConflict.push(key);
  if((row.closedDay||row.archiveOffMarker||row.liveOffMarker)&&
     [row.savedDigit,row.archiveDigit,row.liveDigit].some(x=>x!=null))flags.closureWithDigit.push(key);
  if(row.savedDigit===null)flags.missingSaved.push(key);
  if(row.manualLock)flags.manualLock.push(key);
 }
 return flags;
}

export function readGuidance(steps){
 const outcomes=[];
 let hasCommission=false;
 for(const [i,{result:r}] of steps.entries()){
  if(!r||!["directory_identity","session_summary","customer_statement","agent_report","dashboard_detail","compound_read","draw_result","draw_calendar","commission_change","payout_change","session_rule_change","voucher_preview","agent_settlement_preview","customer_settlement_preview","agents","customers","both"].includes(r.scope))continue;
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
 if(summary.includes("profile_rates"))notes.push("Distinguish profile defaults from effective draw rates. Commission uses basis points. A null draw rate is unknown. Never disclose contact details or claim edits.");
 if(summary.includes("grouped_digit"))notes.push("Per-agent groups for the selected digit only. Include zero groups. Forwarded copies count independently.");
 if(summary.includes("all_recorded_agents"))notes.push("Explicit customer-wide scenario across all recorded agents. Name the scope and flag includesOtherAgents. Current agent limits apply. Never attribute the combined total to one agent.");
 if(summary.includes("all_history"))notes.push("All available research history through the native cutoff. No exact calendar coverage claim.");
 if(summary.includes("smart_import_ready"))notes.push("Only the existing count was checked. Open Smart Import locally to verify the actual chat and review the session. No capture or ledger change yet.");
 if(summary.includes("native_archive_ranking"))notes.push("Native ranking of up to five historical rules with at least three scored observations each. Preserve rank order and evaluated counts. Absences are unscored. Empty rankings do not mean zero success. No forecasts.");
 for(const [i,{result:r}] of steps.entries()){
  if(r?.status!=="ok"||!["draw_result","draw_calendar"].includes(r.scope))continue;
  const flags=drawReview(r.scope==="draw_calendar"?r.rows:[r]);
  if(Object.values(flags).some(v=>v.length))notes.push("Saved draw review for tool "+(i+1)+" "+JSON.stringify(flags)+
   ". Separate lock, missing winner, conflicting digits and closure markers. Report discrepancies for manual review. Do not refresh, correct, or infer a winner.");
 }
 if(/unavailable|blocked/.test(summary))notes.push("unavailable means the phone could not verify it. blocked was not run. Explain the gap. Keep independent results separate. Never substitute a prior value, zero or a partial total. A fresh request must recheck identities.");
 if(/ (agents|customers|both)=unavailable/.test(summary))notes.push("Directory count unavailable. Tell the user the requested count could not be verified. Do not retry that count, split it into smaller reads, or estimate it from lists.");
 if(/not_found|ambiguous/.test(summary))notes.push("not_found means no exact identity for this lookup. Check the spelling or labelled ID. For ambiguous ask which labelled ID. Never guess, combine, or treat either outcome as zero.");
 if(hasCommission)notes.push("Session commission is saved ကော်မရှင် before customer rebates. This also applies to sums of that field. It cannot establish ပြန်ပေးကော်မရှင် or အသားတင်ကော်မရှင်. Do not infer either from a current rate, memory or zero payout. Ask which figure is meant if unclear. Use the separate commission review for rebate-adjusted net. A stored allocation does not prove payment.");
 if(summary.includes("no_entries"))notes.push("no_entries means the person was verified but this period has no entries. Do not report a settled zero.");
 if(/all_pending|payout_unknown|no_saved_winner|conflict/.test(summary))notes.push("Do not infer an outcome for a pending or conflicting draw. A missing saved result or null payout is unknown, never zero or a loss.");
 if(summary.includes("draw_calendar="))notes.push("Draw calendar is an exact local date-range snapshot, not a projected calendar or official live feed. For each row preserve saved, archive, cached, unknown, lock and user closed flag. Raw OFF marker is not a verified whole-day market closure; flag contradictions rather than choosing a source or declaring OFF from missing data. A source timestamp is not a live refresh. No prediction, settlement or automatic repair.");
 if(summary.includes("=jpeg_prepared"))notes.push("JPEG preview is prepared locally, not exported, no payment or rebate confirmation yet. Owner must explicitly approve the native export. A proposed rebate is not saved. If customer rebate rate was omitted, the owner must choose and confirm it in the phone preview; omission does not mean zero or preservation of the previous rate.");
 if(summary.includes("=session_rule_prepared"))notes.push("Session rule is a prepared local review only, not saved. One owner confirmation changes only selected rules; existing entries are unchanged. Clear means remove the rule, not zero. Do not infer payment or available balance.");
 if(summary.includes("=payout_prepared"))notes.push("Payout rate is a local prepared preview only. The owner must explicitly confirm the selected draw or forward schedule; no change saved yet, no payment or commission change.");
 if(summary.includes("=commission_bulk_"))notes.push("Bulk commission is only a prepared native review for every current customer of the verified agent. One local confirmation applies atomically or refuses the entire operation. BULK_DRAW affects the selected draw only; BULK_FORWARD starts there and preserves later exceptions. No saved change yet; do not claim completion.");
 if(summary.includes("=commission_schedule"))notes.push("Commission schedule is a local prepared preview only; the owner must confirm. It starts at the selected draw and can recalculate future saved rows. Later scheduled rates and draw overrides remain, except an override at the starting draw is changed. No claim of saving, no past draw changes.");
 if(summary.includes("=commission_change"))notes.push("Commission change is only a native prepared preview, not a saved rate or recalculation receipt. Owner sees actual local amounts and must confirm once. Do not claim it was saved. Only a single selected draw applies, not normal rate or other draws.");
 if(summary.includes("screen_handoff"))notes.push("SCREEN_HANDOFF is only a prepared navigation button, never a screen-open receipt. The owner must tap it, choose scope, and complete the native action. Never say a rate, limit, commission, setting, result, file, or record changed; no selection is applied.");
 if(summary.includes("native_research_detail"))notes.push("Research evidence is retrospective native data. Query totals and filtered row coverage differ; MATCH/OTHER apply only to observed rows, unavailable statuses are not losses or negative matches. Expected slot is not an observed result. Audit is on already reconciled input only; unverified scheduled-open slots do not prove a draw was held or a record lost. No forecasts, betting recommendations or claims about upstream conflicts.");
 if(summary.includes("native_history_statistics"))notes.push("Native History Analysis uses observed merged history and manual closures, not strict Better Data evidence. Source conflicts counted, not resolved by model. Window counts and lastSeen through end have different scopes. observedDrawsSince counts observed draws, not elapsed calendar slots; null is no available observation. Empty window is no observed draws, not proof of absence. Historical patterns are descriptive only, never probability, prediction or recommendation.");
 if(summary.includes("history_detail"))notes.push("HISTORY_DETAIL is bounded native historical evidence, not a prediction. Missing slots and truncated history limit claims; weekly checks follow the target week. A08 conditional counts overlap; never add them.");
 if(summary.includes("rule_read"))notes.push("RULE_INDEX is a page of curated labels. RULE_EVIDENCE returns the same native visible mark for one rule; null means no eligible binary mark (weekly coverage is not a binary score). Draw and lifetime measures differ; neither is a forecast or recommendation.");
 if(summary.includes("history_analysis"))notes.push("HISTORY_ANALYSIS uses the native historical timeline with its selected cutoff; counts are observations, not odds or advice. Previous/current week coverage follows the target week, not necessarily the filter range. A02 has two digit positions per sample. Zero observed is not proof of absence from missing records.");
 if(summary.includes("history_research"))notes.push("HISTORY_RESEARCH uses the live native cutoff, not the analysis target. Missing, pending and outside are separate and excluded from observed outcomes. Frequencies describe historical evidence only; match counts are not predictions or probabilities.");
 if(summary.includes("success_detail"))notes.push("Completed archive only: hasArchive false means absent eligible evidence, never a failed formula. Tab counts include historical version records; currentVersion identifies comparable rule evidence. Recorded values are past evidence only, not a recommendation or a forecast. No discovery or capture performed.");
 if(summary.includes("success_archive"))notes.push("SUCCESS_ARCHIVE counts the last requested confirmed draws with strict native Better Data projection. Scored draws have actual pre-cutoff snapshots; each tab eligible denominator can differ. Null percent means no eligible evidence, not zero success. Historical matches are not forecasts or betting recommendations. No rule-level score or formula prediction returned.");
 if(summary.includes("app_settings"))notes.push("APP_SETTINGS describes the configured default selections, not the currently open draft or historical entry ownership. STALE means no longer valid in the current directory; UNSET means not chosen. Listing is not identity proof. No settings were changed.");
 if(summary.includes("history_recovery"))notes.push("HISTORY_RECOVERY is the native Settings update state in this app session only. IDLE does not mean history complete; FINISHED means the attempt returned, not every day recovered. Pending, conflicts and sourceUnavailable remain explicit. Counts are updates, not total saved records; no raw errors. Owner can open Settings and tap Update historical results; never imply AI ran a repair or restore.");
 if(summary.includes("weekly_grid"))notes.push("Native Home week has ten Monday-Friday cells. Closed overrides displayed winner; visible and saved must agree for confirmed finances. Grid-only contains no financial read. Weekly stake and gross cover all recorded accounts when explicitly included; confirmed winnings/payout cover only confirmed cells. Never present unknown as zero or gross as net; customerRows counts recorded pairs per draw, not unique people. No prediction or payments.");
 if(summary.includes("home_weekly"))notes.push("HOME_WEEKLY_SUMMARY is the Home cell native detail for recorded agent/customer pairs. Only calculate winnings when visible and saved winner agree and date not closed; null means unknown, not zero. Total stake covers full scope, rows are pages.");
 if(summary.includes("today_ledger"))notes.push("TODAY_LEDGER is the current-directory screen, not historical account attribution. Agent heading stake is recorded-agent total; a current customer row includes all of that customer's entries in the selected draw, even other recorded agents. recordedHereStake identifies the subset. Headings and rows are separate totals, never add them or assume equality. Rows paged; zero-stake customers omitted by original screen.");
 if(summary.includes("home_commission"))notes.push("HOME_COMMISSION is the existing Home card native gross and net amounts for all recorded accounts on and through the specified date. Unconfirmed rebate is not confirmation of zero or payment; Home net uses recorded rebates only. Null net means Review, not zero. Closed date badge is contextual, not a change to sums. Do not infer payments.");
 if(summary.includes("dashboard_detail="))notes.push("Dashboard TOTALS is recorded stake, not payout or prediction. TERMS is separate saved settings, not remaining capacity. Commission basis points divided by 100 is percent. Null means unknown/unset. Never claim a setting was changed.");
 if(/directory_page_end|directory_page_more/.test(summary))notes.push("Directory pages contain current registered profiles only. Use totalCount as the current total, nextAfterId as the next page cursor. A page is not a complete directory when more pages remain or a noninitial cursor was used. No contact fields. Never treat listing as fresh identity verification for another tool.");
 if(summary.includes("customer_workspace_report"))notes.push("Native Customer Report: individual covers all recorded agents; all-customer daily covers recorded agent, weekly covers current members across recorded agents. Pending/no-members rows have no financial calculation; weekly summary is calculated rows only. BEFORE provisional display; saved winner required for AFTER. Not a customer settlement or payment receipt.");
 if(/agent_draw_/.test(summary))notes.push("Native Agent Report: heading is recorded agent only; rows are current customers across all recorded agents, including zero. Never sum or equate them. BEFORE is provisional display, not actual settlement. AFTER pending means no saved winner, financials hidden; confirmed uses saved winner, not payment proof. Rows are a page, not necessarily full membership.");
 if(/commission_detail_/.test(summary))notes.push("Commission detail is the native recorded rebate ledger over the full selected scope, paged customer-draw rows. Null saved rebate means unconfirmed, not zero or paid. Net can be gross for unconfirmed rows under native rules; null net means unavailable/reconciliation or empty scope. Orphans are historical rebate keys without current entries. Never infer payment or alter records.");
 if(/agent_history_empty|agent_history_page/.test(summary))notes.push("Agent history counts and total stake cover the full recorded agent draw. Rows are paged and digit previews may be partial; current parent is separate. Empty means no recorded entries in that scope, not current membership or a financial settlement. Never treat page rows as fresh identity proof or voucher permission.");
 if(/period_no_entries|period_pending|period_complete/.test(summary))notes.push("Period summary covers the full approved scope, detail rows are paged. jobs counts distinct date/session; drawRows counts account/date/session. Pending amounts unknown, never assume payment. Separate userPays/userReceives across independent accounts; do not sum per-draw dues as period dues. Customer view has no commission, agent view uses saved entry commission before rebates. Snapshot and nextOffset bind pagination.");
 if(summary.includes("allocated_digit_ledger"))notes.push("Agent digit ledger totals include each recorded agent independently, even forwarded copies. Allocated commission comes from saved entry amounts before rebate, not the rebate-adjusted commission ledger or actual payment. State exact date/session and whether one or all current agents.");
 if(summary.includes("customer_digit_view"))notes.push("Native Customer Digit View: individual includes all recorded agents; omitted customer means recorded agent. Full-scope total and counts are independent of displayed filters/search. Empty means zero saved stake, not permission to accept; null limit/percent means unset or unavailable, saved winner only, not prediction. No edits.");
 if(summary.includes("quick_review_plan"))notes.push("Selected native plan is hypothetical, not executed. Null means no matching native plan; saved winner means historical example only. Balance ratio is monetary, not probability. Report only verified selected-plan facts, never claim a payment, copy, or guaranteed real profit.");
 if(summary.includes("quick_review_detail"))notes.push("Native scenario rows are hypothetical pre-result, commission excluded. Summary counters overlap at >=80/90/100 percent; warning rows instead have exclusive bands. Single digit filter changes rows, not whole-scope summary. Current customer warning scope includes all recorded agents; scenario scope refuses mixed recorded agents. No ticket execution, no prediction, no invented detail.");
 if(/risk_scenarios|risk_no_entries|risk_missing_rate/.test(summary))notes.push("QUICK_REVIEW is a before-result scenario analysis, not actual profit/loss, odds or prediction. Counts are numbers of possible outcomes (out of 100), not probability. Commission is excluded. Distinguish historical saved payout rates from the current upstream rate. If any saved rate is zero, note the possible fallback limitation. Missing current rate prevents valid hedge guidance. Null budget or guarantee plan means no such plan returned, not a zero-cost plan. All plans are hypothetical, not executed. Do not invent underlying ticket details.");
 if(summary.includes("agent_report=")){
  notes.push("For the requested agent only, state date range and session. REPORT commission is saved before customer rebates. Completed commission, payout, မိမိရရန် (userReceives) and မိမိပေးရန် (userPays) exclude pending draws. Never claim payment or final settlement while pending.");
  if(/no_commission_rows|reconcile|confirmed|no_confirmation/.test(summary))notes.push("COMMISSION gross is ရရှိကော်မရှင်. rebate is the recorded ပြန်ပေးကော်မရှင်, net is အသားတင်ကော်မရှင်. No rows means no records. If confirmed is less than rows, disclose missing confirmations. Missing rebate is not a confirmed zero. Net reflects only recorded allocations. If conflicts exist say ပြန်စစ်ရန်, never compute a missing net or treat an orphan as current. No proof of payment.");
 }
 if(/customer_statement=partial/.test(summary))notes.push("Separate completed and pending draws. Payout and customer balance cover completed draws only, never a final balance.");
 if(summary.includes("_zero"))notes.push("Report each confirmed zero for that field alone. Zero payout does not imply zero win/loss. A saved digit 00 is a result.");
 // Like RiskDigitTable, keep native order for equal losses. Only validated,
 // complete 00–99 scenarios can support a whole-draw ranking.
 for(const [i,{action,result:r}] of steps.entries()){
  if(r?.scope!=="dashboard_detail")continue;
  if(r.status==="unavailable"&&["QUICK_REVIEW","QUICK_REVIEW_DETAIL","QUICK_REVIEW_ALL_AGENTS","QUICK_REVIEW_PLAN"].includes(action?.view)){
   notes.push("Quick Review tool "+(i+1)+" unavailable. Do not assume a cause or substitute another agent or customer. Ask to check the selected draw, or offer the native CUSTOMER_REVIEW screen. No ranking from a failed read.");
  }
  if(r.status!=="ok"||!["QUICK_REVIEW_DETAIL","QUICK_REVIEW_ALL_AGENTS"].includes(r.action.view))continue;
  if(Object.hasOwn(r.action,"digit")){
   notes.push("Tool "+(i+1)+" gives a single digit only. No whole-draw ranking from this row.");
   continue;
  }
  if(r.rows?.length!==100)continue;
  const losses=r.rows.filter(d=>BigInt(d.profitLoss)<0n).sort((a,b)=>
   BigInt(a.profitLoss)<BigInt(b.profitLoss)?-1:BigInt(a.profitLoss)>BigInt(b.profitLoss)?1:0);
  notes.push("Tool "+(i+1)+" native loss order, first eight of "+losses.length+": "+
   JSON.stringify(losses.slice(0,8).map(d=>d.digit))+". Use only this tool's signed scenario figures. Ties keep digit order.");
 }
 return notes.join(" ");
}
