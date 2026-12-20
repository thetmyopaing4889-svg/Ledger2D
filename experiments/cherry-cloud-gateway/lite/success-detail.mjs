import {validReportAction} from "./agent-report.mjs";
export const successDetailViews=["SUCCESS_DRAW_HISTORY","SUCCESS_DRAW_DETAIL"];
const tabs=["CURRENT","BORN","MATH"];
const exact=(o,k)=>o&&typeof o==="object"&&!Array.isArray(o)&&Object.keys(o).length===k.length&&k.every(x=>Object.hasOwn(o,x));
const text=(x,max)=>typeof x==="string"&&x.trim().length>0&&x.length<=max&&!/[\x00-\x1f\x7f-\x9f]/.test(x);
const day=x=>typeof x==="string"&&x>="1900-01-01"&&x<="9998-12-31"&&validReportAction({agentId:"1",view:"REPORT",start:x,end:x})&&![0,6].includes(new Date(x+"T00:00:00Z").getUTCDay());
const session=x=>["MORNING","EVENING"].includes(x);
const pair=x=>typeof x==="string"&&/^[0-9]{2}$/.test(x);
const count=(x,max=10000)=>Number.isInteger(x)&&x>=0&&x<=max;
export const successDetailFields=a=>a.view===successDetailViews[0]?["view","period"]:["view","date","session","successTab",...(Object.hasOwn(a,"ruleKey")?["ruleKey"]:[])];
export function validSuccessDetail(a){
 if(!a||!successDetailViews.includes(a.view)||!exact(a,successDetailFields(a)))return false;
 return a.view===successDetailViews[0]?[10,20].includes(a.period):day(a.date)&&session(a.session)&&tabs.includes(a.successTab)&&(!Object.hasOwn(a,"ruleKey")||text(a.ruleKey,200));
}
const order=d=>d.date+(d.session==="MORNING"?"0":"1");
const draw=d=>exact(d,["date","session","result","hasArchive","tabs"])&&day(d.date)&&session(d.session)&&pair(d.result)&&typeof d.hasArchive==="boolean"&&exact(d.tabs,tabs)&&tabs.every(t=>{
 const x=d.tabs[t];return exact(x,["evaluated","correct"])&&count(x.evaluated)&&count(x.correct,x.evaluated)&&(d.hasArchive||x.evaluated===0);
});
export function validateSuccessDetail(r,a){
 if(!exact(r,["scope","status","action","observedAt","analytics"]))return false;
 const x=r.analytics;
 if(a.view===successDetailViews[0])return exact(x,["rows"])&&Array.isArray(x.rows)&&x.rows.length<=a.period&&x.rows.every((d,i)=>draw(d)&&(!i||order(x.rows[i-1])>order(d)));
 if(!exact(x,["draw","checks","selected"])||!draw(x.draw)||x.draw.date!==a.date||x.draw.session!==a.session||!Array.isArray(x.checks)||x.checks.length>100)return false;
 const ids=new Set();
 for(const c of x.checks){
  if(!exact(c,["id","name","criterion","correct","currentVersion"])||!text(c.id,200)||!text(c.name,240)||ids.has(c.id)||
   !(a.successTab==="MATH"?["LONE","WAM","BREAK"]:["PAIR"]).includes(c.criterion)||typeof c.correct!=="boolean"||typeof c.currentVersion!=="boolean"||a.successTab==="MATH"&&!c.currentVersion)return false;
  ids.add(c.id);
 }
 const counts=x.draw.tabs[a.successTab];
 if(counts.evaluated!==x.checks.length||counts.correct!==x.checks.filter(c=>c.correct).length)return false;
 if(!Object.hasOwn(a,"ruleKey"))return x.selected===null;
 const c=x.checks.find(c=>c.id===a.ruleKey),s=x.selected;
 if(!c||!exact(s,["id","recordedValues","capturedAt"])||s.id!==a.ruleKey||!Number.isSafeInteger(s.capturedAt)||s.capturedAt<=0||
  s.capturedAt>=Date.parse(a.date+(a.session==="MORNING"?"T12:00:00":"T16:30:00")+"+06:30")||
  !Array.isArray(s.recordedValues)||s.recordedValues.length<1||s.recordedValues.length>100||new Set(s.recordedValues).size!==s.recordedValues.length||
  !s.recordedValues.every(v=>c.criterion==="PAIR"?pair(v):typeof v==="string"&&/^[0-9]$/.test(v)))return false;
 return c.criterion!=="PAIR"||c.correct===s.recordedValues.includes(x.draw.result);
}
