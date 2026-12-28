// For protocol 55 only. Index the existing, trusted versioned schema once.
// Section boundaries are literal schema text, never matches on the user's words.
import {dashboardToolV55} from "./dashboard-read.mjs";
const {description,parameters}=dashboardToolV55.function;
const views=parameters.properties.view.enum;
const starts=["TOTALS","QUICK_REVIEW","AGENT_LIST","AGENT_PERIOD","HOME_COMMISSION",
 "HOME_WEEKLY_SUMMARY","APP_SETTINGS","HISTORY_ANALYSIS","HISTORY_DETAIL","SCREEN_HANDOFF",
 "AGENT_ENTRY_HISTORY","COMMISSION_DETAIL","AGENT_DRAW_REPORT","CUSTOMER_DRAW_REPORT",
 "QUICK_REVIEW_DETAIL","QUICK_REVIEW_PLAN","CUSTOMER_LIMIT_WARNING_PAGE","CUSTOMER_DIGIT_VIEW",
 "HOME_WEEKLY_GRID","HISTORY_STATISTICS","HISTORY_RESEARCH_EVIDENCE","SUCCESS_DRAW_HISTORY",
 "AGENT_PROFILE","AGENT_DIGIT_GROUPS","QUICK_REVIEW_ALL_AGENTS","HISTORY_LONG_STATISTICS",
 "HISTORY_RESEARCH_ALL","SUCCESS_RANKING","SMART_IMPORT"];
const sections=new Map();
const offsets=starts.map((key,i)=>i?description.indexOf(" "+key):0);
for(let i=0;i<starts.length;i++){
 const begin=views.indexOf(starts[i]);
 const end=i+1===starts.length?views.length:views.indexOf(starts[i+1]);
 const text=description.slice(offsets[i],offsets[i+1]).trim();
 if(offsets[i]<0||begin<0||end<=begin||!text.includes(starts[i]))throw Error("dashboard section "+starts[i]);
 for(const view of views.slice(begin,end))sections.set(view,text);
}
const dependencies={
 HISTORY_DETAIL:"HISTORY_ANALYSIS",HISTORY_RESEARCH_EVIDENCE:"HISTORY_RESEARCH",
 HISTORY_RESEARCH_ALL:"HISTORY_RESEARCH",HISTORY_LONG_STATISTICS:"HISTORY_STATISTICS",
 QUICK_REVIEW_PLAN:"QUICK_REVIEW",QUICK_REVIEW_ALL_AGENTS:"QUICK_REVIEW_DETAIL",
 CUSTOMER_LIMIT_WARNING_PAGE:"CUSTOMER_LIMIT_WARNINGS"
};
export const dashboardOverview="Read native views. Use verified IDs for named accounts. Draw reads need explicit date+session. AGENT_PROFILE compares profile and draw rates (agentId,date,session); CUSTOMER_PROFILE adds customerId for commission. TERMS covers draw rate/closed digits/limits only. AGENT_LIST or CUSTOMER_LIST (agentId) page by afterId, never identity proof. Explicit all for aggregates. Periods use start,end; pages need nextOffset+snapshot. Keep current and recorded accounts separate. Pending/null unknown. No netting accounts, predictions, payments, edits or exports. QUICK_REVIEW hypothetical; history retrospective. SCREEN_HANDOFF prepares an owner-opened button only. SMART_IMPORT checks existing count only. Use list_cherry_tools(group=dashboard,view=...) for view requirements when needed.";
export function dashboardHelp(view){
 if(!sections.has(view))return null;
 const related=sections.get(dependencies[view]);
 return [related,sections.get(view)].filter(Boolean).join(" ")
  // Strip only obsolete UI instructions from the static legacy copy.
  .replace(/(?:Requires local scope approval|All views require phone approval|scope approval on phone|owner scope approval|owner approval|phone approval|owner review|phone reviewed|phone review)[.,;] ?/gi,"")
  .trim();
}
export function dashboardNotes(steps){
 const seen=new Set(steps.filter(s=>s.scope==="catalogue").map(s=>s.action?.view));
 const notes=new Set();
 for(const {scope,action} of steps){
  if(scope==="dashboard_detail"&&!seen.has(action.view))notes.add(dashboardHelp(action.view));
 }
 return notes.size?"\nDashboard interpretation (authorized reads, no extra approval): "+[...notes].join(" "):"";
}

// A bounded Dev trial can expire between POSTs. Check once per segment, never
// change the menu during a provider retry or honour a phone-supplied time.
export function guideEnabled(setting,now=Date.now()){
 if(setting==="v1")return true;
 const prefix="v1-until:";
 if(typeof setting!=="string"||!setting.startsWith(prefix))return false;
 const deadline=setting.slice(prefix.length);
 return /^[1-9][0-9]{12}$/.test(deadline)&&now<Number(deadline);
}
