import {validReportAction} from "./agent-report.mjs";
const exact=(v,ks)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===ks.length&&ks.every(k=>Object.hasOwn(v,k));
const positive=x=>typeof x==="string"&&/^[1-9][0-9]{0,18}$/.test(x)&&BigInt(x)<=9223372036854775807n;
export const payoutTool={type:"function",function:{name:"prepare_payout_change",description:"Prepare ONE verified agent's payout rate change, not commission. Exact date/session, positive integer rate as decimal string, explicit DRAW (selected draw only, including historical correction) or FORWARD (current/future normal rate; later schedules preserved). Local preview then one owner confirmation. No payment, settled data, or automatic save. Ready is not a receipt. Clarify mode and rate if ambiguous.",parameters:{type:"object",additionalProperties:false,required:["agentId","date","session","rate","mode"],properties:{agentId:{type:"string"},date:{type:"string"},session:{type:"string",enum:["MORNING","EVENING"]},rate:{type:"string"},mode:{type:"string",enum:["DRAW","FORWARD"]}}}}};
export function validPayoutAction(a){
 return exact(a,["agentId","date","session","rate","mode"])&&validReportAction({agentId:a.agentId,start:a.date,end:a.date,session:a.session,view:"REPORT"})&&
 a.date>="1900-01-01"&&a.date<="9998-12-31"&&![0,6].includes(new Date(a.date+"T00:00:00Z").getUTCDay())&&positive(a.rate)&&["DRAW","FORWARD"].includes(a.mode);
}
export function validatePayoutResult(r,a){
 if(!validPayoutAction(a)||r?.scope!=="payout_change")return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 return exact(r,["scope","status","action","state"])&&r.status==="ok"&&r.state==="ready"&&validPayoutAction(r.action)&&Object.keys(a).every(k=>a[k]===r.action[k])?r:null;
}
