// v17 totals for one recorded agent. No names, entries, allocation writes or exports.
import {currentMatches} from "./read-outcome.mjs";
const exact=(v,keys)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const amount=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const count=n=>Number.isInteger(n)&&n>=0&&n<=2147483647;
const day=x=>typeof x==="string"&&/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(x)&&!x.startsWith("0000")&&
 Number.isFinite(Date.parse(x))&&new Date(x).toISOString().slice(0,10)===x;
const required=["agentId","start","end","view"];
const length=a=>(Date.parse(a.end)-Date.parse(a.start))/86400000+1;
export const agentReportTool={type:"function",function:{
 name:"read_agent_report",
 description:"One recorded agent verified in this request, 1–31 inclusive days, optional session. REPORT for saved commission and completed amounts due. COMMISSION for aggregate gross, confirmed rebate and adjusted net. Ask which view if unclear. No customer detail, payment or export.",
 parameters:{type:"object",additionalProperties:false,required,properties:{
  agentId:{type:"string",description:"Unique agent ID verified in this request"},
  start:{type:"string",description:"YYYY-MM-DD"},end:{type:"string",description:"YYYY-MM-DD"},
  session:{type:"string",enum:["MORNING","EVENING"]},view:{type:"string",enum:["REPORT","COMMISSION"]}
 }}
}};
export function validReportAction(a,maxDays=31){
 return !!a&&exact(a,Object.hasOwn(a,"session")?[...required,"session"]:required)&&
  amount(a.agentId)&&a.agentId!=="0"&&day(a.start)&&day(a.end)&&length(a)>=1&&length(a)<=maxDays&&
  ["REPORT","COMMISSION"].includes(a.view)&&(!Object.hasOwn(a,"session")||["MORNING","EVENING"].includes(a.session));
}
export function verifiedAgent(steps,a){
 return currentMatches(steps).some(({result:r})=>r.kind==="agent"&&r.matches[0].id===a.agentId);
}
const base=["scope","status","action","observedAt"];
function validCommission(r){
 if(!exact(r,[...base,"rows","confirmed","conflicts","orphans","gross","rebate","net"]))return false;
 const {rows,confirmed,conflicts,orphans,gross,rebate,net}=r;
 if(![rows,confirmed,conflicts,orphans].every(count)||confirmed>rows||conflicts>confirmed||orphans>confirmed||
    !amount(gross)||(rows===orphans&&gross!=="0")||(confirmed?!amount(rebate):rebate!==null))return false;
 if(!rows||conflicts)return net===null;
 return amount(net)&&BigInt(net)===BigInt(gross)-BigInt(rebate??"0");
}
function validReport(r,a){
 const money=["stake","commission","completedStake","completedCommission"];
 const due=["payout","userReceives","userPays"];
 if(!exact(r,[...base,"draws","completed","pending",...money,...due]))return false;
 const {draws,completed,pending,stake,commission,completedStake,completedCommission}=r;
 if(![draws,completed,pending].every(count)||draws!==completed+pending||draws>length(a)*(a.session?1:2)||
    !money.every(k=>amount(r[k]))||BigInt(completedStake)>BigInt(stake)||BigInt(completedCommission)>BigInt(commission)||
    BigInt(completedCommission)>BigInt(completedStake)||BigInt(commission)-BigInt(completedCommission)>BigInt(stake)-BigInt(completedStake)||
    (!pending&&(completedStake!==stake||completedCommission!==commission))||(!draws&&stake!=="0"))return false;
 if(!completed)return completedStake==="0"&&completedCommission==="0"&&due.every(k=>r[k]===null);
 if(!due.every(k=>amount(r[k])))return false;
 const balance=BigInt(completedStake)-BigInt(completedCommission)-BigInt(r.payout);
 return r.userPays===(balance>0n?balance:0n).toString()&&r.userReceives===(balance<0n?-balance:0n).toString();
}
export function validateReportResult(r,a){
 if(!validReportAction(a)||r?.scope!=="agent_report")return null;
 if(r.status==="unavailable"&&exact(r,["scope","status"]))return r;
 if(r.status!=="ok"||!validReportAction(r.action)||![...required,"session"].every(k=>a[k]===r.action[k])||
    !Number.isSafeInteger(r.observedAt)||r.observedAt<=0)return null;
 return (a.view==="COMMISSION"?validCommission(r):validReport(r,a))?r:null;
}
