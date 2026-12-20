import {validReportAction} from "./agent-report.mjs";
const exact=(v,ks)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===ks.length&&ks.every(k=>Object.hasOwn(v,k));
const positive=x=>typeof x==="string"&&/^[1-9][0-9]{0,18}$/.test(x)&&BigInt(x)<=9223372036854775807n;
const all=["SET_ALL_LIMIT","CLEAR_ALL_LIMIT"],special=["SET_SPECIAL_LIMIT","CLEAR_SPECIAL_LIMIT"],closed=["CLOSE_DIGITS","OPEN_DIGITS"],sets=["SET_ALL_LIMIT","SET_SPECIAL_LIMIT"];
export const ruleTool={type:"function",function:{name:"prepare_session_rule_change",description:"Prepare ONE exact agent, optionally verified current customer, date/session rule change. SET_ALL_LIMIT/CLEAR_ALL_LIMIT change default per-digit limit, preserve individual special limits; SET_SPECIAL_LIMIT/CLEAR_SPECIAL_LIMIT change explicitly listed digits; CLOSE_DIGITS/OPEN_DIGITS agent only. SET requires positive decimal-string amount in kyat; CLEAR removes the rule, not zero. Explicit unique 00–99 digits array for special/closed, no model-supplied pattern or amount for clear/open/close. Existing entries are not changed. Native review and one owner confirmation required; ready is not saved.",parameters:{type:"object",additionalProperties:false,required:["agentId","date","session","operation"],properties:{agentId:{type:"string"},customerId:{type:"string"},date:{type:"string"},session:{type:"string",enum:["MORNING","EVENING"]},operation:{type:"string",enum:[...all,...special,...closed]},digits:{type:"array",minItems:1,maxItems:100,items:{type:"string"}},amount:{type:"string"}}}}};
export function validRuleAction(a){
 const op=a?.operation,customer=a&&Object.hasOwn(a,"customerId");
 if(![...all,...special,...closed].includes(op)||customer&&closed.includes(op))return false;
 return exact(a,["agentId","date","session","operation",...(customer?["customerId"]:[]),...(sets.includes(op)?["amount"]:[]),...(!all.includes(op)?["digits"]:[])])&&
 validReportAction({agentId:a.agentId,start:a.date,end:a.date,session:a.session,view:"REPORT"})&&
 a.date>="1900-01-01"&&a.date<="9998-12-31"&&![0,6].includes(new Date(a.date+"T00:00:00Z").getUTCDay())&&
 (!customer||positive(a.customerId))&&(!sets.includes(op)||positive(a.amount))&&
 (all.includes(op)||Array.isArray(a.digits)&&a.digits.length>=1&&a.digits.length<=100&&new Set(a.digits).size===a.digits.length&&a.digits.every(d=>typeof d==="string"&&/^[0-9]{2}$/.test(d)));
}
export function validateRuleResult(r,a){
 if(!validRuleAction(a)||r?.scope!=="session_rule_change")return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 return exact(r,["scope","status","action","state"])&&r.status==="ok"&&r.state==="ready"&&validRuleAction(r.action)&&Object.keys(a).every(k=>k==="digits"?JSON.stringify(a[k])===JSON.stringify(r.action[k]):a[k]===r.action[k])?r:null;
}
