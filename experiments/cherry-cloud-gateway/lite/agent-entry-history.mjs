import {validReportAction} from "./agent-report.mjs";
export const agentHistoryView="AGENT_ENTRY_HISTORY";
const exact=(a,k)=>a&&typeof a==="object"&&!Array.isArray(a)&&Object.keys(a).length===k.length&&k.every(x=>Object.hasOwn(a,x));
const id=x=>typeof x==="string"&&/^[1-9][0-9]{0,18}$/.test(x)&&BigInt(x)<=9223372036854775807n;
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const digest=x=>typeof x==="string"&&/^[a-f0-9]{64}$/.test(x);
const scope=["view","agentId","date","session"];
const count=x=>Number.isInteger(x)&&x>=0&&x<=1000;
export const agentHistoryFields=a=>[...scope,...(Object.hasOwn(a,"offset")?["offset","snapshot"]:[])];
export function validAgentHistory(a){
 return a?.view===agentHistoryView&&exact(a,agentHistoryFields(a))&&
 ["MORNING","EVENING"].includes(a.session)&&validReportAction({agentId:a.agentId,start:a.date,end:a.date,session:a.session,view:"REPORT"})&&
 (!Object.hasOwn(a,"offset")||count(a.offset)&&a.offset>=5&&a.offset%5===0&&digest(a.snapshot));
}
function preceding(steps,a){
 return steps.find(({result:r})=>r?.scope==="dashboard_detail"&&r.status==="ok"&&r.nextOffset===a.offset&&r.snapshot===a.snapshot&&scope.every(k=>r.action?.[k]===a[k]))?.result;
}
export const verifiedAgentHistoryPage=(steps,a)=>a.offset===undefined||!!preceding(steps,a);
export function agentHistoryPageMatches(steps,a,r){
 if(a.view!==agentHistoryView||a.offset===undefined||r?.status==="unavailable")return true;
 const p=preceding(steps,a);
 if(!p||r?.entryCount!==p.entryCount||r.customerCount!==p.customerCount||r.totalStake!==p.totalStake)return false;
 const pages=steps.filter(({result:q})=>q?.status==="ok"&&q.snapshot===a.snapshot&&scope.every(k=>q.action?.[k]===a[k])).map(({result:q})=>q);
 const unique=new Map();
 for(const q of pages){
  const offset=q.action.offset??0;
  if(unique.has(offset)&&JSON.stringify(unique.get(offset).rows)!==JSON.stringify(q.rows))return false;
  unique.set(offset,q);
 }
 const rows=[];
 for(let i=0;i<a.offset;i+=5){
  if(!unique.has(i))return false;
  rows.push(...unique.get(i).rows);
 }
 rows.push(...r.rows);
 let last=0n,sum=0n;const people=new Map();
 for(const row of rows){
  const eid=BigInt(row.entryId),person=JSON.stringify([row.customerName,row.currentAgentId]);
  if(eid<=last||people.has(row.customerId)&&people.get(row.customerId)!==person)return false;
  last=eid;sum+=BigInt(row.stake);people.set(row.customerId,person);
 }
 return rows.length===a.offset+r.rows.length&&sum<=BigInt(r.totalStake)&&people.size<=r.customerCount&&
 (r.nextOffset!==null||sum===BigInt(r.totalStake)&&people.size===r.customerCount);
}
export function validateAgentHistory(r,a){
 const offset=a.offset??0;
 if(!exact(r,["scope","status","action","observedAt","entryCount","customerCount","totalStake","rows","snapshot","nextOffset"])||
 !count(r.entryCount)||!count(r.customerCount)||r.customerCount>r.entryCount||(!r.entryCount)!==(!r.customerCount)||
 !money(r.totalStake)||(!r.entryCount)!==(r.totalStake==="0")||!digest(r.snapshot)||(a.snapshot!==undefined&&a.snapshot!==r.snapshot)||
 !Array.isArray(r.rows)||r.rows.length!==Math.min(5,Math.max(0,r.entryCount-offset))||
 (offset>0&&offset>=r.entryCount)||r.nextOffset!==(offset+5<r.entryCount?offset+5:null))return false;
 let previous=0n,sum=0n;
 const names=new Map();
 for(const row of r.rows){
  if(!exact(row,["entryId","customerId","customerName","currentAgentId","stake","rowCount","digits"])||
   !id(row.entryId)||BigInt(row.entryId)<=previous||!id(row.customerId)||!((row.currentAgentId===null)||id(row.currentAgentId))||
   typeof row.customerName!=="string"||!row.customerName.trim()||new TextEncoder().encode(row.customerName).length>180||/[\x00-\x1f\x7f]/.test(row.customerName)||
   !money(row.stake)||row.stake==="0"||!Number.isInteger(row.rowCount)||row.rowCount<1||row.rowCount>100||
   !Array.isArray(row.digits)||row.digits.length!==Math.min(row.rowCount,12))return false;
  if(row.currentAgentId===null&&row.customerName!=="#"+row.customerId)return false;
  const label=JSON.stringify([row.customerName,row.currentAgentId]);
  if(names.has(row.customerId)&&names.get(row.customerId)!==label)return false;
  names.set(row.customerId,label);previous=BigInt(row.entryId);sum+=BigInt(row.stake);
  let digit="",seen=0n;
  for(const d of row.digits){
   if(!exact(d,["digit","amount"])||typeof d.digit!=="string"||!/^[0-9]{2}$/.test(d.digit)||d.digit<=digit||!money(d.amount)||d.amount==="0")return false;
   digit=d.digit;seen+=BigInt(d.amount);
  }
  if(row.rowCount===row.digits.length?seen!==BigInt(row.stake):seen>=BigInt(row.stake))return false;
 }
 return names.size<=r.customerCount&&sum<=BigInt(r.totalStake)&&
 (offset!==0||r.nextOffset!==null||sum===BigInt(r.totalStake)&&names.size===r.customerCount);
}
