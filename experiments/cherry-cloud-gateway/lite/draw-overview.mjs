import {validReportAction} from "./agent-report.mjs";
export const drawOverviewViews=["HOME_WEEKLY_SUMMARY","TODAY_LEDGER"];
const exact=(v,k)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===k.length&&k.every(x=>Object.hasOwn(v,x));
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const id=x=>money(x)&&x!=="0";
const label=x=>typeof x==="string"&&x.trim().length>0&&new TextEncoder().encode(x).length<=180&&!/[\x00-\x1f\x7f]/.test(x);
const digest=x=>typeof x==="string"&&/^[a-f0-9]{64}$/.test(x);
const count=x=>Number.isInteger(x)&&x>=0&&x<=2000;
const digit=x=>x===null||typeof x==="string"&&/^[0-9]{2}$/.test(x);
export const drawOverviewFields=a=>["view","date","session",...(Object.hasOwn(a,"offset")?["offset","snapshot"]:[])];
export function validDrawOverviewAction(a){
 if(!a||!drawOverviewViews.includes(a.view)||!exact(a,drawOverviewFields(a))||
 !validReportAction({agentId:"1",start:a.date,end:a.date,session:a.session,view:"REPORT"})||
 !["MORNING","EVENING"].includes(a.session))return false;
 if(a.view==="HOME_WEEKLY_SUMMARY"&&[0,6].includes(new Date(a.date+"T00:00:00Z").getUTCDay()))return false;
 return !Object.hasOwn(a,"offset")||count(a.offset)&&a.offset>=10&&a.offset%10===0&&digest(a.snapshot);
}
const sameScope=(a,b)=>["view","date","session"].every(k=>a[k]===b?.[k]);
export function verifiedDrawOverviewPage(steps,a){
 if(!Object.hasOwn(a,"offset"))return true;
 return steps.some(({result:r})=>r?.scope==="dashboard_detail"&&r.status==="ok"&&r.snapshot===a.snapshot&&r.nextOffset===a.offset&&sameScope(a,r.action));
}
const base=["scope","status","action","observedAt"];
const keyRow=r=>[BigInt(r.agentId),BigInt(r.customerId??"0")];
const after=(x,y)=>{const [a,c]=keyRow(x),[b,d]=keyRow(y);return a>b||a===b&&c>d;};
function validateRows(a,rows,s,offset,complete){
 const home=a.view==="HOME_WEEKLY_SUMMARY";
 let stake=0n,agentStake=0n,customers=0,agents=0,last=null;
 const customerIds=new Set(),groupNames=new Map(),groupIds=new Set();
 for(const r of rows){
  if(!exact(r,["agentId","agentName","customerId","customerName","stake",...(home?["grossCommission","winningStake","payout"]:["entryCount","recordedHereStake"])])||
     !id(r.agentId)||!label(r.agentName)||!money(r.stake)||last&&!after(r,last))return false;
  if(groupNames.has(r.agentId)&&groupNames.get(r.agentId)!==r.agentName)return false;
  groupNames.set(r.agentId,r.agentName);groupIds.add(r.agentId);
  if(!home&&r.customerId===null){
   if(r.customerName!==null||r.entryCount!==null||r.recordedHereStake!==null)return false;
   agentStake+=BigInt(r.stake);agents++;
  }else{
   if(!id(r.customerId)||!label(r.customerName)||r.stake==="0")return false;
   customers++;stake+=BigInt(r.stake);
   if(home){
    if(!money(r.grossCommission)||BigInt(r.grossCommission)>BigInt(r.stake))return false;
    if(s.resultKnown){
     if(!money(r.winningStake)||!money(r.payout)||BigInt(r.winningStake)>BigInt(r.stake)||r.winningStake==="0"&&r.payout!=="0")return false;
    }else if(r.winningStake!==null||r.payout!==null)return false;
   }else{
    if(!Number.isInteger(r.entryCount)||r.entryCount<1||r.entryCount>2147483647||
      !money(r.recordedHereStake)||BigInt(r.recordedHereStake)>BigInt(r.stake)||customerIds.has(r.customerId))return false;
    customerIds.add(r.customerId);
    // A page may begin midway through one group; later groups must start with an agent heading.
    if((last&&last.agentId!==r.agentId)||(!last&&offset===0))return false;
   }
  }
  last=r;
 }
 if(home)return customers<=s.customerRows&&groupIds.size<=s.agentCount&&stake<=BigInt(s.totalStake)&&
  (!complete||customers===s.customerRows&&groupIds.size===s.agentCount&&stake===BigInt(s.totalStake));
 return agents<=s.agentCount&&customers<=s.customerRows&&agentStake<=BigInt(s.recordedAgentStake)&&stake<=BigInt(s.displayedCustomerStake)&&
  (!complete||agents===s.agentCount&&customers===s.customerRows&&agentStake===BigInt(s.recordedAgentStake)&&stake===BigInt(s.displayedCustomerStake));
}
export function validateDrawOverviewResult(r,a){
 const home=a.view==="HOME_WEEKLY_SUMMARY",offset=a.offset??0,s=r.summary;
 if(!exact(r,[...base,"summary","rowCount","rows","snapshot","nextOffset"])||
 !count(r.rowCount)||!digest(r.snapshot)||a.snapshot!==undefined&&a.snapshot!==r.snapshot||
 !Array.isArray(r.rows)||r.rows.length!==Math.min(10,Math.max(0,r.rowCount-offset))||
 offset>0&&offset>=r.rowCount||r.nextOffset!==(offset+10<r.rowCount?offset+10:null))return false;
 if(home){
  if(!exact(s,["totalStake","resultKnown","visibleWinner","savedWinner","closed","agentCount","customerRows"])||
    !money(s.totalStake)||typeof s.resultKnown!=="boolean"||typeof s.closed!=="boolean"||!digit(s.visibleWinner)||!digit(s.savedWinner)||
    (s.closed&&s.visibleWinner!==null)||s.resultKnown!==(s.visibleWinner!==null&&s.visibleWinner===s.savedWinner)||
    !count(s.agentCount)||!count(s.customerRows)||s.agentCount>s.customerRows||r.rowCount!==s.customerRows)return false;
 }else if(!exact(s,["recordedAgentStake","displayedCustomerStake","agentCount","customerRows"])||
 !money(s.recordedAgentStake)||!money(s.displayedCustomerStake)||!count(s.agentCount)||!count(s.customerRows)||
 r.rowCount!==s.agentCount+s.customerRows)return false;
 return validateRows(a,r.rows,s,offset,offset===0&&r.nextOffset===null);
}
// Validate the entire prefix using already verified pages, not just the current cursor.
export function drawOverviewPageMatches(steps,a,r){
 if(!drawOverviewViews.includes(a.view)||a.offset===undefined||r?.status==="unavailable")return true;
 const rows=[];
 for(let i=0;i<a.offset;i+=10){
  const p=steps.find(({result:x})=>x?.scope==="dashboard_detail"&&x.status==="ok"&&x.snapshot===a.snapshot&&
   sameScope(a,x.action)&&(x.action.offset??0)===i)?.result;
  if(!p||p.nextOffset!==i+10||p.rowCount!==r.rowCount||!Object.keys(r.summary).every(k=>p.summary[k]===r.summary[k]))return false;
  rows.push(...p.rows);
 }
 rows.push(...r.rows);
 return validateRows(a,rows,r.summary,0,r.nextOffset===null);
}
