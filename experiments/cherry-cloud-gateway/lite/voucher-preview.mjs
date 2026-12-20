import {validCandidateAction} from "./entry-mutation.mjs";
import {verifiedPair} from "./customer-statement.mjs";
import {currentMatches} from "./read-outcome.mjs";

const fields=["agentId","customerId","date","session"];
const exact=(a,k)=>a&&typeof a==="object"&&!Array.isArray(a)&&Object.keys(a).length===k.length&&k.every(x=>Object.hasOwn(a,x));
const id=x=>typeof x==="string"&&/^[1-9][0-9]{0,18}$/.test(x)&&BigInt(x)<=9223372036854775807n;
const amount=x=>typeof x==="string"&&/^[1-9][0-9]{0,18}$/.test(x)&&BigInt(x)<=9223372036854775807n;
const base=a=>Object.fromEntries(fields.map(k=>[k,a[k]]));
const same=(a,b)=>fields.every(k=>a[k]===b[k]);
export const voucherTool={type:"function",function:{
 name:"prepare_voucher",description:"Prepare an ordinary JPEG voucher for 1–20 explicit saved-entry IDs in ONE verified agent/customer/date/session. Read candidate pages (or latestCount) in this request first; select only verified IDs. The phone shows original local voucher preview and the owner alone can export to Gallery. This tool does not export, pay or modify ledger data. Never claim a JPEG was saved from a preview receipt.",
 parameters:{type:"object",required:[...fields,"entryIds"],additionalProperties:false,properties:{agentId:{type:"string"},customerId:{type:"string"},date:{type:"string"},session:{type:"string",enum:["MORNING","EVENING"]},entryIds:{type:"array",minItems:1,maxItems:20,items:{type:"string"},uniqueItems:true}}}
}};
export const voucherToolV39=structuredClone(voucherTool);
voucherToolV39.function.description+=" Include snapshot from the current candidate selection. If owner requested latest N, include latestCount and all returned IDs from the complete latest selection, including continuation pages; never silently choose a subset. Any changed scoped entry before export invalidates the preview.";
voucherToolV39.function.parameters.required.push("snapshot");
voucherToolV39.function.parameters.properties.snapshot={type:"string"};
voucherToolV39.function.parameters.properties.latestCount={type:"integer",minimum:1,maximum:20};
export function validVoucherAction(a,bound=false){
 return exact(a,[...fields,"entryIds",...(bound?["snapshot",...(Object.hasOwn(a??{},"latestCount")?["latestCount"]:[])]:[])])&&(!bound||typeof a.snapshot==="string"&&/^[a-f0-9]{64}$/.test(a.snapshot)&&(!Object.hasOwn(a,"latestCount")||Number.isInteger(a.latestCount)&&a.latestCount>=1&&a.latestCount<=20))&&validCandidateAction(base(a))&&Array.isArray(a.entryIds)&&
 a.entryIds.length>=1&&a.entryIds.length<=20&&a.entryIds.every(id)&&new Set(a.entryIds).size===a.entryIds.length;
}
// Only current verified identities + actual native candidate results, never assistant text or guessed IDs.
export function voucherEvidence(steps,a,bound=false){
 if(!validVoucherAction(a,bound)||!verifiedPair(currentMatches(steps),a))return null;
 const rows=new Map(),latestIds=new Set();
 let latestTotal=null;
 for(const {action,result:r} of steps){
  if(r?.scope!=="entry_candidates"||!same(action??{},a))continue;
  if(r.status!=="ok"||bound&&r.snapshot!==a.snapshot){rows.clear();latestIds.clear();latestTotal=null;continue;}
  if(!bound||action.latestCount===a.latestCount)for(const x of r.entries)rows.set(x.entryId,x.total);
  if(bound&&a.latestCount!==undefined&&action.latestCount===a.latestCount){
   if(!action.afterId){latestIds.clear();latestTotal=r.count;}
   for(const x of r.entries)latestIds.add(x.entryId);
  }
 }
 if(bound&&a.latestCount!==undefined&&(latestTotal===null||latestTotal!==latestIds.size||latestIds.size!==a.entryIds.length||!a.entryIds.every(x=>latestIds.has(x))))return null;
 if(!a.entryIds.every(x=>rows.has(x)))return null;
 const total=a.entryIds.reduce((sum,x)=>sum+BigInt(rows.get(x)),0n);
 return total<=9223372036854775807n?total.toString():null;
}
export function validateVoucherResult(r,a,steps,bound=false){
 const total=voucherEvidence(steps,a,bound);
 if(total===null||r?.scope!=="voucher_preview")return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 if(!exact(r,["scope","status","action","state","entryCount","stake"])||r.status!=="ok"||!validVoucherAction(r.action,bound)||bound&&(r.action.snapshot!==a.snapshot||r.action.latestCount!==a.latestCount)||
 !same(a,r.action)||a.entryIds.length!==r.action.entryIds.length||!a.entryIds.every((x,i)=>x===r.action.entryIds[i]))return null;
 return r.state==="ready"&&r.entryCount===a.entryIds.length&&amount(r.stake)&&r.stake===total?r:null;
}
