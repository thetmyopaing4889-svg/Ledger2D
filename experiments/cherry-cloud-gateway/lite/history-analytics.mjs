import {validReportAction} from "./agent-report.mjs";
export const analyticsViews=["HISTORY_ANALYSIS","HISTORY_RESEARCH","SUCCESS_ARCHIVE"];
const exact=(v,k)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===k.length&&k.every(x=>Object.hasOwn(v,x));
const day=x=>typeof x==="string"&&x>="1900-01-01"&&x<="9998-12-31"&&validReportAction({agentId:"1",view:"REPORT",start:x,end:x});
const weekday=x=>![0,6].includes(new Date(x+"T00:00:00Z").getUTCDay());
const session=x=>["MORNING","EVENING"].includes(x);
const count=(x,max=24000)=>Number.isInteger(x)&&x>=0&&x<=max;
const bool=x=>typeof x==="boolean";
const criterion=(k,v)=>typeof v==="string"&&(k==="PAIR"?/^[0-9]{2}$/.test(v):["DIGIT","TENS","ONES"].includes(k)?/^[0-9]$/.test(v):k==="DOUBLE"?v==="":k==="PARITY"&&["EE","EO","OE","OO"].includes(v));
export const analyticsFields=a=>a.view==="SUCCESS_ARCHIVE"?["view","period"]:a.view==="HISTORY_ANALYSIS"?["view","start","end","date","session"]:["view","start","end","sourceKind","sourceValue","sourceScope","relation",...(Object.hasOwn(a,"targetKind")?["targetKind","targetValue"]:[])];
export function validAnalyticsAction(a){
 if(!a||!analyticsViews.includes(a.view)||!exact(a,analyticsFields(a)))return false;
 if(a.view==="SUCCESS_ARCHIVE")return [10,20].includes(a.period);
 if(!day(a.start)||!day(a.end)||a.start>a.end||(Date.parse(a.end)-Date.parse(a.start))/86400000>365)return false;
 if(a.view==="HISTORY_ANALYSIS")return day(a.date)&&a.end<=a.date&&weekday(a.date)&&session(a.session);
 return validResearchCriteria(a);
}
export function validResearchCriteria(a){
 return criterion(a.sourceKind,a.sourceValue)&&(!Object.hasOwn(a,"targetKind")||criterion(a.targetKind,a.targetValue))&&
 ["AM","PM","ALL"].includes(a.sourceScope)&&["SAME_DAY_PM","NEXT_DRAW"].includes(a.relation)&&(a.relation!=="SAME_DAY_PM"||a.sourceScope==="AM");
}
const slot=x=>exact(x,["date","session"])&&day(x.date)&&weekday(x.date)&&session(x.session);
const slotOrder=x=>x.date+"-"+(x.session==="MORNING"?"0":"1");
const freq=(xs,n,len=2)=>Array.isArray(xs)&&xs.length<=10**len&&xs.every((x,i)=>exact(x,["digit","count"])&&typeof x.digit==="string"&&x.digit.length===len&&/^[0-9]+$/.test(x.digit)&&count(x.count)&&x.count>0&&(!i||xs[i-1].digit<x.digit))&&xs.reduce((a,x)=>a+x.count,0)===n;
const matches=(kind,value,digit)=>kind==="PAIR"?digit===value:kind==="DIGIT"?digit.includes(value):kind==="TENS"?digit[0]===value:kind==="ONES"?digit[1]===value:kind==="DOUBLE"?digit[0]===digit[1]:digit.split("").map(x=>Number(x)%2?"O":"E").join("")===value;
export function validateAnalyticsResult(r,a){
 if(!exact(r,["scope","status","action","observedAt","analytics"]))return false;
 const x=r.analytics;
 if(a.view==="SUCCESS_ARCHIVE"){
  if(!exact(x,["confirmedInWindow","scoredDraws","newest","oldest","tabs"])||!count(x.confirmedInWindow,a.period)||!count(x.scoredDraws,x.confirmedInWindow)||!exact(x.tabs,["CURRENT","BORN","MATH"]))return false;
  if(x.confirmedInWindow===0?x.newest!==null||x.oldest!==null:!slot(x.newest)||!slot(x.oldest)||slotOrder(x.newest)<slotOrder(x.oldest)||(slotOrder(x.newest)===slotOrder(x.oldest))!==(x.confirmedInWindow===1))return false;
  return Object.values(x.tabs).every(t=>exact(t,["eligible","correct","percent"])&&count(t.eligible,x.scoredDraws)&&count(t.correct,t.eligible)&&t.percent===(t.eligible?Math.floor(t.correct*100/t.eligible):null));
 }
 if(a.view==="HISTORY_ANALYSIS"){
  if(!exact(x,["cutoff","sameSlot","currentWeek","previousWeek","pattern"])||!slot(x.cutoff)||x.cutoff.date!==a.date||x.cutoff.session!==a.session)return false;
  const s=x.sameSlot,c=x.currentWeek,p=x.previousWeek,q=x.pattern;
  if(!exact(s,["samples","pairs","singles","tens","ones"])||!count(s.samples,53)||!freq(s.pairs,s.samples)||!freq(s.singles,s.samples*2,1)||!freq(s.tens,s.samples,1)||!freq(s.ones,s.samples,1))return false;
  for(let i=0;i<10;i++){
   const k=String(i),t=s.pairs.filter(z=>z.digit[0]===k).reduce((n,z)=>n+z.count,0),o=s.pairs.filter(z=>z.digit[1]===k).reduce((n,z)=>n+z.count,0);
   if(t!==(s.tens.find(z=>z.digit===k)?.count??0)||o!==(s.ones.find(z=>z.digit===k)?.count??0)||t+o!==(s.singles.find(z=>z.digit===k)?.count??0))return false;
  }
  if(!exact(c,["observed","completeThroughTarget"])||!count(c.observed,9)||!bool(c.completeThroughTarget)||!exact(p,["start","observed","expected","complete"])||!day(p.start)||new Date(p.start+"T00:00:00Z").getUTCDay()!==1||!count(p.expected,10)||!count(p.observed,p.expected)||p.complete!==(p.expected>0&&p.observed===p.expected))return false;
  const target=new Date(a.date+"T00:00:00Z"),prev=new Date(target.getTime()-(target.getUTCDay()-1+7)*86400000);
  return p.start===prev.toISOString().slice(0,10)&&exact(q,["eligible","matched","missingFollowing"])&&bool(q.eligible)&&count(q.matched)&&count(q.missingFollowing)&& (q.eligible||q.matched===0&&q.missingFollowing===0);
 }
 if(!exact(x,["cutoff","sources","observed","matches","other","missing","pending","outside","frequency","matchedFrequency"])||!slot(x.cutoff)||![x.sources,x.observed,x.matches,x.other,x.missing,x.pending,x.outside].every(n=>count(n,a.view==="HISTORY_RESEARCH_ALL"?24000:732)))return false;
 if(x.sources!==x.observed+x.missing+x.pending+x.outside||!freq(x.frequency,x.observed)||!freq(x.matchedFrequency,x.matches))return false;
 if(!Object.hasOwn(a,"targetKind"))return x.matches===0&&x.other===0;
 return x.observed===x.matches+x.other&&x.frequency.every(y=>(x.matchedFrequency.find(z=>z.digit===y.digit)?.count??0)===(matches(a.targetKind,a.targetValue,y.digit)?y.count:0))&&x.matchedFrequency.every(y=>x.frequency.some(z=>z.digit===y.digit));
}
