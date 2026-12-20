import {validReportAction} from "./agent-report.mjs";
import {validStatementAction} from "./customer-statement.mjs";
export const customerDigitView="CUSTOMER_DIGIT_VIEW";
const exact=(o,k)=>o&&typeof o==="object"&&!Array.isArray(o)&&Object.keys(o).length===k.length&&k.every(x=>Object.hasOwn(o,x));
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const digit=x=>typeof x==="string"&&/^[0-9]{2}$/.test(x);
const count=x=>Number.isInteger(x)&&x>=0&&x<=100;
const normalize=s=>s.replace(/[၀-၉]/g,x=>String(x.charCodeAt(0)-0x1040));
export const customerDigitFields=a=>["view","agentId","date","session","digitFilter","digitSort",...(Object.hasOwn(a,"customerId")?["customerId"]:[]),...(Object.hasOwn(a,"digitSearch")?["digitSearch"]:[])];
export function validCustomerDigit(a){
 if(!a||a.view!==customerDigitView||!exact(a,customerDigitFields(a))||!["MORNING","EVENING"].includes(a.session)||
 !["ALL","STAKED","EMPTY"].includes(a.digitFilter)||!["NUMBER","STAKE_ASC","STAKE_DESC"].includes(a.digitSort)||
 (Object.hasOwn(a,"digitSearch")&&(typeof a.digitSearch!=="string"||! /^[0-9၀-၉]{1,2}$/.test(a.digitSearch))))return false;
 const identity={agentId:a.agentId,start:a.date,end:a.date,session:a.session};
 return Object.hasOwn(a,"customerId")?validStatementAction({...identity,customerId:a.customerId}):validReportAction({...identity,view:"REPORT"});
}
export function validateCustomerDigit(r,a){
 if(!exact(r,["scope","status","action","observedAt","scopeKind","totalStake","stakedCount","emptyCount","savedWinner","rows"])||
 r.scopeKind!==(Object.hasOwn(a,"customerId")?"CUSTOMER_ALL_RECORDED_AGENTS":"RECORDED_AGENT")||
 !money(r.totalStake)||!count(r.stakedCount)||!count(r.emptyCount)||r.stakedCount+r.emptyCount!==100||
 (r.stakedCount===0)!==(r.totalStake==="0")||BigInt(r.totalStake)<BigInt(r.stakedCount)||
 !(r.savedWinner===null||digit(r.savedWinner))||!Array.isArray(r.rows)||r.rows.length>100)return false;
 const query=normalize(a.digitSearch??""), possible=Array.from({length:100},(_,i)=>String(i).padStart(2,"0")).filter(d=>d.includes(query));
 const seen=new Set();
 let stake=0n,positive=0;
 for(const [i,row] of r.rows.entries()){
  if(!exact(row,["digit","stake","limit","percentUsed","special","closed","winner"])||!digit(row.digit)||!possible.includes(row.digit)||seen.has(row.digit)||
    !money(row.stake)||!(row.limit===null||money(row.limit))||typeof row.special!=="boolean"||typeof row.closed!=="boolean"||
    row.winner!==(row.digit===r.savedWinner)||a.digitFilter==="STAKED"&&row.stake==="0"||a.digitFilter==="EMPTY"&&row.stake!=="0")return false;
  const raw=row.limit===null||row.limit==="0"?null:BigInt(row.stake)*100n/BigInt(row.limit);
  if(row.percentUsed!==(raw===null?null:Number(raw>2147483647n?2147483647n:raw)))return false;
  if(i){
   const prev=r.rows[i-1],diff=BigInt(prev.stake)-BigInt(row.stake);
   if(a.digitFilter!=="STAKED"||a.digitSort==="NUMBER"||diff===0n){if(prev.digit>=row.digit)return false;}
   else if(a.digitSort==="STAKE_ASC"?diff>0n:diff<0n)return false;
  }
  seen.add(row.digit);stake+=BigInt(row.stake);if(row.stake!=="0")positive++;
 }
 const zeros=r.rows.length-positive;
 if(positive>r.stakedCount||zeros>r.emptyCount||stake>BigInt(r.totalStake))return false;
 if(a.digitFilter==="ALL"&&r.rows.length!==possible.length)return false;
 if(a.digitFilter==="STAKED"&&r.rows.length<Math.max(0,possible.length-r.emptyCount)||a.digitFilter==="EMPTY"&&r.rows.length<Math.max(0,possible.length-r.stakedCount))return false;
 if(!query){
  if(a.digitFilter==="EMPTY")return r.rows.length===r.emptyCount;
  return positive===r.stakedCount&&stake===BigInt(r.totalStake);
 }
 return true;
}
