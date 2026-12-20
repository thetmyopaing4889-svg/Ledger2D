import {validReportAction} from "./agent-report.mjs";
import {validStatementAction} from "./customer-statement.mjs";
const exact=(v,ks)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===ks.length&&ks.every(k=>Object.hasOwn(v,k));
export const commissionTool={type:"function",function:{name:"prepare_commission_change",description:"Prepare one customer DRAW-only commission override, exact verified current agent/customer and explicit date/session and rateBasisPoints (15% = 1500, 0–10000). Native preview is shown locally; one owner confirmation recalculates that customer's entries for the one selected draw via native repository. No schedule, bulk, transferred/mixed agent, existing rebate, pending rebate export, payment, or auto-confirm. The ready result is not a save receipt. Do not claim a change until local confirmation succeeds.",parameters:{type:"object",additionalProperties:false,required:["agentId","customerId","date","session","rateBasisPoints"],properties:{agentId:{type:"string"},customerId:{type:"string"},date:{type:"string"},session:{type:"string",enum:["MORNING","EVENING"]},rateBasisPoints:{type:"integer",minimum:0,maximum:10000}}}}};
export const commissionToolV32=structuredClone(commissionTool);
commissionToolV32.function.description="Prepare one customer's commission change after verified current agent/customer and explicit date/session and rateBasisPoints (15% = 1500). Omit mode for one DRAW override only; mode FORWARD schedules the normal rate starting at explicit current/future draw, and may recalculate already entered future rows while preserving later schedules and draw overrides except starting draw. Clarify which intent if uncertain. One local owner confirmation, no bulk, transferred/mixed agents, existing rebate, pending rebate export, or auto-confirm. Ready is not saved.";
commissionToolV32.function.parameters.properties.mode={type:"string",enum:["FORWARD"]};
export const commissionToolV33=structuredClone(commissionToolV32);
commissionToolV33.function.description="Prepare a commission change. One verified current customer: omit mode for selected DRAW, FORWARD for normal rate starting on selected current/future draw. Explicit ALL current customers under ONE verified agent: omit customerId and use BULK_DRAW or BULK_FORWARD. Never widen a single customer request. Exact date/session and rateBasisPoints (15% = 1500). One local owner review then atomic native change, not a save receipt. No transferred/mixed agents, existing rebate or pending export.";
commissionToolV33.function.parameters.required=commissionToolV33.function.parameters.required.filter(k=>k!=="customerId");
commissionToolV33.function.parameters.properties.mode.enum=["FORWARD","BULK_DRAW","BULK_FORWARD"];
export const bulkCommission=a=>["BULK_DRAW","BULK_FORWARD"].includes(a?.mode);
export function validCommissionAction(a,forward=false){
 const bulk=bulkCommission(a);
 if(bulk&&forward!=="bulk")return false;
 return exact(a,["agentId",...(bulk?[]:["customerId"]),"date","session","rateBasisPoints",...(bulk||forward&&a?.mode==="FORWARD"?["mode"]:[])])&&
 (bulk?validReportAction({agentId:a.agentId,start:a.date,end:a.date,session:a.session,view:"REPORT"}):validStatementAction({agentId:a.agentId,customerId:a.customerId,start:a.date,end:a.date,session:a.session}))&&
 a.date>="1900-01-01"&&a.date<="9998-12-31"&&![0,6].includes(new Date(a.date+"T00:00:00Z").getUTCDay())&&Number.isInteger(a.rateBasisPoints)&&a.rateBasisPoints>=0&&a.rateBasisPoints<=10000;
}
export function validateCommissionResult(r,a,forward=false){
 if(!validCommissionAction(a,forward)||r?.scope!=="commission_change")return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 return exact(r,["scope","status","action","state"])&&r.status==="ok"&&r.state==="ready"&&validCommissionAction(r.action,forward)&&Object.keys(a).length===Object.keys(r.action).length&&Object.keys(a).every(k=>a[k]===r.action[k])?r:null;
}
