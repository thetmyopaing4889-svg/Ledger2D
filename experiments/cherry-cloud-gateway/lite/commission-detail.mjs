import {validReportAction} from "./agent-report.mjs";
import {validStatementAction} from "./customer-statement.mjs";
export const commissionDetailView="COMMISSION_DETAIL";
const exact=(v,k)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===k.length&&k.every(x=>Object.hasOwn(v,x));
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const id=x=>money(x)&&x!=="0";
const digest=x=>typeof x==="string"&&/^[a-f0-9]{64}$/.test(x);
const count=x=>Number.isInteger(x)&&x>=0&&x<=1000;
const scope=["view","agentId","start","end","customerId","session"];
export const commissionDetailFields=a=>["view","agentId","start","end",...(Object.hasOwn(a,"customerId")?["customerId"]:[]),...(Object.hasOwn(a,"session")?["session"]:[]),...(Object.hasOwn(a,"offset")?["offset","snapshot"]:[])];
export function validCommissionDetail(a){
 if(!a||a.view!==commissionDetailView||!exact(a,commissionDetailFields(a)))return false;
 const {view,offset,snapshot,...identity}=a;
 return (Object.hasOwn(a,"customerId")?validStatementAction(identity):validReportAction({...identity,view:"COMMISSION"}))&&
 (offset===undefined||count(offset)&&offset>=5&&offset%5===0&&digest(snapshot));
}
const key=r=>r.date+":"+r.session+":"+r.customerId.padStart(19,"0");
function prior(steps,a){return steps.find(({result:r})=>r?.scope==="dashboard_detail"&&r.status==="ok"&&r.nextOffset===a.offset&&r.snapshot===a.snapshot&&scope.every(k=>r.action?.[k]===a[k]))?.result;}
export const verifiedCommissionPage=(steps,a)=>a.offset===undefined||!!prior(steps,a);
const summaryKeys=["rowCount","confirmed","conflicts","orphans","gross","rebate","net"];
function totalsMatch(rows,r,complete){
 const confirmed=rows.filter(x=>x.savedRebate!==null).length,conflicts=rows.filter(x=>x.conflict).length,orphans=rows.filter(x=>x.orphan).length;
 const gross=rows.reduce((s,x)=>s+BigInt(x.gross),0n),rebate=rows.reduce((s,x)=>s+BigInt(x.savedRebate??"0"),0n);
 return confirmed<=r.confirmed&&conflicts<=r.conflicts&&orphans<=r.orphans&&gross<=BigInt(r.gross)&&rebate<=BigInt(r.rebate??"0")&&
 (!complete||confirmed===r.confirmed&&conflicts===r.conflicts&&orphans===r.orphans&&gross===BigInt(r.gross)&&rebate===BigInt(r.rebate??"0"));
}
export function commissionPageMatches(steps,a,r){
 if(a.view!==commissionDetailView||a.offset===undefined||r?.status==="unavailable")return true;
 const p=prior(steps,a);
 if(!p||!summaryKeys.every(k=>r[k]===p[k]))return false;
 const pages=steps.filter(({result:q})=>q?.status==="ok"&&q.snapshot===a.snapshot&&scope.every(k=>q.action?.[k]===a[k])).map(({result:q})=>q);
 const unique=new Map();
 for(const q of pages){const o=q.action.offset??0;if(unique.has(o)&&JSON.stringify(unique.get(o).rows)!==JSON.stringify(q.rows))return false;unique.set(o,q);}
 const rows=[];for(let i=0;i<a.offset;i+=5){if(!unique.has(i))return false;rows.push(...unique.get(i).rows);}
 rows.push(...r.rows);
 return rows.length===a.offset+r.rows.length&&rows.every((x,i)=>!i||key(rows[i-1])<key(x))&&totalsMatch(rows,r,r.nextOffset===null);
}
export function validateCommissionDetail(r,a){
 const offset=a.offset??0;
 if(!exact(r,["scope","status","action","observedAt",...summaryKeys,"rows","snapshot","nextOffset"])||
 ![r.rowCount,r.confirmed,r.conflicts,r.orphans].every(count)||r.confirmed>r.rowCount||r.conflicts>r.confirmed||r.orphans>r.confirmed||
 !money(r.gross)||(r.confirmed?!money(r.rebate):r.rebate!==null)||
 (!r.rowCount||r.conflicts?r.net!==null:!money(r.net)||BigInt(r.net)!==BigInt(r.gross)-BigInt(r.rebate??"0"))||
 !digest(r.snapshot)||(a.snapshot!==undefined&&a.snapshot!==r.snapshot)||!Array.isArray(r.rows)||
 r.rows.length!==Math.min(5,Math.max(0,r.rowCount-offset))||(offset>0&&offset>=r.rowCount)||r.nextOffset!==(offset+5<r.rowCount?offset+5:null))return false;
 let last="";
 for(const x of r.rows){
  if(!exact(x,["customerId","customerName","date","session","gross","savedRebate","net","orphan","conflict"])||
    !id(x.customerId)||(a.customerId&&a.customerId!==x.customerId)||typeof x.customerName!=="string"||!x.customerName.trim()||new TextEncoder().encode(x.customerName).length>180||/[\x00-\x1f\x7f]/.test(x.customerName)||
    !validReportAction({agentId:a.agentId,start:x.date,end:x.date,view:"COMMISSION",session:x.session})||x.date<a.start||x.date>a.end||(a.session&&x.session!==a.session)||
    !money(x.gross)||(x.savedRebate!==null&&!money(x.savedRebate))||typeof x.orphan!=="boolean"||typeof x.conflict!=="boolean"||
    (x.orphan&&(x.gross!=="0"||x.savedRebate===null))||(x.conflict&&x.savedRebate===null)||
    (x.conflict?x.net!==null:!money(x.net)||BigInt(x.net)!==BigInt(x.gross)-BigInt(x.savedRebate??"0"))||key(x)<=last)return false;
  last=key(x);
 }
 return totalsMatch(r.rows,r,offset===0&&r.nextOffset===null);
}
