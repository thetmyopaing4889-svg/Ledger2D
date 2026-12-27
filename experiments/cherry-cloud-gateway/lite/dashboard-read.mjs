import {successDetailViews,successDetailFields,validSuccessDetail,validateSuccessDetail} from "./success-detail.mjs";
import {researchDetailViews,researchDetailFields,researchEvidenceView,validResearchDetail,verifiedResearchPage,validateResearchDetail} from "./research-detail.mjs";
import {historyStatisticsViews,historyStatisticsFields,validHistoryStatistics,validateHistoryStatistics} from "./history-statistics.mjs";
import {homeWeeklyGridView,homeWeeklyGridFields,validHomeWeeklyGrid,validateHomeWeeklyGrid} from "./home-weekly-grid.mjs";
import {customerDigitView,customerDigitFields,validCustomerDigit,validateCustomerDigit} from "./customer-digit-view.mjs";
import {quickDetailViews,quickDetailFields,validQuickDetail,validateQuickDetail,warningPageView,warningPageFields,validWarningPage,verifiedWarningPage,validateWarningPage} from "./quick-review-detail.mjs";
import {customerWorkspaceViews,customerWorkspaceFields,validCustomerWorkspace,verifiedCustomerWorkspace,validateCustomerWorkspace} from "./customer-workspace-report.mjs";
import {agentDrawView,agentDrawFields,validAgentDraw,verifiedAgentDrawPage,validateAgentDraw} from "./agent-draw-report.mjs";
import {commissionDetailView,commissionDetailFields,validCommissionDetail,verifiedCommissionPage,validateCommissionDetail} from "./commission-detail.mjs";
import {agentHistoryView,agentHistoryFields,validAgentHistory,verifiedAgentHistoryPage,validateAgentHistory} from "./agent-entry-history.mjs";
import {detailViews,detailFields,validDetailAction,validateDetailResult} from "./history-detail.mjs";
import {validResearchCriteria,analyticsViews,analyticsFields,validAnalyticsAction,validateAnalyticsResult} from "./history-analytics.mjs";
import {settingsViews,validSettingsAction,validateSettingsResult} from "./settings-read.mjs";
import {drawOverviewViews,drawOverviewFields,validDrawOverviewAction,verifiedDrawOverviewPage,validateDrawOverviewResult} from "./draw-overview.mjs";
import {periodViews,periodFields,validPeriodAction,verifiedPeriodPage,validatePeriodResult} from "./period-breakdown.mjs";
import {validReportAction,verifiedAgent} from "./agent-report.mjs";
import {validStatementAction,verifiedPair} from "./customer-statement.mjs";
import {currentMatches} from "./read-outcome.mjs";
const keys=["agentId","date","session","view"];
const exact=(v,k)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===k.length&&k.every(x=>Object.hasOwn(v,x));
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const digit=x=>typeof x==="string"&&/^[0-9]{2}$/.test(x);
const fields=a=>Object.hasOwn(a,"customerId")?[...keys,"customerId"]:keys;
const inventoryViews=["AGENT_LIST","CUSTOMER_LIST","AGENT_DIGIT_LEDGER"];
const id=x=>money(x)&&x!=="0";
const listFields=a=>["view",...(a.view==="CUSTOMER_LIST"?["agentId"]:[]),...(Object.hasOwn(a,"afterId")?["afterId"]:[])];
const inventoryFields=a=>a.view==="AGENT_DIGIT_LEDGER"?["view","date","session",...(Object.hasOwn(a,"agentId")?["agentId"]:[])]:listFields(a);
const extended={
 AGENT_PROFILE:a=>keys,
 CUSTOMER_PROFILE:a=>[...keys,"customerId"],
 AGENT_DIGIT_GROUPS:a=>["view","date","session","digit"],
 QUICK_REVIEW_ALL_AGENTS:quickDetailFields,
 HISTORY_LONG_STATISTICS:historyStatisticsFields,
 HISTORY_RESEARCH_ALL:a=>analyticsFields(a).filter(k=>k!=="start"&&k!=="end"),
 SUCCESS_RANKING:a=>Object.hasOwn(a,"period")?["view","period"]:["view"]
};
const isExtended=a=>typeof a?.view==="string"&&Object.hasOwn(extended,a.view);
const actionFields=a=>a.view==="SMART_IMPORT"?["view","agentId","customerId","date","session","sourceApp","chatName"]:isExtended(a)?extended[a.view](a):successDetailViews.includes(a.view)?successDetailFields(a):researchDetailViews.includes(a.view)?researchDetailFields(a):historyStatisticsViews.includes(a.view)?historyStatisticsFields(a):a.view===homeWeeklyGridView?homeWeeklyGridFields:a.view===customerDigitView?customerDigitFields(a):a.view===warningPageView?warningPageFields(a):a.view==="QUICK_REVIEW_PLAN"?[...fields(a),"planId",...(Object.hasOwn(a,"lossBudget")?["lossBudget"]:[])]:quickDetailViews.includes(a.view)?quickDetailFields(a):customerWorkspaceViews.includes(a.view)?customerWorkspaceFields(a):a.view===agentDrawView?agentDrawFields(a):a.view===commissionDetailView?commissionDetailFields(a):a.view===agentHistoryView?agentHistoryFields(a):a.view==="SCREEN_HANDOFF"?["view","destination"]:detailViews.includes(a.view)?detailFields(a):analyticsViews.includes(a.view)?analyticsFields(a):settingsViews.includes(a.view)?["view"]:drawOverviewViews.includes(a.view)?drawOverviewFields(a):a.view==="HOME_COMMISSION"?["view","date"]:periodViews.includes(a.view)?periodFields(a):inventoryViews.includes(a.view)?inventoryFields(a):a.view==="QUICK_REVIEW"&&Object.hasOwn(a,"lossBudget")?[...fields(a),"lossBudget"]:fields(a);
export const dashboardTool={type:"function",function:{
 name:"read_dashboard_detail",description:"One verified agent, optionally one verified customer, one explicit date and session. TOTALS returns nonzero recorded stakes by 00–99 and exact total (customer scoped to recorded agent). TERMS reads draw payout rate, closed digits, agent limits and optional current customer limits/commission basis points; null is unknown/unset. Limits are separate, not remaining balance. Requires local scope approval. No updates, aggregates across agents, predictions or exports.",
 parameters:{type:"object",required:keys,additionalProperties:false,properties:{agentId:{type:"string"},customerId:{type:"string"},date:{type:"string"},session:{type:"string",enum:["MORNING","EVENING"]},view:{type:"string",enum:["TOTALS","TERMS"]}}}
}};
export const dashboardToolV21=structuredClone(dashboardTool);
dashboardToolV21.function.description+=" QUICK_REVIEW reads the native before-result scenario analysis, not a prediction or actual result. One verified customer or the selected agent aggregate (omit customerId); explicit date/session; optional lossBudget decimal MMK only if requested. Returns native baseline and hypothetical plan summaries, excluding commission. Missing rate or no plan must not be described as a guarantee. No execution.";
dashboardToolV21.function.parameters.properties.view.enum.push("QUICK_REVIEW");
dashboardToolV21.function.parameters.properties.lossBudget={type:"string",description:"Optional nonnegative exact MMK loss budget (QUICK_REVIEW only); not an actual transaction."};
export const dashboardToolV22=structuredClone(dashboardToolV21);
dashboardToolV22.function.description=dashboardToolV22.function.description.replace("aggregates across agents, ","")+" AGENT_LIST returns up to 10 current agent names/IDs, profile payout rate and number of current customers; CUSTOMER_LIST requires a verified agent and returns its current customer names/IDs. Neither list uses dates; optional afterId is a page cursor; use nextAfterId, never imply a page is a full list. No contacts. AGENT_DIGIT_LEDGER requires date/session; one verified agent, or omit agentId only for explicitly requested all agents (max 20). Native per-digit allocated saved entry commission BEFORE customer rebates and combined totals; forwarded duplicates remain recorded separately. No payments or mutations. All views require phone approval; list results are not identity proof for another tool.";
dashboardToolV22.function.parameters.required=["view"];
dashboardToolV22.function.parameters.properties.view.enum.push(...inventoryViews);
dashboardToolV22.function.parameters.properties.afterId={type:"string",description:"Optional nextAfterId from AGENT_LIST/CUSTOMER_LIST page."};
export const dashboardToolV23=structuredClone(dashboardToolV22);
dashboardToolV23.function.description+=" AGENT_PERIOD and CUSTOMER_PERIOD return native period report summary and bounded account/draw detail rows. Explicit start/end (1–31 days), optional session, breakdown ACCOUNT or DRAW. AGENT_PERIOD may omit agentId only for all recorded agents; CUSTOMER_PERIOD requires verified agent, optional verified customer (omit for all recorded customers under that agent). Use nextOffset and snapshot together for next page; stale snapshot unavailable. Do not net different accounts, mistake pending for zero, or use current rates. No raw entry text or payment.";
dashboardToolV23.function.parameters.properties.view.enum.push(...periodViews);
Object.assign(dashboardToolV23.function.parameters.properties,{start:{type:"string"},end:{type:"string"},breakdown:{type:"string",enum:["ACCOUNT","DRAW"]},offset:{type:"integer"},snapshot:{type:"string"}});
export const dashboardToolV25=structuredClone(dashboardToolV23);
dashboardToolV25.function.description+=" HOME_COMMISSION reads Home card gross and net totals for all recorded accounts, on and through explicit date, AM, PM, day and cumulative. Native unconfirmed rebate and conflict counts included. Use only when all accounts requested; phone review, no payments.";
dashboardToolV25.function.parameters.properties.view.enum.push("HOME_COMMISSION");
export const dashboardToolV26=structuredClone(dashboardToolV25);
dashboardToolV26.function.description+=" HOME_WEEKLY_SUMMARY is the Home weekly cell detail for all recorded agent/customer pairs, weekday date/session, using native visible/saved result agreement. TODAY_LEDGER is the actual all-current-agent screen: heading totals use recorded agent; child totals include all entries of current customers across recorded agents, with recordedHereStake separate. Never add headings to child rows or assume same totals. Both views require explicit all-account request, date/session, phone review; nextOffset and snapshot for 10-row pages. No changes.";
dashboardToolV26.function.parameters.properties.view.enum.push(...drawOverviewViews);
export const dashboardToolV27=structuredClone(dashboardToolV26);
dashboardToolV27.function.description+=" APP_SETTINGS reads actual default workspace agent/customer and UI language; distinct from working date/session. HISTORY_RECOVERY reads current app session update state and last native attempt counts only; FINISHED may still have pending/conflicts/source unavailable, IDLE is not proof of complete history. Both use only view, owner review; no private files/error text, no update or restore. Direct owner to Settings for protected actions.";
dashboardToolV27.function.parameters.properties.view.enum.push(...settingsViews);
export const dashboardToolV28=structuredClone(dashboardToolV27);
dashboardToolV28.function.description+=" HISTORY_ANALYSIS uses native timeline checks: explicit date/session target, start/end historical range (max 366 days), A02 same weekday/session counts, previous/current week coverage and A03 summary. Week fields follow target even outside selected range. HISTORY_RESEARCH uses explicit start/end, sourceKind/sourceValue, sourceScope AM/PM/ALL, relation SAME_DAY_PM (AM only) or NEXT_DRAW, optional targetKind/targetValue. Kinds PAIR (00–99), DIGIT/TENS/ONES (0–9), DOUBLE (empty value), PARITY (EE/EO/OE/OO). Native live cutoff and separate observed/missing/pending/outside. SUCCESS_ARCHIVE period 10 or 20 confirmed draws, native pre-cutoff archive current-version tab counts; no missing-as-loss or future prediction. No changes; phone approval.";
dashboardToolV28.function.parameters.properties.view.enum.push(...analyticsViews);
Object.assign(dashboardToolV28.function.parameters.properties,{
 sourceKind:{type:"string",enum:["PAIR","DIGIT","TENS","ONES","DOUBLE","PARITY"]},sourceValue:{type:"string"},
 sourceScope:{type:"string",enum:["AM","PM","ALL"]},relation:{type:"string",enum:["SAME_DAY_PM","NEXT_DRAW"]},
 targetKind:{type:"string",enum:["PAIR","DIGIT","TENS","ONES","DOUBLE","PARITY"]},targetValue:{type:"string"},period:{type:"integer",enum:[10,20]}
});
export const dashboardToolV29=structuredClone(dashboardToolV28);
dashboardToolV29.function.description+=" HISTORY_DETAIL uses the same explicit date/session/start/end as HISTORY_ANALYSIS, with check A01–A08: native bounded historical evidence. A06 also requires stream morning/evening/combined and value one or two digits. RULE_INDEX requires offset (start 0), optional bookId; returns immutable curated book or rule labels and nextOffset. RULE_EVIDENCE requires exact bookId and ruleKey from catalog and period 10/20, native display mark or null; distinct draw/lifetime units, no weekly binary score. Retrospective only, no recommendations, owner review.";
dashboardToolV29.function.parameters.properties.view.enum.push(...detailViews);
Object.assign(dashboardToolV29.function.parameters.properties,{check:{type:"string",enum:["A01","A02","A03","A04","A05","A06","A07","A08"]},stream:{type:"string",enum:["morning","evening","combined"]},value:{type:"string"},bookId:{type:"string"},ruleKey:{type:"string"}});
export const screenDestinations=["HOME","TODAY_LEDGER","QUICK_ENTRY","AGENT_LIST","AGENT_TOTAL","AGENT_REPORT","AGENT_CLOSED","AGENT_LIMIT","CUSTOMER_LIST","CUSTOMER_HISTORY","CUSTOMER_REPORT","CUSTOMER_REVIEW","CUSTOMER_DIGITS","CUSTOMER_COMMISSION","COMMISSION_REVIEW","LIVE","WINNING","CLOSED_DAYS","HISTORY","BETTER_DATA","FORMAT_GUIDE","SETTINGS"];
export const dashboardToolV30=structuredClone(dashboardToolV29);
dashboardToolV30.function.description+=" SCREEN_HANDOFF with destination enum only prepares an owner-opened button for a native screen. No automatic open, selection, data write, edit, refresh, export, payment, or permission. For rate/profile use AGENT_LIST or CUSTOMER_LIST; for limits/closed digits/customer commission use their dedicated screens; for entry format selection use QUICK_ENTRY, format help FORMAT_GUIDE; for default settings, history recovery or backup/restore use SETTINGS. User selects account/date/session on screen and completes the native operation. Use one handoff and no draft in the same turn; report only prepared, not opened or changed.";
dashboardToolV30.function.parameters.properties.view.enum.push("SCREEN_HANDOFF");
dashboardToolV30.function.parameters.properties.destination={type:"string",enum:screenDestinations};
export const dashboardToolV37=structuredClone(dashboardToolV30);
dashboardToolV37.function.description=dashboardToolV37.function.description.replace("Explicit start/end (1–31 days)","Explicit start/end (1–366 inclusive days, including a calendar year; max 2000 account-draw rows across the scope)");
export const dashboardToolV40=structuredClone(dashboardToolV37);
dashboardToolV40.function.description+=" AGENT_ENTRY_HISTORY reads all saved entries recorded for ONE verified agent on one explicit date/session, including former customers; scope approval on phone. Returns full entry/customer count and stake plus five entry summaries (ID, customer, current parent ID, first 12 digits). Use nextOffset and snapshot for more pages. Not current-member list, not identity proof for other actions, no export or updates.";
dashboardToolV40.function.parameters.properties.view.enum.push(agentHistoryView);
export const dashboardToolV42=structuredClone(dashboardToolV40);
dashboardToolV42.function.description+=" COMMISSION_DETAIL reads the native recorded agent net commission review for 1–31 days with optional verified customer/session; owner scope approval. Returns full totals and five customer-draw rows (confirmed rebate or null, net or null, orphan/conflict). Repeat offset and snapshot for next page; unconfirmed is not paid; no write.";
dashboardToolV42.function.parameters.properties.view.enum.push(commissionDetailView);
export const dashboardToolV43=structuredClone(dashboardToolV42);
dashboardToolV43.function.description+=" AGENT_DRAW_REPORT reads the active native agent report for one verified agent/date/session, reportMode BEFORE or AFTER. Heading uses recorded agent entries; rows use all recorded agents for CURRENT customers (including zero). Do not sum heading and rows or equate their scopes. BEFORE numbers are provisional display, AFTER pending hides all financials until saved winner. Five rows per page; repeat nextOffset and snapshot. Owner approval; no write.";
dashboardToolV43.function.parameters.properties.view.enum.push(agentDrawView);
dashboardToolV43.function.parameters.properties.reportMode={type:"string",enum:["BEFORE","AFTER"]};
export const dashboardToolV45=structuredClone(dashboardToolV43);
dashboardToolV45.function.description+=" CUSTOMER_DRAW_REPORT (date/session) and CUSTOMER_WEEK_REPORT (date, Monday–Friday both sessions) read native Customer Report BEFORE or AFTER; require agentId, reportMode, optional verified CURRENT customerId. Individual includes all recorded agents. Omit customerId only when explicitly all customers: daily uses recorded agent; weekly current customers across recorded agents (max 100). Pending rows are null, weekly totals cover calculated rows only; native report profitLoss is ledger display, not customer-only settlement or payment. Owner review.";
dashboardToolV45.function.parameters.properties.view.enum.push(...customerWorkspaceViews);
export const dashboardToolV46=structuredClone(dashboardToolV45);
dashboardToolV46.function.description+=" QUICK_REVIEW_DETAIL returns exact native digit scenarios and whole-scope counts for one verified agent or current customer (mixed recorded-agent customer unavailable); optional digit 00–99, otherwise all 100. Counts warning/near/full overlap. CUSTOMER_LIMIT_WARNINGS returns native exclusive 80–89/90–99/100+ alerts for current customers across recorded agents (max 100 members and 20 affected customers; otherwise request one customer). Both date/session, phone reviewed, no prediction, no mutation.";
dashboardToolV46.function.parameters.properties.view.enum.push(...quickDetailViews);
dashboardToolV46.function.parameters.properties.digit={type:"string",description:"Optional exact two-digit filter, QUICK_REVIEW_DETAIL only"};
export const dashboardToolV47=structuredClone(dashboardToolV46);
dashboardToolV47.function.description+=" QUICK_REVIEW_PLAN reads one explicitly selected native hypothetical plan, with planId low/balance/middle/growth/guaranteed/budget and lossBudget only for budget. Native example rows and monetary balance ratio, not odds, no actual transaction, no new plan generated by model. Saved winner marks a historical example. Null means native plan unavailable. Phone review.";
dashboardToolV47.function.description+=" CUSTOMER_LIMIT_WARNING_PAGE reads current-member alerts across recorded agents (max 100 current members), five affected customers per page with full count. No customerId, use nextOffset and snapshot within same turn; phone local viewing thereafter.";
dashboardToolV47.function.parameters.properties.view.enum.push("QUICK_REVIEW_PLAN",warningPageView);
dashboardToolV47.function.parameters.properties.planId={type:"string",enum:["low","balance","middle","growth","guaranteed","budget"]};
export const dashboardToolV48=structuredClone(dashboardToolV47);
dashboardToolV48.function.description+=" CUSTOMER_DIGIT_VIEW reads actual Customer Dashboard saved digit cards: date/session, verified agent, optional verified current customer (all its recorded agents), omit customer only for recorded-agent aggregate. digitFilter ALL/STAKED/EMPTY, digitSort NUMBER/STAKE_ASC/STAKE_DESC (sort applies only STAKED), optional digitSearch one/two ASCII or Myanmar digits. Full-scope total/counts, exact filtered 00–99 rows, native effective limit, usage, special/closed/saved winner. Empty is zero recorded stake, not permission to accept. Owner review; no writes.";
dashboardToolV48.function.parameters.properties.view.enum.push(customerDigitView);
Object.assign(dashboardToolV48.function.parameters.properties,{digitFilter:{type:"string",enum:["ALL","STAKED","EMPTY"]},digitSort:{type:"string",enum:["NUMBER","STAKE_ASC","STAKE_DESC"]},digitSearch:{type:"string",description:"Optional one or two digits; CUSTOMER_DIGIT_VIEW only"}});
export const dashboardToolV49=structuredClone(dashboardToolV48);
dashboardToolV49.function.description+=" HOME_WEEKLY_GRID reads the native Home Monday–Friday AM/PM grid for the week containing explicit date. includeFinancials=false for result display only; true only for explicit all-recorded-account weekly financial summary, aggregates original cell dialog across ten sessions (max 2000 recorded pairs over week). Closed, visible and saved winners kept separate; financial winnings only for matching visible/saved results. Pending is not zero; weekly confirmed amounts exclude unknown cells. Existing HOME_WEEKLY_SUMMARY gives per-cell detail. Owner review; no changes.";
dashboardToolV49.function.parameters.properties.view.enum.push(homeWeeklyGridView);
dashboardToolV49.function.parameters.properties.includeFinancials={type:"boolean",description:"HOME_WEEKLY_GRID only: false for grid; true for explicitly requested all-account financial aggregation."};
export const dashboardToolV50=structuredClone(dashboardToolV49);
dashboardToolV50.function.description+=" HISTORY_STATISTICS is the native historical Insights/Explorer/Patterns/Missing screen (distinct from A01–A08). Explicit start/end max 366 days and sourceScope AM/PM/ALL. Exact observed counts, 100 number rows with lastSeen through end (may predate start), observedDrawsSince not elapsed calendar sessions, source/conflict counts, native patterns and missing list. HISTORY_RESULT_ROWS same scope max 31 days, optional exact digit filter; full observed rows newest first. Missing history is not proof of zero or future likelihood. No prediction, owner review.";
dashboardToolV50.function.parameters.properties.view.enum.push(...historyStatisticsViews);
dashboardToolV50.function.parameters.properties.digit.description+=" Or exact two-digit filter for HISTORY_RESULT_ROWS.";
export const dashboardToolV51=structuredClone(dashboardToolV50);
dashboardToolV51.function.description+=" HISTORY_RESEARCH_EVIDENCE uses the same native retrospective query fields as HISTORY_RESEARCH; evidenceFilter ALL/MATCH/OTHER/UNAVAILABLE (MATCH/OTHER only with target). Exact source, expected slot, actually observed following row or null, native status; full query totals and 25 filtered rows/page, offset+snapshot for verified same-turn next page, local viewing thereafter. HISTORY_RESEARCH_AUDIT audits all reconciled research input, not upstream provider conflicts; view alone for totals or optional start/end max 31 days for unverified scheduled-open slots. Unverified is not proof of a held draw. Owner review, never predictive advice.";
dashboardToolV51.function.parameters.properties.view.enum.push(...researchDetailViews);
dashboardToolV51.function.parameters.properties.evidenceFilter={type:"string",enum:["ALL","MATCH","OTHER","UNAVAILABLE"]};
export const dashboardToolV52=structuredClone(dashboardToolV51);
dashboardToolV52.function.description+=" SUCCESS_DRAW_HISTORY (period 10 or 20) lists confirmed past draws with archive availability and native tab counts; SUCCESS_DRAW_DETAIL (exact date, session, successTab CURRENT/BORN/MATH; optional exact archived ruleKey) reads completed pre-cutoff evidence only. Historical record, not a current formula or recommendation; no discovery/capture.";
dashboardToolV52.function.parameters.properties.view.enum.push(...successDetailViews);
dashboardToolV52.function.parameters.properties.successTab={type:"string",enum:["CURRENT","BORN","MATH"]};
export const dashboardToolV54=structuredClone(dashboardToolV52);
dashboardToolV54.function.parameters.properties.view.enum.push(...Object.keys(extended));
dashboardToolV54.function.parameters.properties.date.description=
 "Required with session for AGENT_PROFILE and CUSTOMER_PROFILE. Supply the requested YYYY-MM-DD, including when it is today. Do not guess missing dates.";
