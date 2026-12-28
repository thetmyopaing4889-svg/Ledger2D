import {dashboardHelp,dashboardOverview} from "./dashboard-guide.mjs";
// Gateway-only discovery. Group selection changes advertised schemas, never native authority.
const core=["search_cherry","search_chat_history","read_working_context","read_directory_identity","list_cherry_tools"];
export const groups=Object.freeze({
 reports:Object.freeze(["read_agent_report","read_customer_statement","read_session_summary"]),
 dashboard:Object.freeze(["read_dashboard_detail"]),
 entries:Object.freeze(["prepare_entry_draft","prepare_entry_batch","read_entry_candidates","prepare_entry_mutation"]),
 profiles:Object.freeze(["prepare_directory_profile","read_directory_count"]),
 exports:Object.freeze(["read_entry_candidates","prepare_voucher","prepare_agent_settlement","prepare_customer_settlement"]),
 settings:Object.freeze(["prepare_commission_change","prepare_payout_change","prepare_session_rule_change"]),
 results:Object.freeze(["read_saved_draw","read_draw_calendar"]),
 compound:Object.freeze(["run_cherry_compound"])
});
export const discoveryTool=Object.freeze({type:"function",function:{name:"list_cherry_tools",description:"Load tool definitions by task group: reports (agent/customer/session statements), dashboard (dashboard detail, totals, inventory, analysis, history, period, app handoff), entries (draft/edit/delete/list), profiles (create/rename/count), exports (voucher and settlement preview), settings (commission/payout/limits), results (stored draw/calendar), compound (bounded multi-read). Choose ONE group string per call. Read existing default/draw rates via dashboard. Settings are changes only; loading does not execute or approve actions.",parameters:{type:"object",properties:{group:{type:"string",enum:Object.keys(groups)}},required:["group"],additionalProperties:false}}});
// Gemma may emit several known groups in one discovery. This loads schemas
// only. Every later call still passes the normal action and grant checks.
const names = group => Array.isArray(group) ? group : [group];
function validGroup(group){
 const list=names(group);
 return list.length>=1&&list.length<=3&&new Set(list).size===list.length&&
  list.every(x=>typeof x==="string"&&Object.hasOwn(groups,x));
}
const compactDiscovery={type:"function",function:{name:"list_cherry_tools",
 description:"Use visible tools directly, including profile creation and counts. Optionally request dashboard help by view. Load other groups for reports (agent/customer/session), entries (draft/edit/delete/list), exports (voucher/settlement previews), settings (commission/payout/limits changes), results (draw/calendar), compound (multi-read). Loading never executes or approves actions.",
 parameters:{type:"object",properties:{
  group:{type:"string",enum:Object.keys(groups).filter(g=>g!=="profiles")},
  view:{type:"string",description:"Optional dashboard view from read_dashboard_detail for detailed requirements and constraints."}
 },required:["group"],additionalProperties:false}}};
export function validDiscovery(a,viewHelp=false){
 if(viewHelp&&a?.group==="dashboard"&&Object.hasOwn(a,"view")&&Object.keys(a).length===2)
  return !!dashboardHelp(a.view);

 return a!==null&&typeof a==="object"&&!Array.isArray(a)&&Object.keys(a).length===1&&Object.hasOwn(a,"group")&&validGroup(a.group);
}
// The same v55 menu for every language, provider and task. Keep the legacy
// slots stable. All other definitions remain discoverable during the turn.
const common=["read_directory_count","prepare_directory_profile","read_dashboard_detail"];
const resumable=["read_directory_identity","read_directory_count","read_dashboard_detail"];
export function nativeArgs(name,args,modelLed){
 if(!modelLed||!resumable.includes(name)||!args||typeof args!=="object"||Array.isArray(args)||
    !Object.hasOwn(args,"continueAfterRead")||typeof args.continueAfterRead!=="boolean")return args;
 const {continueAfterRead,...action}=args;
 return action;
}
export function loadedTool(steps,name,modelLed=false){
 if(modelLed&&common.includes(name))return true;
 return core.includes(name)||steps.some(s=>s.scope==="catalogue"&&validDiscovery(s.action)&&names(s.action.group).some(g=>groups[g].includes(name)));
}
export function selectTools(full,steps,modelLed=false,compact=false){
 const visible=full.filter(t=>loadedTool(steps,t.function.name,modelLed));
 if(modelLed){
  const rank=t=>core.includes(t.function.name)?0:common.includes(t.function.name)?1:2;
  visible.sort((a,b)=>rank(a)-rank(b));
 }
 return visible.map(t=>{
  const f=t.function;
  if(f.name==="list_cherry_tools")return compact&&modelLed?compactDiscovery:discoveryTool;
  if(!modelLed||!resumable.includes(f.name))return t;
  const properties={...f.parameters.properties,continueAfterRead:{type:"boolean",
   description:"Set true to see this result and continue reasoning, e.g. for other tasks, analysis, explanation or comparisons. Omit for simple direct facts."}};
  const overview=compact&&f.name==="read_dashboard_detail"?{description:dashboardOverview}:{};
  return {...t,function:{...f,...overview,parameters:{...f.parameters,properties}}};
 });
}
export function discoveryResult(full,a,compact=false){
 const dashboard=full.find(t=>t.function.name==="read_dashboard_detail");
 if(!validDiscovery(a,dashboard?.function.parameters.properties.view.enum.includes("SMART_IMPORT")))throw Error("invalid_discovery");
 if(compact&&a.group==="dashboard"&&!a.view)return {group:a.group,loaded:[],execution:false,
  guidance:"read_dashboard_detail is already available. Specify view for its full constraints. For default and draw rate comparison use AGENT_PROFILE with verified agentId, date and session. For period totals use AGENT_PERIOD or CUSTOMER_PERIOD with explicit start/end and breakdown. Use saved results for historical facts only."};
 if(a.view)return {group:a.group,view:a.view,guidance:dashboardHelp(a.view),loaded:[],execution:false};
 return {group:a.group,loaded:full.filter(t=>names(a.group).some(g=>groups[g].includes(t.function.name))).map(t=>t.function.name),execution:false};
}
