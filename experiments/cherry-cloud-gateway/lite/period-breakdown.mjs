import {validReportAction} from "./agent-report.mjs";
import {validStatementAction} from "./customer-statement.mjs";
export const periodViews=["AGENT_PERIOD","CUSTOMER_PERIOD"];
const exact=(v,k)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===k.length&&k.every(x=>Object.hasOwn(v,x));
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const id=x=>money(x)&&x!=="0";
const label=x=>typeof x==="string"&&x.trim().length>0&&new TextEncoder().encode(x).length<=180&&!/[\x00-\x1f\x7f]/.test(x);
const digest=x=>typeof x==="string"&&/^[a-f0-9]{64}$/.test(x);
const count=x=>Number.isInteger(x)&&x>=0&&x<=2000;
export const periodFields=a=>["view","start","end","breakdown",...["agentId","customerId","session"].filter(k=>Object.hasOwn(a,k)),...(Object.hasOwn(a,"offset")?["offset","snapshot"]:[])];
export function validPeriodAction(a,extended=false){
 if(!a||!periodViews.includes(a.view)||!exact(a,periodFields(a))||!["ACCOUNT","DRAW"].includes(a.breakdown))return false;
 if(a.view==="AGENT_PERIOD"&&Object.hasOwn(a,"customerId")||a.view==="CUSTOMER_PERIOD"&&!id(a.agentId))return false;
 if(Object.hasOwn(a,"agentId")&&!id(a.agentId))return false;
 if(Object.hasOwn(a,"offset")&&(!count(a.offset)||a.offset<10||a.offset%10!==0||!digest(a.snapshot)))return false;
 const b={agentId:a.agentId??"1",start:a.start,end:a.end,...(Object.hasOwn(a,"session")?{session:a.session}:{})};
 const maxDays=extended?366:31;
 return Object.hasOwn(a,"customerId")?validStatementAction({...b,customerId:a.customerId},maxDays):validReportAction({...b,view:"REPORT"},maxDays);
}
export function verifiedPeriodPage(steps,a){
 if(!Object.hasOwn(a,"offset"))return true;
 return steps.some(({result:r})=>r?.scope==="dashboard_detail"&&r.status==="ok"&&r.snapshot===a.snapshot&&r.nextOffset===a.offset&&
  ["view","agentId","customerId","start","end","session","breakdown"].every(k=>r.action?.[k]===a[k]));
}
export function periodPageMatches(steps,a,r){
 if(!periodViews.includes(a.view)||a.offset===undefined||r?.status==="unavailable")return true;
 const prev=steps.find(({result:p})=>p?.scope==="dashboard_detail"&&p.status==="ok"&&p.nextOffset===a.offset&&
  p.snapshot===a.snapshot&&["view","agentId","customerId","start","end","session","breakdown"].every(k=>p.action?.[k]===a[k]))?.result;
 if(!prev||!r||!r.summary||!r.rows?.length||!prev.rows?.length||
  !["jobs","completedJobs","accountCount","rowCount","snapshot"].every(k=>r[k]===prev[k])||
  !Object.keys(prev.summary).every(k=>r.summary[k]===prev.summary[k]))return false;
 const last=prev.rows.at(-1),first=r.rows[0];
 if(a.breakdown==="ACCOUNT")return id(first.id)&&BigInt(first.id)>BigInt(last.id);
 return id(first.id)&&(first.date>last.date||first.date===last.date&&(last.session==="MORNING"&&first.session==="EVENING"||
  first.session===last.session&&BigInt(first.id)>BigInt(last.id)));
}
const base=["scope","status","action","observedAt"];
const totalsKeys=["drawRows","completed","pending","slots","stake","completedStake","winningStake","payout","userPays","userReceives"];
function validTotals(t,agent){
 if(!exact(t,[...totalsKeys,...(agent?["commission","completedCommission"]:["customerWinLoss"])])||
  ![t.drawRows,t.completed,t.pending].every(count)||t.drawRows!==t.completed+t.pending||
  ![t.slots,t.stake,t.completedStake].every(money)||BigInt(t.completedStake)>BigInt(t.stake)||
  (!t.pending&&t.stake!==t.completedStake)||(!t.drawRows&&(t.stake!=="0"||t.slots!=="0")))return false;
 if(agent&&(!money(t.commission)||!money(t.completedCommission)||BigInt(t.commission)>BigInt(t.stake)||
  BigInt(t.completedCommission)>BigInt(t.completedStake)||BigInt(t.completedCommission)>BigInt(t.commission)||
  BigInt(t.commission)-BigInt(t.completedCommission)>BigInt(t.stake)-BigInt(t.completedStake)))return false;
 if(!t.completed)return t.completedStake==="0"&&(!agent||t.completedCommission==="0")&&
  [t.winningStake,t.payout,t.userPays,t.userReceives,...(agent?[]:[t.customerWinLoss])].every(x=>x===null);
 if(![t.winningStake,t.payout,t.userPays,t.userReceives].every(money)||BigInt(t.winningStake)>BigInt(t.completedStake)||
  (t.winningStake==="0"&&t.payout!=="0"))return false;
 const balance=BigInt(t.completedStake)-BigInt(t.payout)-(agent?BigInt(t.completedCommission):0n);
 if(agent)return BigInt(t.userPays)-BigInt(t.userReceives)===balance&&BigInt(t.userPays)<=BigInt(t.completedStake)&&BigInt(t.userReceives)<=BigInt(t.payout);
 return t.customerWinLoss===(-balance).toString()&&BigInt(t.userReceives)-BigInt(t.userPays)===balance&&
  BigInt(t.userReceives)<=BigInt(t.completedStake)&&BigInt(t.userPays)<=BigInt(t.payout);
}
export function validatePeriodResult(r,a){
 const agent=a.view==="AGENT_PERIOD",draw=a.breakdown==="DRAW";
 const days=(Date.parse(a.end)-Date.parse(a.start))/86400000+1;
 const maxJobs=days*(a.session?1:2),offset=a.offset??0;
 if(!exact(r,[...base,"summary","jobs","completedJobs","accountCount","rowCount","rows","snapshot","nextOffset"])||
  !validTotals(r.summary,agent)||!count(r.jobs)||!count(r.completedJobs)||!count(r.accountCount)||!count(r.rowCount)||
  r.jobs>maxJobs||r.completedJobs>r.jobs||r.jobs>r.summary.drawRows||r.completedJobs>r.summary.completed||
  r.jobs-r.completedJobs>r.summary.pending||r.accountCount>r.summary.drawRows||
  r.summary.drawRows>maxJobs*r.accountCount||r.rowCount!==(draw?r.summary.drawRows:r.accountCount)||
  (!r.accountCount)!==(!r.jobs)||!digest(r.snapshot)||a.snapshot!==undefined&&a.snapshot!==r.snapshot||
  !Array.isArray(r.rows)||r.rows.length!==Math.min(10,Math.max(0,r.rowCount-offset))||
  (offset>0&&offset>=r.rowCount)||r.nextOffset!==(offset+10<r.rowCount?offset+10:null))return false;
 const fixed=agent?a.agentId:a.customerId;
 if(fixed&&r.accountCount>1)return false;
 let prior=null;
 for(const x of r.rows){
  if(!exact(x,["id","name","totals",...(draw?["date","session","winner"]:[])])||!id(x.id)||!label(x.name)||fixed&&x.id!==fixed||
   !validTotals(x.totals,agent)||x.totals.drawRows===0||x.totals.drawRows>maxJobs)return false;
  if(draw){
   if(!validReportAction({agentId:"1",start:x.date,end:x.date,session:x.session,view:"REPORT"})||x.date<a.start||x.date>a.end||
    !["MORNING","EVENING"].includes(x.session)||(a.session&&x.session!==a.session)||
    !(x.winner===null||typeof x.winner==="string"&&/^[0-9]{2}$/.test(x.winner))||
    x.totals.drawRows!==1||x.totals.completed!==(x.winner===null?0:1))return false;
   if(prior&&(prior.date>x.date||prior.date===x.date&&(prior.session==="EVENING"&&x.session==="MORNING"||prior.session===x.session&&BigInt(prior.id)>=BigInt(x.id))))return false;
  }else if(prior&&BigInt(prior.id)>=BigInt(x.id))return false;
  prior=x;
 }
 for(const k of ["drawRows","completed","pending"]){
  const sum=r.rows.reduce((n,x)=>n+x.totals[k],0);
  if(sum>r.summary[k]||offset===0&&r.nextOffset===null&&sum!==r.summary[k])return false;
 }
 const additive=["slots","stake","completedStake","winningStake","payout",...(agent?["commission","completedCommission"]:[]),...(!draw?["userPays","userReceives"]:[])];
 for(const k of additive){
  const sum=r.rows.reduce((n,x)=>n+BigInt(x.totals[k]??"0"),0n);
  if(sum>BigInt(r.summary[k]??"0")||offset===0&&r.nextOffset===null&&sum!==BigInt(r.summary[k]??"0"))return false;
 }
 return true;
}