dashboardToolV54.function.parameters.properties.view.description=
 "AGENT_PROFILE returns BOTH မူလပေါက်ကြေးနှုန်း (profileRate) and ပွဲအတွက် ပေါက်ကြေးနှုန်း (payoutRate) for an agent, date and session. TERMS omits profileRate. CUSTOMER_PROFILE compares commissions.";
dashboardToolV54.function.parameters.properties.digit.description+=" Required for AGENT_DIGIT_GROUPS. Optional for QUICK_REVIEW_ALL_AGENTS.";
dashboardToolV54.function.description+=
 " AGENT_PROFILE and CUSTOMER_PROFILE compare profile and draw rates (verified agentId, date/session, customerId only for customer)."+
 " AGENT_DIGIT_GROUPS: one digit, date/session, explicitly all current agents, no IDs."+
 " QUICK_REVIEW_ALL_AGENTS only for explicit customer-wide requests including previous agents: both verified IDs, date/session, optional digit; current limits, hypothetical only."+
 " HISTORY_LONG_STATISTICS like HISTORY_STATISTICS up to 3653 days. HISTORY_RESEARCH_ALL like HISTORY_RESEARCH without dates for explicit all-history summary."+
 " SUCCESS_RANKING: top five past rules over period 10 or 20 confirmed draws, omit period only for explicit lifetime. No predictions or edits.";
