import {validReportAction} from "./agent-report.mjs";
export const historyStatisticsViews=["HISTORY_STATISTICS","HISTORY_RESULT_ROWS"];
const exact=(o,k)=>o&&typeof o==="object"&&!Array.isArray(o)&&Object.keys(o).length===k.length&&k.every(x=>Object.hasOwn(o,x));
const digit=x=>typeof x==="string"&&/^[0-9]{2}$/.test(x);
const day=x=>typeof x==="string"&&x>="1900-01-01"&&x<="9998-12-31"&&validReportAction({agentId:"1",view:"REPORT",start:x,end:x});
const count=(x,max=24000)=>Number.isInteger(x)&&x>=0&&x<=max;
const order=x=>x.date+(x.session==="MORNING"?"0":"1");
const sources=["DAILY","HISTORY","WINNER"];
const selectedSession=(s,a)=>["MORNING","EVENING"].includes(s)&&(a.sourceScope==="ALL"||s===(a.sourceScope==="AM"?"MORNING":"EVENING"));
export const historyStatisticsFields=a=>["view","start","end","sourceScope",...(a.view==="HISTORY_RESULT_ROWS"&&Object.hasOwn(a,"digit")?["digit"]:[])];
export function validHistoryStatistics(a){
 return !!a&&historyStatisticsViews.includes(a.view)&&exact(a,historyStatisticsFields(a))&&day(a.start)&&day(a.end)&&a.start<=a.end&&
 (Date.parse(a.end)-Date.parse(a.start))/86400000<=(a.view==="HISTORY_RESULT_ROWS"?30:365)&&["AM","PM","ALL"].includes(a.sourceScope)&&
 (!Object.hasOwn(a,"digit")||digit(a.digit));
}
const row=(r,a)=>exact(r,["date","session","digit","source"])&&day(r.date)&&r.date<=a.end&&selectedSession(r.session,a)&&digit(r.digit)&&sources.includes(r.source);
export function validateHistoryStatistics(r,a){
 if(!exact(r,["scope","status","action","observedAt","analytics"]))return false;
 const x=r.analytics,b=["scopeKind","totalDraws","observedThroughEnd","sourceCounts","conflicts"];
 const max=((Date.parse(a.end)-Date.parse(a.start))/86400000+1)*(a.sourceScope==="ALL"?2:1);
 if(!x||x.scopeKind!=="NATIVE_HISTORY_ANALYSIS"||!count(x.totalDraws,max)||!count(x.observedThroughEnd)||x.observedThroughEnd<x.totalDraws||
 !count(x.conflicts,max)||!exact(x.sourceCounts,sources)||!sources.every(s=>count(x.sourceCounts[s],x.totalDraws))||
 sources.reduce((n,s)=>n+x.sourceCounts[s],0)!==x.totalDraws)return false;
 if(a.view==="HISTORY_RESULT_ROWS"){
  if(!exact(x,[...b,"rows","matched"])||!count(x.matched,x.totalDraws)||!Array.isArray(x.rows)||x.rows.length!==x.matched||
  (!a.digit&&x.matched!==x.totalDraws)||!x.rows.every((y,i)=>row(y,a)&&y.date>=a.start&&(!a.digit||y.digit===a.digit)&&(!i||order(x.rows[i-1])>order(y))))return false;
  return sources.every(s=>{const n=x.rows.filter(v=>v.source===s).length;return a.digit?n<=x.sourceCounts[s]:n===x.sourceCounts[s];});
 }
 if(!exact(x,[...b,"distinct","doubleCount","lastResult","tens","ones","counts","topDigits","missingDigits","reversePairs"])||
 !Array.isArray(x.counts)||x.counts.length!==100||!count(x.distinct,100)||!count(x.doubleCount,x.totalDraws)||
 ![x.tens,x.ones].every(v=>Array.isArray(v)&&v.length===10&&v.every(n=>count(n,x.totalDraws)))||
 !Array.isArray(x.topDigits)||!Array.isArray(x.missingDigits)||!Array.isArray(x.reversePairs)||x.reversePairs.length!==45)return false;
 const lastSlots=new Set(),sinceValues=new Set();
 for(const [i,v] of x.counts.entries()){
  if(!exact(v,["digit","count","lastSeen","observedDrawsSince"])||v.digit!==String(i).padStart(2,"0")||!count(v.count,x.totalDraws))return false;
  if(v.lastSeen===null){if(v.count!==0||v.observedDrawsSince!==null)return false;}
  else{
   if(!row(v.lastSeen,a)||v.lastSeen.digit!==v.digit||!count(v.observedDrawsSince,x.observedThroughEnd-1)||
    (v.count>0)!==(v.lastSeen.date>=a.start)||lastSlots.has(order(v.lastSeen))||sinceValues.has(v.observedDrawsSince)||
    (v.count>0?v.observedDrawsSince>=x.totalDraws:v.observedDrawsSince<x.totalDraws))return false;
   lastSlots.add(order(v.lastSeen));sinceValues.add(v.observedDrawsSince);
  }
 }
 const recency=x.counts.filter(v=>v.lastSeen!==null).sort((a,b)=>a.observedDrawsSince-b.observedDrawsSince);
 if(recency.some((v,i)=>i>0&&order(recency[i-1].lastSeen)<=order(v.lastSeen)))return false;
 const sum=xs=>xs.reduce((n,v)=>n+v.count,0),positive=x.counts.filter(v=>v.count>0);
 if(sum(x.counts)!==x.totalDraws||positive.length!==x.distinct||sum(x.counts.filter(v=>v.digit[0]===v.digit[1]))!==x.doubleCount)return false;
 for(let i=0;i<10;i++)if(x.tens[i]!==sum(x.counts.filter(v=>v.digit[0]===String(i)))||x.ones[i]!==sum(x.counts.filter(v=>v.digit[1]===String(i))))return false;
 const latest=x.counts.find(v=>v.observedDrawsSince===0);
 if((x.observedThroughEnd>0)!==!!latest)return false;
 if(x.totalDraws>0?(!row(x.lastResult,a)||!latest||!Object.keys(latest.lastSeen).every(k=>x.lastResult[k]===latest.lastSeen[k])):x.lastResult!==null)return false;
 const top=[...positive].sort((a,b)=>b.count-a.count||a.digit.localeCompare(b.digit)).slice(0,10).map(v=>v.digit);
 const missing=x.totalDraws?x.counts.filter(v=>!v.count).sort((a,b)=>(b.observedDrawsSince??-1)-(a.observedDrawsSince??-1)||a.digit.localeCompare(b.digit)).map(v=>v.digit):[];
 if(JSON.stringify(top)!==JSON.stringify(x.topDigits)||JSON.stringify(missing)!==JSON.stringify(x.missingDigits))return false;
 const pairs=x.counts.filter(v=>v.digit<v.digit.split("").reverse().join("")).map(v=>{const reverse=v.digit.split("").reverse().join("");return {first:v.digit,reverse,firstCount:v.count,reverseCount:x.counts[Number(reverse)].count};})
  .sort((a,b)=>b.firstCount+b.reverseCount-a.firstCount-a.reverseCount||a.first.localeCompare(b.first));
 return x.reversePairs.every((v,i)=>exact(v,["first","reverse","firstCount","reverseCount"])&&Object.keys(pairs[i]).every(k=>v[k]===pairs[i][k]));
}
