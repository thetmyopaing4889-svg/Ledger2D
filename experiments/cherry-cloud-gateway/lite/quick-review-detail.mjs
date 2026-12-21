import {validReportAction} from "./agent-report.mjs";
import {validStatementAction} from "./customer-statement.mjs";
export const quickDetailViews=["QUICK_REVIEW_DETAIL","CUSTOMER_LIMIT_WARNINGS"];
const exact=(r,k)=>r&&typeof r==="object"&&!Array.isArray(r)&&Object.keys(r).length===k.length&&k.every(x=>Object.hasOwn(r,x));
const digit=x=>typeof x==="string"&&/^[0-9]{2}$/.test(x);
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const signed=x=>typeof x==="string"&&/^(0|-?[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)>=-9223372036854775808n&&BigInt(x)<=9223372036854775807n;
const count=x=>Number.isInteger(x)&&x>=0&&x<=100;
const digits=xs=>Array.isArray(xs)&&xs.length<=100&&xs.every((x,i)=>digit(x)&&(!i||xs[i-1]<x));
export const quickDetailFields=a=>["view","agentId","date","session",...(Object.hasOwn(a,"customerId")?["customerId"]:[]),...(Object.hasOwn(a,"digit")?["digit"]:[])];
export function validQuickDetail(a){
 if(!a||!quickDetailViews.includes(a.view)||!exact(a,quickDetailFields(a))||!["MORNING","EVENING"].includes(a.session)||
   Object.hasOwn(a,"digit")&&(a.view!=="QUICK_REVIEW_DETAIL"||!digit(a.digit)))return false;
 const i={agentId:a.agentId,start:a.date,end:a.date,session:a.session};
 return Object.hasOwn(a,"customerId")?validStatementAction({...i,customerId:a.customerId}):validReportAction({...i,view:"REPORT"});
}
export function validateQuickDetail(r,a){
 const base=["scope","status","action","observedAt","scopeKind","rows"];
 const single=Object.hasOwn(a,"customerId");
 if(a.view==="CUSTOMER_LIMIT_WARNINGS"){
  if(!exact(r,[...base,"memberCount"])||r.scopeKind!=="CURRENT_CUSTOMERS_ALL_RECORDED_AGENTS"||!count(r.memberCount)||
   single&&r.memberCount!==1||!Array.isArray(r.rows)||r.rows.length>Math.min(20,r.memberCount))return false;
  const ids=new Set();
  for(const w of r.rows){
   if(!exact(w,["id","name","warning","near","full"])||!money(w.id)||w.id==="0"||ids.has(w.id)||single&&w.id!==a.customerId||
     typeof w.name!=="string"||!w.name.trim()||new TextEncoder().encode(w.name).length>180||/[\x00-\x1f\x7f]/.test(w.name)||
     ![w.warning,w.near,w.full].every(digits))return false;
   const all=[...w.warning,...w.near,...w.full];
   if(!all.length||new Set(all).size!==all.length)return false;
   ids.add(w.id);
  }
  return true;
 }
 if(a.view==="QUICK_REVIEW_ALL_AGENTS"){
  if(!single||r.scopeKind!=="CURRENT_CUSTOMER_ALL_RECORDED_AGENTS"||
     !Number.isSafeInteger(r.recordedAgentCount)||r.recordedAgentCount<0||typeof r.includesOtherAgents!=="boolean"||
     (r.recordedAgentCount===0&&(r.includesOtherAgents||r.summary?.stake!=="0"))||
     (r.recordedAgentCount>1&&!r.includesOtherAgents))return false;
  base.push("recordedAgentCount","includesOtherAgents");
  if(!exact(r,[...base,"summary"]))return false;
 }else if(!exact(r,[...base,"summary"])||r.scopeKind!==(single?"CURRENT_CUSTOMER_RECORDED_AGENT":"RECORDED_AGENT"))return false;
 const s=r.summary,filtered=Object.hasOwn(a,"digit");
 if(!exact(s,["stake","distinct","limited","warning","near","full"])||!money(s.stake)||
  ![s.distinct,s.limited,s.warning,s.near,s.full].every(count)||s.full>s.near||s.near>s.warning||s.warning>s.limited||
  !Array.isArray(r.rows)||r.rows.length!==(filtered?1:100))return false;
 for(const [i,d] of r.rows.entries()){
  if(!exact(d,["digit","stake","payout","profitLoss","limit","percentUsed","closed","reject"])||
   d.digit!==(filtered?a.digit:String(i).padStart(2,"0"))||!money(d.stake)||!money(d.payout)||!signed(d.profitLoss)||
   BigInt(d.stake)>BigInt(s.stake)||BigInt(d.profitLoss)!==BigInt(s.stake)-BigInt(d.payout)||
   !(d.limit===null||money(d.limit))||typeof d.closed!=="boolean")return false;
  const raw=d.limit===null||d.limit==="0"?null:BigInt(d.stake)*100n/BigInt(d.limit);
  const expected=raw===null?null:Number(raw>2147483647n?2147483647n:raw);
  if(d.percentUsed!==expected||d.reject!==(d.closed||(expected!==null&&expected>=100)))return false;
 }
 const n=(f)=>r.rows.filter(f).length;
 const checks=[[s.distinct,n(d=>d.stake!=="0")],[s.limited,n(d=>d.limit!==null)],[s.warning,n(d=>d.percentUsed!==null&&d.percentUsed>=80)],
   [s.near,n(d=>d.percentUsed!==null&&d.percentUsed>=90)],[s.full,n(d=>d.percentUsed!==null&&d.percentUsed>=100)]];
 return checks.every(([a,b])=>filtered?a>=b:a===b)&&(filtered||r.rows.reduce((x,d)=>x+BigInt(d.stake),0n)===BigInt(s.stake));
}

export const warningPageView="CUSTOMER_LIMIT_WARNING_PAGE";
const pageKeys=["view","agentId","date","session"];
export const warningPageFields=a=>[...pageKeys,...(Object.hasOwn(a,"offset")?["offset","snapshot"]:[])];
const digest=x=>typeof x==="string"&&/^[a-f0-9]{64}$/.test(x);
export function validWarningPage(a){
 return exact(a,warningPageFields(a))&&a.view===warningPageView&&validQuickDetail({view:"CUSTOMER_LIMIT_WARNINGS",agentId:a.agentId,date:a.date,session:a.session})&&
 (!Object.hasOwn(a,"offset")||Number.isInteger(a.offset)&&a.offset>=5&&a.offset<=100&&a.offset%5===0&&digest(a.snapshot));
}
const same=(r,a)=>r?.scope==="dashboard_detail"&&r.status==="ok"&&r.snapshot===a.snapshot&&pageKeys.every(k=>r.action?.[k]===a[k]);
export const verifiedWarningPage=(steps,a)=>a.offset===undefined||steps.some(({result:r})=>same(r,a)&&r.nextOffset===a.offset);
export function validateWarningPage(r,a){
 if(!exact(r,["scope","status","action","observedAt","scopeKind","memberCount","rowCount","rows","snapshot","nextOffset"])||
  !count(r.memberCount)||!count(r.rowCount)||r.rowCount>r.memberCount||!digest(r.snapshot)||a.snapshot!==undefined&&r.snapshot!==a.snapshot||
  !Array.isArray(r.rows))return false;
 const offset=a.offset??0;
 if((offset>0&&offset>=r.rowCount)||r.rows.length!==Math.min(5,r.rowCount-offset)||r.nextOffset!==(offset+5<r.rowCount?offset+5:null))return false;
 const {rowCount,snapshot,nextOffset,...rest}=r;
 return validateQuickDetail(rest,{view:"CUSTOMER_LIMIT_WARNINGS"});
}
export function warningPageMatches(steps,a,r){
 if(a.view!==warningPageView||a.offset===undefined||r?.status==="unavailable")return true;
 const pages=new Map();
 for(const {result:q} of steps)if(same(q,a)){
  if(q.rowCount!==r.rowCount||q.memberCount!==r.memberCount)return false;
  const offset=q.action.offset??0;
  if(pages.has(offset)&&JSON.stringify(pages.get(offset).rows)!==JSON.stringify(q.rows))return false;
  pages.set(offset,q);
 }
 const seen=new Set();
 for(let i=0;i<=a.offset;i+=5){
  const q=i===a.offset?r:pages.get(i);
  if(!q)return false;
  for(const w of q.rows){if(seen.has(w.id))return false;seen.add(w.id);}
 }
 return seen.size===a.offset+r.rows.length;
}