export const dashboardToolV55=structuredClone(dashboardToolV54);
dashboardToolV55.function.parameters.properties.view.enum.push("SMART_IMPORT");
Object.assign(dashboardToolV55.function.parameters.properties,{
 sourceApp:{type:"string",enum:["VIBER","MESSENGER"]},chatName:{type:"string",minLength:1,maxLength:200}
});
dashboardToolV55.function.description+=" SMART_IMPORT requires current verified agentId and customerId, date, session, sourceApp and exact user-provided chatName. Existing count only. No capture or save.";
function validExtended(a){
 if(!exact(a,actionFields(a)))return false;
 switch(a.view){
  case "AGENT_PROFILE":case "CUSTOMER_PROFILE":
   return validQuickDetail({...a,view:"QUICK_REVIEW_DETAIL"});
  case "AGENT_DIGIT_GROUPS":
   return digit(a.digit)&&["MORNING","EVENING"].includes(a.session)&&validReportAction({agentId:"1",view:"REPORT",start:a.date,end:a.date,session:a.session});
  case "QUICK_REVIEW_ALL_AGENTS":
   return Object.hasOwn(a,"customerId")&&validQuickDetail({...a,view:"QUICK_REVIEW_DETAIL"});
  case "HISTORY_LONG_STATISTICS":
   return validHistoryStatistics({...a,view:"HISTORY_STATISTICS",end:a.start})&&
    validHistoryStatistics({...a,view:"HISTORY_STATISTICS",start:a.end})&&
    validReportAction({agentId:"1",view:"REPORT",start:a.start,end:a.end},3653);
  case "HISTORY_RESEARCH_ALL":
   return validResearchCriteria(a);
  case "SUCCESS_RANKING":return !Object.hasOwn(a,"period")||[10,20].includes(a.period);
  default:return false;
 }
}
export function validDashboardAction(a,quick=false,inventory=false,period=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false){
 if(a?.view==="SMART_IMPORT")return inventory==="smartImport"&&exact(a,actionFields(a))&&
   ["VIBER","MESSENGER"].includes(a.sourceApp)&&typeof a.chatName==="string"&&a.chatName===a.chatName.trim()&&
   a.chatName.length>0&&a.chatName.length<=200&&!/[\x00-\x1f\x7f-\x9f\u202a-\u202e\u2066-\u2069]/.test(a.chatName)&&
   ["MORNING","EVENING"].includes(a.session)&&validStatementAction({agentId:a.agentId,customerId:a.customerId,start:a.date,end:a.date,session:a.session})&&
   [1,2,3,4,5].includes(new Date(a.date+"T00:00:00Z").getUTCDay());
 if(inventory==="smartImport")inventory="extendedViews";
 if(isExtended(a))return inventory==="extendedViews"&&validExtended(a);
 if(inventory==="extendedViews")inventory="successDetail";
 if(successDetailViews.includes(a?.view))return inventory==="successDetail"&&validSuccessDetail(a);
 if(researchDetailViews.includes(a?.view))return ["researchDetail","successDetail"].includes(inventory)&&validResearchDetail(a);
 if(historyStatisticsViews.includes(a?.view))return ["historyStats","researchDetail","successDetail"].includes(inventory)&&validHistoryStatistics(a);
 if(a?.view===homeWeeklyGridView)return ["homeGrid","historyStats","researchDetail","successDetail"].includes(inventory)&&validHomeWeeklyGrid(a);
 if(a?.view===customerDigitView)return ["digitView","homeGrid","historyStats","researchDetail","successDetail"].includes(inventory)&&validCustomerDigit(a);
 if(a?.view===warningPageView)return ["quickPlan","digitView","homeGrid","historyStats","researchDetail","successDetail"].includes(inventory)&&validWarningPage(a);
 if(a?.view==="QUICK_REVIEW_PLAN"){
  if(!["quickPlan","digitView","homeGrid","historyStats","researchDetail","successDetail"].includes(inventory)||!exact(a,actionFields(a))||!dashboardToolV47.function.parameters.properties.planId.enum.includes(a.planId)||
     (a.planId==="budget")!==Object.hasOwn(a,"lossBudget")||Object.hasOwn(a,"lossBudget")&&!money(a.lossBudget))return false;
  const {planId,lossBudget,...rest}=a;
  return validQuickDetail({...rest,view:"QUICK_REVIEW_DETAIL"});
 }
 if(quickDetailViews.includes(a?.view))return ["quickDetail","quickPlan","digitView","homeGrid","historyStats","researchDetail","successDetail"].includes(inventory)&&validQuickDetail(a);
 if(customerWorkspaceViews.includes(a?.view))return ["customerReport","quickDetail","quickPlan","digitView","homeGrid","historyStats","researchDetail","successDetail"].includes(inventory)&&validCustomerWorkspace(a);
 if(a?.view===agentDrawView)return ["drawReport","customerReport","quickDetail","quickPlan","digitView","homeGrid","historyStats","researchDetail","successDetail"].includes(inventory)&&validAgentDraw(a);
 if(a?.view===commissionDetailView)return ["commissionDetail","drawReport","customerReport","quickDetail","quickPlan","digitView","homeGrid","historyStats","researchDetail","successDetail"].includes(inventory)&&validCommissionDetail(a);
 if(a?.view===agentHistoryView)return ["history","commissionDetail","drawReport","customerReport","quickDetail","quickPlan","digitView","homeGrid","historyStats","researchDetail","successDetail"].includes(inventory)&&validAgentHistory(a);
 if(a?.view==="SCREEN_HANDOFF")return handoff&&exact(a,["view","destination"])&&screenDestinations.includes(a.destination);
 if(a&&detailViews.includes(a.view))return details&&validDetailAction(a);
 if(a&&analyticsViews.includes(a.view))return analytics&&validAnalyticsAction(a);
 if(a&&settingsViews.includes(a.view))return settings&&validSettingsAction(a);
 if(a&&drawOverviewViews.includes(a.view))return overview&&validDrawOverviewAction(a);
 if(a?.view==="HOME_COMMISSION")return operations&&exact(a,["view","date"])&&validReportAction({agentId:"1",start:a.date,end:a.date,view:"REPORT"});
 if(a&&periodViews.includes(a.view))return period&&validPeriodAction(a,period==="year");
 if(a&&inventoryViews.includes(a.view)){
  if(!inventory||!exact(a,inventoryFields(a))||Object.hasOwn(a,"afterId")&&!id(a.afterId)||Object.hasOwn(a,"agentId")&&!id(a.agentId))return false;
  if(a.view==="AGENT_LIST")return true;
  if(a.view==="CUSTOMER_LIST")return id(a.agentId);
  return ["MORNING","EVENING"].includes(a.session)&&validReportAction({agentId:a.agentId??"1",start:a.date,end:a.date,session:a.session,view:"REPORT"});
 }
 if(!a||!exact(a,actionFields(a))||!(quick?["TOTALS","TERMS","QUICK_REVIEW"]:["TOTALS","TERMS"]).includes(a.view)||!["MORNING","EVENING"].includes(a.session))return false;
 if(Object.hasOwn(a,"lossBudget")&&(a.view!=="QUICK_REVIEW"||!money(a.lossBudget)))return false;
 const b={agentId:a.agentId,start:a.date,end:a.date,session:a.session};
 return Object.hasOwn(a,"customerId")?validStatementAction({...b,customerId:a.customerId}):validReportAction({...b,view:"REPORT"});
}
export function verifiedDashboard(steps,a){
 if(["HISTORY_RESEARCH_ALL","HISTORY_LONG_STATISTICS","SUCCESS_RANKING","AGENT_DIGIT_GROUPS"].includes(a.view))return true;
 if(["SMART_IMPORT","CUSTOMER_PROFILE","QUICK_REVIEW_ALL_AGENTS"].includes(a.view))return verifiedCustomerWorkspace(steps,a);
 if(successDetailViews.includes(a.view))return true;
 if(researchDetailViews.includes(a.view))return a.view!==researchEvidenceView||verifiedResearchPage(steps,a);
 if(historyStatisticsViews.includes(a.view))return true; // Historical scope reviewed on phone.
 if(a.view===homeWeeklyGridView)return true; // Explicit whole-week scope checked on phone.
 if(a.view===customerDigitView)return verifiedCustomerWorkspace(steps,a);
 if(a.view===warningPageView)return verifiedAgent(steps,a)&&verifiedWarningPage(steps,a);
 if(a.view==="QUICK_REVIEW_PLAN"||quickDetailViews.includes(a.view))return verifiedCustomerWorkspace(steps,a);
 if(customerWorkspaceViews.includes(a.view))return verifiedCustomerWorkspace(steps,a);
 if(a.view===agentDrawView)return verifiedAgent(steps,a)&&verifiedAgentDrawPage(steps,a);
 if(a.view===commissionDetailView)return verifiedCommissionPage(steps,a)&&(Object.hasOwn(a,"customerId")?verifiedPair(currentMatches(steps),a):verifiedAgent(steps,a));
 if(a.view===agentHistoryView)return verifiedAgent(steps,a)&&verifiedAgentHistoryPage(steps,a);
 if(a.view==="SCREEN_HANDOFF")return true;
 if(detailViews.includes(a.view)||analyticsViews.includes(a.view))return true;
 if(settingsViews.includes(a.view))return true;
 if(drawOverviewViews.includes(a.view))return verifiedDrawOverviewPage(steps,a);
 if(a.view==="HOME_COMMISSION")return true; // Explicit all-account scope checked on phone.
 if(periodViews.includes(a.view))return verifiedPeriodPage(steps,a)&&
  (a.view==="AGENT_PERIOD"&&!Object.hasOwn(a,"agentId")|| (Object.hasOwn(a,"customerId")?verifiedPair(currentMatches(steps),a):verifiedAgent(steps,a)));

 if(inventoryViews.includes(a.view)&&!Object.hasOwn(a,"agentId"))return a.view!=="CUSTOMER_LIST";

 return Object.hasOwn(a,"customerId")?verifiedPair(currentMatches(steps),a):verifiedAgent(steps,a);
}
const rows=(r,positive=false)=>Array.isArray(r)&&r.length<=100&&r.every((x,i)=>exact(x,["digit","amount"])&&digit(x.digit)&&
 money(x.amount)&&(!positive||x.amount!=="0")&&(!i||r[i-1].digit<x.digit));
