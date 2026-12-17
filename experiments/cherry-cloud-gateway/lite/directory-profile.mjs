// Native directory preview only. No contact egress, rate changes, or write authority.
const exact=(v,keys)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const bytes=v=>new TextEncoder().encode(v).length;
const positive=v=>typeof v==="string"&&/^[1-9][0-9]{0,18}$/.test(v)&&BigInt(v)<=9223372036854775807n;
const validName=v=>typeof v==="string"&&v.length>0&&v.trim()===v&&bytes(v)<=180&&!/[\x00-\x1F\x7F]/.test(v);
const commission=v=>Number.isInteger(v)&&v>=0&&v<=10000;
export const directoryProfileTool={type:"function",function:{name:"prepare_directory_profile",description:"Native PREVIEW ONLY: create one agent (ဒိုင်) with explicit positive configured payout rate, create one customer (ထိုးသား) with verified existing agentId and explicit opening commission in basis points (15% = 1500), or rename one exact existing verified ID (customer also requires current agentId). Ask for missing terms or ambiguous identities. No saving, contact/photo changes, transfers, rate changes, deletions, or confirmation in this version.",parameters:{type:"object",properties:{
 kind:{type:"string",enum:["agent","customer"]},operation:{type:"string",enum:["create","rename"]},name:{type:"string",description:"Explicit intended new name"},
 agentId:{type:"string",description:"Required verified current parent for customer only"},targetId:{type:"string",description:"Required known exact existing ID for rename only"},
 rate:{type:"string",description:"Positive configured payout rate, agent create only"},commissionBasisPoints:{type:"integer",description:"0–10000, customer create only"}
},required:["kind","operation","name"],additionalProperties:false}}};
export function validProfileAction(a){
 if(!a||!["agent","customer"].includes(a.kind)||!["create","rename"].includes(a.operation)||!validName(a.name))return false;
 const agent=a.kind==="agent",create=a.operation==="create";
 return exact(a,["kind","operation","name",...(agent?[]:["agentId"]),...(create?[agent?"rate":"commissionBasisPoints"]:["targetId"])])&&
 (agent||positive(a.agentId))&&(create?(agent?positive(a.rate):commission(a.commissionBasisPoints)):positive(a.targetId));
}
export function validateProfileResult(r,a){
 if(!validProfileAction(a)||r?.scope!=="directory_profile"||bytes(JSON.stringify(r))>2000)return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 if(!exact(r,["scope","status","action","state","profile","issue"])||r.status!=="ok"||!validProfileAction(r.action)||
 !Object.keys(a).every(k=>r.action[k]===a[k])||Object.keys(r.action).length!==Object.keys(a).length)return null;
 if(r.state==="rejected")return r.profile===null&&["not_found","wrong_parent","duplicate_name","no_change","invalid_existing"].includes(r.issue)?r:null;
 if(r.state!=="ready"||r.issue!==null)return null;
 const p=r.profile,agent=a.kind==="agent",create=a.operation==="create";
 return exact(p,["previousName","parentName","rate","commissionBasisPoints"])&&
 (create?p.previousName===null:validName(p.previousName)&&p.previousName!==a.name)&&
 (agent?p.parentName===null&&positive(p.rate)&&p.commissionBasisPoints===null&&(!create||p.rate===a.rate):
 validName(p.parentName)&&p.rate===null&&commission(p.commissionBasisPoints)&&(!create||p.commissionBasisPoints===a.commissionBasisPoints))?r:null;
}
