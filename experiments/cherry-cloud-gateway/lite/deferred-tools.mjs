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
export const discoveryTool=Object.freeze({type:"function",function:{name:"list_cherry_tools",description:"Load tool definitions by task group: reports (agent/customer/session statements), dashboard (dashboard detail, totals, inventory, analysis, history, period, app handoff), entries (draft/edit/delete/list), profiles (create/rename/count), exports (voucher and settlement preview), settings (commission/payout/limits), results (stored draw/calendar), compound (bounded multi-read). Choose relevant groups; loading does not execute or approve actions.",parameters:{type:"object",properties:{group:{type:"string",enum:Object.keys(groups)}},required:["group"],additionalProperties:false}}});
export function validDiscovery(a){
 return a!==null&&typeof a==="object"&&!Array.isArray(a)&&Object.keys(a).length===1&&Object.hasOwn(a,"group")&&typeof a.group==="string"&&Object.hasOwn(groups,a.group);
}
export function loadedTool(steps,name){
 return core.includes(name)||steps.some(s=>s.scope==="catalogue"&&validDiscovery(s.action)&&groups[s.action.group].includes(name));
}
export function selectTools(full,steps){
 return full.filter(t=>loadedTool(steps,t.function.name)).map(t=>t.function.name==="list_cherry_tools"?discoveryTool:t);
}
export function discoveryResult(full,a){
 if(!validDiscovery(a))throw Error("invalid_discovery");
 return {group:a.group,loaded:full.filter(t=>groups[a.group].includes(t.function.name)).map(t=>t.function.name),execution:false};
}