const nullableMoney=x=>x===null||money(x);
const limits=x=>exact(x,["all","special"])&&nullableMoney(x.all)&&rows(x.special);
const base=["scope","status","action","observedAt"];
const signed=x=>typeof x==="string"&&/^(0|-?[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)>=-9223372036854775808n&&BigInt(x)<=9223372036854775807n;
const count=x=>Number.isInteger(x)&&x>=0&&x<=100;
const metrics=r=>signed(r.best)&&signed(r.worst)&&money(r.worstLoss)&&BigInt(r.best)>=BigInt(r.worst)&&
 BigInt(r.worstLoss)===(BigInt(r.worst)<0n?-BigInt(r.worst):0n)&&
 [r.profitCount,r.lossCount,r.equalCount].every(count)&&r.profitCount+r.lossCount+r.equalCount===100&&
 (r.profitCount>0)===(BigInt(r.best)>0n)&&(r.lossCount>0)===(BigInt(r.worst)<0n);
const metricKeys=["best","worst","worstLoss","profitCount","lossCount","equalCount"];
const sortedDigits=r=>Array.isArray(r)&&r.length<=100&&r.every((x,i)=>digit(x)&&(!i||r[i-1]<x));
const plan=(p,stake,ids)=>exact(p,["id","upstreamTotal","keptCash","hedgeCount",...metricKeys])&&ids.includes(p.id)&&
 money(p.upstreamTotal)&&money(p.keptCash)&&BigInt(p.upstreamTotal)+BigInt(p.keptCash)===BigInt(stake)&&
 count(p.hedgeCount)&&metrics(p);
function quickPlanResult(r,a){
 if(!exact(r,[...base,"scopeKind","baseline","currentRate","savedRates","savedWinner","selectedPlan"])||
    r.scopeKind!==(Object.hasOwn(a,"customerId")?"CURRENT_CUSTOMER_RECORDED_AGENT":"RECORDED_AGENT")||
    !(r.savedWinner===null||digit(r.savedWinner)))return false;
 const p=r.selectedPlan,b=r.baseline;
 // Reuse the exact legacy plan and baseline validator, without inventing any plan.
 let summary=null;
 if(p!==null){
  if(!exact(p,["id","upstreamTotal","keptCash","hedgeCount",...metricKeys,"balanceRatio","rows"])||
     !(p.id===a.planId||a.planId==="guaranteed"&&p.id==="none")||
     typeof p.balanceRatio!=="string"||!/^\d{1,3}\.\d : \d{1,3}\.\d$/.test(p.balanceRatio)||
     !Array.isArray(p.rows)||p.rows.length!==p.hedgeCount||p.rows.length>100)return false;
  const {rows,balanceRatio,...rest}=p;summary=rest;
  if(!rows.every((h,i)=>exact(h,["digit","amount","originalStake"])&&digit(h.digit)&&(!i||rows[i-1].digit<h.digit)&&money(h.amount)&&h.amount!=="0"&&
       money(h.originalStake)&&BigInt(h.amount)%50n===0n&&BigInt(h.amount)<=BigInt(h.originalStake))||
     !money(p.upstreamTotal)||rows.reduce((n,h)=>n+BigInt(h.amount),0n)!==BigInt(p.upstreamTotal))return false;
  const [left,right]=balanceRatio.split(" : ").map(v=>Number(v)*10);
  if(left<0||right<0||Math.abs(left+right-1000)>0.00001)return false;
 }
 if(summary!==null){
  if(!money(b?.stake)||p.rows.reduce((n,h)=>n+BigInt(h.originalStake),0n)>BigInt(b.stake)||!signed(p.best)||!money(p.worstLoss))return false;
  const profit=Math.max(0,Number(p.best)),loss=Number(p.worstLoss);
  const expected=profit+loss===0?50:profit*100/(profit+loss);
  if(Math.abs(Number(p.balanceRatio.split(" : ")[0])-expected)>0.050000001)return false;
  if(p.id==="none"&&(p.upstreamTotal!=="0"||p.hedgeCount!==0||metricKeys.some(k=>p[k]!==b[k])))return false;
 }
 const guaranteed=a.planId==="guaranteed"?summary:null;
 return quickResult({scope:r.scope,status:r.status,action:r.action,observedAt:r.observedAt,baseline:b,currentRate:r.currentRate,savedRates:r.savedRates,
 missingRate:r.currentRate==="0",alreadyGuaranteed:guaranteed?.id==="none",plans:summary&&!["budget","guaranteed"].includes(a.planId)?[summary]:[],
 guaranteed,budgetPlan:a.planId==="budget"?summary:null},a);
}
function quickResult(r,a){
 if(!exact(r,[...base,"baseline","currentRate","savedRates","missingRate","alreadyGuaranteed","plans","guaranteed","budgetPlan"]))return false;
 const b=r.baseline;
 if(!exact(b,["stake","covered","riskDigits",...metricKeys])||!money(b.stake)||!count(b.covered)||!metrics(b)||
  !sortedDigits(b.riskDigits)||b.riskDigits.length>b.covered||!money(r.currentRate)||
  !Array.isArray(r.savedRates)||r.savedRates.length>100||!r.savedRates.every((x,i)=>money(x)&&(!i||BigInt(r.savedRates[i-1])<BigInt(x)))||
  r.missingRate!==(r.currentRate==="0")||typeof r.alreadyGuaranteed!=="boolean"||
  !Array.isArray(r.plans)||r.plans.length>4||!r.plans.every(p=>plan(p,b.stake,["low","balance","middle","growth"]))||
  new Set(r.plans.map(p=>p.id)).size!==r.plans.length)return false;
 if(r.guaranteed!==null&&(!plan(r.guaranteed,b.stake,["none","guaranteed"])||BigInt(r.guaranteed.worst)<=0n))return false;
 if(r.alreadyGuaranteed!==(r.guaranteed?.id==="none")||r.alreadyGuaranteed&&BigInt(b.worst)<=0n)return false;
 if(r.budgetPlan!==null&&(!Object.hasOwn(a,"lossBudget")||!plan(r.budgetPlan,b.stake,["budget"])||BigInt(r.budgetPlan.worstLoss)>BigInt(a.lossBudget)))return false;
 if((r.missingRate||b.stake==="0")&&(r.plans.length||r.guaranteed!==null||r.budgetPlan!==null))return false;
 return true;
}
const label=x=>typeof x==="string"&&x.trim().length>0&&new TextEncoder().encode(x).length<=180&&!/[\x00-\x1f\x7f]/.test(x);
const nonnegativeCount=x=>Number.isInteger(x)&&x>=0&&x<=2147483647;
function inventoryResult(r,a){
 if(a.view==="AGENT_DIGIT_LEDGER"||a.view==="AGENT_DIGIT_GROUPS"){
  if(!exact(r,[...base,"agents","digits","stake","allocatedCommission"])||!money(r.stake)||!money(r.allocatedCommission)||
   !Array.isArray(r.agents)||r.agents.length>20||!Array.isArray(r.digits)||r.digits.length>100)return false;
  if(Object.hasOwn(a,"agentId")&&(r.agents.length!==1||r.agents[0]?.id!==a.agentId))return false;
  if(!r.agents.every((x,i)=>exact(x,["id","name","stake","allocatedCommission"])&&id(x.id)&&label(x.name)&&money(x.stake)&&money(x.allocatedCommission)&&
    BigInt(x.allocatedCommission)<=BigInt(x.stake)&&(!i||BigInt(r.agents[i-1].id)<BigInt(x.id))))return false;
  if(!r.digits.every((x,i)=>exact(x,["digit","amount","allocatedCommission"])&&digit(x.digit)&&money(x.amount)&&money(x.allocatedCommission)&&
    BigInt(x.allocatedCommission)<=BigInt(x.amount)&&(!i||r.digits[i-1].digit<x.digit)))return false;
  const sum=(rows,key)=>rows.reduce((n,x)=>n+BigInt(x[key]),0n);
  return sum(r.agents,"stake")===BigInt(r.stake)&&sum(r.digits,"amount")===BigInt(r.stake)&&
   sum(r.agents,"allocatedCommission")===BigInt(r.allocatedCommission)&&sum(r.digits,"allocatedCommission")===BigInt(r.allocatedCommission);
 }
 if(!exact(r,[...base,"totalCount","items","nextAfterId"])||!nonnegativeCount(r.totalCount)||!Array.isArray(r.items)||r.items.length>10||r.items.length>r.totalCount)return false;
 const agent=a.view==="AGENT_LIST";
 const keys=agent?["id","name","profileRate","customerCount"]:["id","name"];
 if(!r.items.every((x,i)=>exact(x,keys)&&id(x.id)&&label(x.name)&&BigInt(x.id)>BigInt(a.afterId??"0")&&
   (!i||BigInt(r.items[i-1].id)<BigInt(x.id))&&(!agent||money(x.profileRate)&&nonnegativeCount(x.customerCount))))return false;
 if(!Object.hasOwn(a,"afterId")&&(r.items.length!==Math.min(10,r.totalCount)|| (r.nextAfterId===null)!==(r.totalCount<=10)))return false;
 return r.nextAfterId===null||r.items.length===10&&r.totalCount>10&&r.nextAfterId===r.items.at(-1).id;
}
function homeCommissionResult(r){
 const metrics=["morning","evening","dayTotal","throughTotal"];
 if(!exact(r,[...base,"gross","net","rows","unconfirmed","conflicts","orphans","closedDate"])||
    !exact(r.gross,metrics)||!exact(r.net,metrics)||!metrics.every(k=>money(r.gross[k])&&nullableMoney(r.net[k]))||
    ![r.rows,r.unconfirmed,r.conflicts,r.orphans].every(nonnegativeCount)||
    [r.unconfirmed,r.conflicts,r.orphans].some(n=>n>r.rows)||typeof r.closedDate!=="boolean")return false;
 const {gross:g,net:n}=r;
 if(BigInt(g.morning)+BigInt(g.evening)!==BigInt(g.dayTotal)||BigInt(g.dayTotal)>BigInt(g.throughTotal))return false;
 if((n.morning===null||n.evening===null)!==(n.dayTotal===null)||
    n.dayTotal!==null&&BigInt(n.morning)+BigInt(n.evening)!==BigInt(n.dayTotal)||
    n.dayTotal===null&&n.throughTotal!==null||
    metrics.some(k=>n[k]!==null&&BigInt(n[k])>BigInt(g[k]))||
    n.throughTotal!==null&&n.dayTotal!==null&&BigInt(n.dayTotal)>BigInt(n.throughTotal))return false;
 if(r.rows===0&&(metrics.some(k=>g[k]!=="0"||n[k]!=="0")))return false;
 return true;
}
function validateExtended(r,a){
 switch(a.view){
  case "AGENT_PROFILE":return exact(r,[...base,"agentName","profileRate","payoutRate","customerCount"])&&
    label(r.agentName)&&money(r.profileRate)&&nullableMoney(r.payoutRate)&&nonnegativeCount(r.customerCount);
  case "CUSTOMER_PROFILE":{
   const bps=x=>Number.isInteger(x)&&x>=0&&x<=10000;
   return exact(r,[...base,"agentName","customerName","profileBps","commissionBps"])&&
    label(r.agentName)&&label(r.customerName)&&bps(r.profileBps)&&(r.commissionBps===null||bps(r.commissionBps));
  }
  case "AGENT_DIGIT_GROUPS":return inventoryResult(r,a)&&r.digits.every(d=>d.digit===a.digit);
  case "QUICK_REVIEW_ALL_AGENTS":return validateQuickDetail(r,a);
  case "HISTORY_LONG_STATISTICS":return validateHistoryStatistics(r,a);
  case "HISTORY_RESEARCH_ALL":return validateAnalyticsResult(r,a);
  case "SUCCESS_RANKING":return exact(r,[...base,"analytics"])&&validRanking(r.analytics,a);
  default:return false;
 }
}
function validRanking(x,a){
 const within=(n,max)=>Number.isInteger(n)&&n>=0&&n<=max;
 if(!exact(x,["confirmedInWindow","scoredDraws","leaders"])||!within(x.confirmedInWindow,a.period??24000)||
    !within(x.scoredDraws,Math.min(12000,x.confirmedInWindow))||!Array.isArray(x.leaders)||x.leaders.length>5)return false;
 const text=s=>typeof s==="string"&&s.trim().length>0&&s.length<=240&&!/[\x00-\x1f\x7f-\x9f]/.test(s);
 const ids=new Set();
 return x.leaders.every((v,i)=>{
  if(!exact(v,["id","name","tab","criterion","correct","evaluated","percent","streak","pairCount"])||
     !text(v.id)||!text(v.name)||ids.has(v.id)||!["CURRENT","BORN","MATH"].includes(v.tab)||!v.id.startsWith(v.tab+":")||
     !["PAIR","LONE","WAM","BREAK"].includes(v.criterion)||!within(v.evaluated,x.scoredDraws)||v.evaluated<3||
     !within(v.correct,v.evaluated)||!within(v.streak,v.correct)||!within(v.pairCount,100)||
     (v.correct===v.evaluated&&v.streak!==v.correct)||v.percent!==Math.floor(100*v.correct/v.evaluated))return false;
  ids.add(v.id);
  const p=x.leaders[i-1];
  return !p||(p.percent-v.percent||p.evaluated-v.evaluated||p.streak-v.streak||(p.id<v.id?1:-1))>0;
 });
}
export function validateDashboardResult(r,a,quick=false,inventory=false,period=false,operations=false,overview=false,settings=false,analytics=false,details=false,handoff=false){
 if(!validDashboardAction(a,quick,inventory,period,operations,overview,settings,analytics,details,handoff)||r?.scope!=="dashboard_detail")return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 if(r.status!=="ok"||!validDashboardAction(r.action,quick,inventory,period,operations,overview,settings,analytics,details,handoff)||!actionFields(a).every(k=>a[k]===r.action[k])||actionFields(a).length!==actionFields(r.action).length||
 Object.hasOwn(a,"customerId")!==Object.hasOwn(r.action,"customerId")||!Number.isSafeInteger(r.observedAt)||r.observedAt<=0)return null;
 if(a.view==="SMART_IMPORT")return exact(r,[...base,"existingCount"])&&nonnegativeCount(r.existingCount)&&r.existingCount<=2000?r:null;
 if(isExtended(a))return validateExtended(r,a)?r:null;
 if(successDetailViews.includes(a.view))return validateSuccessDetail(r,a)?r:null;
 if(researchDetailViews.includes(a.view))return validateResearchDetail(r,a)?r:null;
 if(historyStatisticsViews.includes(a.view))return validateHistoryStatistics(r,a)?r:null;
 if(a.view===homeWeeklyGridView)return validateHomeWeeklyGrid(r,a)?r:null;
 if(a.view===customerDigitView)return validateCustomerDigit(r,a)?r:null;
 if(a.view===warningPageView)return validateWarningPage(r,a)?r:null;
 if(a.view==="QUICK_REVIEW_PLAN")return quickPlanResult(r,a)?r:null;
 if(quickDetailViews.includes(a.view))return validateQuickDetail(r,a)?r:null;
 if(customerWorkspaceViews.includes(a.view))return validateCustomerWorkspace(r,a)?r:null;
 if(a.view===agentDrawView)return validateAgentDraw(r,a)?r:null;
 if(a.view===commissionDetailView)return validateCommissionDetail(r,a)?r:null;
 if(a.view===agentHistoryView)return validateAgentHistory(r,a)?r:null;
 if(a.view==="SCREEN_HANDOFF")return exact(r,[...base,"handoff"])&&r.handoff===a.destination?r:null;
 if(detailViews.includes(a.view))return validateDetailResult(r,a)?r:null;
 if(analyticsViews.includes(a.view))return validateAnalyticsResult(r,a)?r:null;
 if(settingsViews.includes(a.view))return validateSettingsResult(r,a)?r:null;
 if(drawOverviewViews.includes(a.view))return validateDrawOverviewResult(r,a)?r:null;
 if(a.view==="HOME_COMMISSION")return homeCommissionResult(r)?r:null;
 if(periodViews.includes(a.view))return validatePeriodResult(r,a)?r:null;
 if(inventoryViews.includes(a.view))return inventoryResult(r,a)?r:null;
 if(a.view==="QUICK_REVIEW")return quickResult(r,a)?r:null;
 if(a.view==="TOTALS")return exact(r,[...base,"digits","stake"])&&rows(r.digits,true)&&money(r.stake)&&
 r.digits.reduce((n,x)=>n+BigInt(x.amount),0n)===BigInt(r.stake)?r:null;
 const customer=Object.hasOwn(a,"customerId");
 return exact(r,[...base,"payoutRate","closed","agentLimits",...(customer?["commissionBps","customerLimits"]:[])])&&
 nullableMoney(r.payoutRate)&&Array.isArray(r.closed)&&r.closed.length<=100&&r.closed.every((x,i)=>digit(x)&&(!i||r.closed[i-1]<x))&&limits(r.agentLimits)&&
 (!customer||limits(r.customerLimits)&&(r.commissionBps===null||Number.isInteger(r.commissionBps)&&r.commissionBps>=0&&r.commissionBps<=10000))?r:null;
}
