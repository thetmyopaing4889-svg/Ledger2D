import {validReportAction,verifiedAgent} from "./agent-report.mjs";
import {validStatementAction,verifiedPair} from "./customer-statement.mjs";
import {currentMatches} from "./read-outcome.mjs";
export const customerWorkspaceViews=["CUSTOMER_DRAW_REPORT","CUSTOMER_WEEK_REPORT"];
const exact=(o,k)=>o&&typeof o==="object"&&!Array.isArray(o)&&Object.keys(o).length===k.length&&k.every(x=>Object.hasOwn(o,x));
const money=x=>typeof x==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)<=9223372036854775807n;
const signed=x=>typeof x==="string"&&/^(0|-?[1-9][0-9]{0,18})$/.test(x)&&BigInt(x)>=-9223372036854775808n&&BigInt(x)<=9223372036854775807n;
export const customerWorkspaceFields=a=>["view","agentId","date","reportMode",...(a.view==="CUSTOMER_DRAW_REPORT"?["session"]:[]),...(Object.hasOwn(a,"customerId")?["customerId"]:[])];
export function validCustomerWorkspace(a){
 if(!a||!customerWorkspaceViews.includes(a.view)||!exact(a,customerWorkspaceFields(a))||!["BEFORE","AFTER"].includes(a.reportMode)||
    a.view==="CUSTOMER_DRAW_REPORT"&&!["MORNING","EVENING"].includes(a.session))return false;
 const identity={agentId:a.agentId,start:a.date,end:a.date,...(a.session?{session:a.session}:{})};
 return Object.hasOwn(a,"customerId")?validStatementAction({...identity,customerId:a.customerId}):validReportAction({...identity,view:"REPORT"});
}
export function verifiedCustomerWorkspace(steps,a){
 if(!Object.hasOwn(a,"customerId"))return verifiedAgent(steps,a);
 const current=currentMatches(steps);
 return verifiedPair(current,a)&&current.some(({result:r})=>r.kind==="customer"&&r.matches[0].id===a.customerId&&r.matches[0].agentId===a.agentId);
}
const metrics=["slots","stake","winningStake","payout","commission","profitLoss"];
function financial(f,maxSlots,before){
 return exact(f,metrics)&&Number.isSafeInteger(f.slots)&&f.slots>=0&&f.slots<=maxSlots&&
  [f.stake,f.winningStake,f.payout,f.commission].every(money)&&signed(f.profitLoss)&&
  BigInt(f.winningStake)<=BigInt(f.stake)&&(!before||f.winningStake==="0"&&f.payout==="0");
}
function dates(a){
 if(a.view==="CUSTOMER_DRAW_REPORT")return [[a.date,a.session]];
 const monday=new Date(a.date+"T00:00:00Z");
 monday.setUTCDate(monday.getUTCDate()-(monday.getUTCDay()+6)%7);
 return Array.from({length:10},(_,i)=>{const d=new Date(monday);d.setUTCDate(d.getUTCDate()+Math.floor(i/2));return [d.toISOString().slice(0,10),i%2?"EVENING":"MORNING"]});
}
export function validateCustomerWorkspace(r,a){
 const daily=a.view==="CUSTOMER_DRAW_REPORT",single=Object.hasOwn(a,"customerId"),before=a.reportMode==="BEFORE";
 const kind=single?"CUSTOMER_ALL_RECORDED_AGENTS":daily?"RECORDED_AGENT":"CURRENT_CUSTOMERS_ALL_RECORDED_AGENTS";
 if(!exact(r,["scope","status","action","observedAt","scopeKind","memberCount","rows","summary"])||r.scopeKind!==kind||
    (single?r.memberCount!==1:daily?r.memberCount!==null:!Number.isInteger(r.memberCount)||r.memberCount<0||r.memberCount>100)||
    !Array.isArray(r.rows)||r.rows.length!==(daily?1:10))return false;
 const expected=dates(a),maxSlots=100*(daily||single?1:r.memberCount);
 for(const [i,row] of r.rows.entries()){
  if(!exact(row,["date","session","winner","state","financial"])||row.date!==expected[i][0]||row.session!==expected[i][1])return false;
  if(r.memberCount===0){if(row.state!=="NO_MEMBERS"||row.winner!==null||row.financial!==null)return false;continue;}
  if(before){if(row.state!=="PROVISIONAL"||row.winner!==null||!financial(row.financial,maxSlots,true))return false;}
  else if(row.state==="PENDING"){if(row.winner!==null||row.financial!==null)return false;}
  else if(row.state!=="CONFIRMED"||typeof row.winner!=="string"||!/^[0-9]{2}$/.test(row.winner)||!financial(row.financial,maxSlots,false))return false;
 }
 if(daily)return r.summary===null?r.rows[0].financial===null:financial(r.summary,maxSlots,before)&&metrics.every(k=>r.summary[k]===r.rows[0].financial?.[k]);
 if(!financial(r.summary,maxSlots*10,before))return false;
 return metrics.every(k=>r.rows.reduce((n,row)=>n+BigInt(row.financial?.[k]??0),0n)===BigInt(r.summary[k]));
}
