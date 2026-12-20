import {validReportAction} from "./agent-report.mjs";
export const homeWeeklyGridView="HOME_WEEKLY_GRID";
export const homeWeeklyGridFields=["view","date","includeFinancials"];
const exact=(o,k)=>o&&typeof o==="object"&&!Array.isArray(o)&&Object.keys(o).length===k.length&&k.every(x=>Object.hasOwn(o,x));
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const digit=x=>x===null||typeof x==="string"&&/^[0-9]{2}$/.test(x);
const count=x=>Number.isInteger(x)&&x>=0&&x<=2000;
function weekDates(a){
 const monday=new Date(a.date+"T00:00:00Z");
 monday.setUTCDate(monday.getUTCDate()-(monday.getUTCDay()+6)%7);
 return Array.from({length:5},(_,i)=>{const d=new Date(monday);d.setUTCDate(d.getUTCDate()+i);return d.toISOString().slice(0,10)});
}
export function validHomeWeeklyGrid(a){
 if(!a||!exact(a,homeWeeklyGridFields)||a.view!==homeWeeklyGridView||typeof a.includeFinancials!=="boolean"||
 !validReportAction({agentId:"1",view:"REPORT",start:a.date,end:a.date}))return false;
 return weekDates(a).every(d=>validReportAction({agentId:"1",view:"REPORT",start:d,end:d}));
}
export function validateHomeWeeklyGrid(r,a){
 if(!exact(r,["scope","status","action","observedAt","weekStart","weekEnd","scopeKind","confirmedCells","rows","totals"])||
 r.scopeKind!=="ALL_RECORDED_ACCOUNTS"||!Array.isArray(r.rows)||r.rows.length!==10)return false;
 const dates=weekDates(a);
 if(r.weekStart!==dates[0]||r.weekEnd!==dates[4])return false;
 let confirmed=0,customerRows=0;
 for(const [i,row] of r.rows.entries()){
  if(!exact(row,["date","session","closed","visibleWinner","savedWinner","resultKnown","financials"])||
   row.date!==dates[Math.floor(i/2)]||row.session!==(i%2?"EVENING":"MORNING")||
   typeof row.closed!=="boolean"||!digit(row.visibleWinner)||!digit(row.savedWinner)||row.closed&&row.visibleWinner!==null||
   row.resultKnown!==(row.visibleWinner!==null&&row.visibleWinner===row.savedWinner)||
   i%2&&r.rows[i-1].closed!==row.closed)return false;
  if(row.resultKnown)confirmed++;
  if(!a.includeFinancials){if(row.financials!==null)return false;continue;}
  const f=row.financials;
  if(!exact(f,["totalStake","grossCommission","winningStake","payout","agentCount","customerRows"])||
   !money(f.totalStake)||!money(f.grossCommission)||BigInt(f.grossCommission)>BigInt(f.totalStake)||
   !count(f.agentCount)||!count(f.customerRows)||f.agentCount>f.customerRows||
   (f.agentCount===0)!==(f.customerRows===0)||(f.customerRows===0)!==(f.totalStake==="0")||BigInt(f.totalStake)<BigInt(f.customerRows))return false;
  if(row.resultKnown){if(!money(f.winningStake)||!money(f.payout)||BigInt(f.winningStake)>BigInt(f.totalStake)||f.winningStake==="0"&&f.payout!=="0")return false;}
  else if(f.winningStake!==null||f.payout!==null)return false;
  customerRows+=f.customerRows;
 }
 if(r.confirmedCells!==confirmed||customerRows>2000)return false;
 if(!a.includeFinancials)return r.totals===null;
 const t=r.totals,known=r.rows.filter(x=>x.resultKnown);
 if(!exact(t,["totalStake","grossCommission","confirmedStake","confirmedGrossCommission","confirmedWinningStake","confirmedPayout","customerRows"])||t.customerRows!==customerRows)return false;
 const sum=(rs,key)=>rs.reduce((n,x)=>n+BigInt(x.financials[key]),0n);
 for(const [key,rs,field] of [["totalStake",r.rows,"totalStake"],["grossCommission",r.rows,"grossCommission"],["confirmedStake",known,"totalStake"],["confirmedGrossCommission",known,"grossCommission"]]){
  if(!money(t[key])||BigInt(t[key])!==sum(rs,field))return false;
 }
 return ["WinningStake","Payout"].every(k=>known.length?money(t["confirmed"+k])&&BigInt(t["confirmed"+k])===sum(known,k[0].toLowerCase()+k.slice(1)):t["confirmed"+k]===null);
}
