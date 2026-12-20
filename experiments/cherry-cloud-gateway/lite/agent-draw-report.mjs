import {validReportAction} from "./agent-report.mjs";
export const agentDrawView="AGENT_DRAW_REPORT";
const exact=(v,k)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===k.length&&k.every(x=>Object.hasOwn(v,x));
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const signed=x=>typeof x==="string"&&/^(0|-?[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)>=-9223372036854775808n&&BigInt(x)<=9223372036854775807n;
const digest=x=>typeof x==="string"&&/^[a-f0-9]{64}$/.test(x);
const id=x=>money(x)&&x!=="0";
const keys=["view","agentId","date","session","reportMode"];
export const agentDrawFields=a=>[...keys,...(Object.hasOwn(a,"offset")?["offset","snapshot"]:[])];
export function validAgentDraw(a){
 return a?.view===agentDrawView&&exact(a,agentDrawFields(a))&&["BEFORE","AFTER"].includes(a.reportMode)&&["MORNING","EVENING"].includes(a.session)&&
 validReportAction({agentId:a.agentId,start:a.date,end:a.date,session:a.session,view:"REPORT"})&&
 (a.offset===undefined||Number.isInteger(a.offset)&&a.offset>=5&&a.offset<=1000&&a.offset%5===0&&digest(a.snapshot));
}
const same=(r,a)=>r?.scope==="dashboard_detail"&&r.status==="ok"&&r.snapshot===a.snapshot&&keys.every(k=>r.action?.[k]===a[k]);
const prior=(steps,a)=>steps.find(({result:r})=>same(r,a)&&r.nextOffset===a.offset)?.result;
export const verifiedAgentDrawPage=(steps,a)=>a.offset===undefined||!!prior(steps,a);
const financial=(f,before)=>exact(f,["slots","stake","winningStake","payout","commission","profitLoss"])&&
 Number.isInteger(f.slots)&&f.slots>=0&&f.slots<=100&&[f.stake,f.winningStake,f.payout,f.commission].every(money)&&signed(f.profitLoss)&&
 BigInt(f.winningStake)<=BigInt(f.stake)&&(!before||f.winningStake==="0"&&f.payout==="0");
export function validateAgentDraw(r,a){
 if(!exact(r,["scope","status","action","observedAt","reportState","winner","heading","rowCount","rows","snapshot","nextOffset"])||
 !digest(r.snapshot)||(a.snapshot!==undefined&&a.snapshot!==r.snapshot)||!Number.isInteger(r.rowCount)||r.rowCount<0||r.rowCount>1000||
 !Array.isArray(r.rows))return false;
 const offset=a.offset??0,before=a.reportMode==="BEFORE";
 if(r.rows.length!==Math.min(5,Math.max(0,r.rowCount-offset))||(offset>0&&offset>=r.rowCount)||r.nextOffset!==(offset+5<r.rowCount?offset+5:null))return false;
 if(r.reportState==="PENDING")return !before&&r.winner===null&&r.heading===null&&r.rowCount===0;
 if(before?r.reportState!=="PROVISIONAL"||r.winner!==null:r.reportState!=="CONFIRMED"||typeof r.winner!=="string"||!/^[0-9]{2}$/.test(r.winner))return false;
 if(!financial(r.heading,before))return false;
 let last=0n;
 for(const row of r.rows){
  if(!exact(row,["customerId","customerName","financial"])||!id(row.customerId)||BigInt(row.customerId)<=last||
    typeof row.customerName!=="string"||!row.customerName.trim()||new TextEncoder().encode(row.customerName).length>180||/[\x00-\x1f\x7f]/.test(row.customerName)||!financial(row.financial,before))return false;
  last=BigInt(row.customerId);
 }
 return true;
}
export function agentDrawPageMatches(steps,a,r){
 if(a.view!==agentDrawView||a.offset===undefined||r?.status==="unavailable")return true;
 const p=prior(steps,a);
 if(!p||!["reportState","winner","rowCount"].every(k=>p[k]===r[k])||JSON.stringify(p.heading)!==JSON.stringify(r.heading))return false;
 const pages=new Map();
 for(const {result:q} of steps)if(same(q,a)){
  const offset=q.action.offset??0;
  if(pages.has(offset)&&JSON.stringify(pages.get(offset).rows)!==JSON.stringify(q.rows))return false;
  pages.set(offset,q);
 }
 const rows=[];
 for(let i=0;i<a.offset;i+=5){if(!pages.has(i))return false;rows.push(...pages.get(i).rows);}
 rows.push(...r.rows);
 return rows.length===a.offset+r.rows.length&&rows.every((x,i)=>!i||BigInt(rows[i-1].customerId)<BigInt(x.customerId));
}
