import {validAnalyticsAction} from "./history-analytics.mjs";
export const detailViews=["HISTORY_DETAIL","RULE_INDEX","RULE_EVIDENCE"];
const exact=(x,ks)=>x&&typeof x==="object"&&!Array.isArray(x)&&Object.keys(x).length===ks.length&&ks.every(k=>Object.hasOwn(x,k));
const count=(x,max=24000)=>Number.isInteger(x)&&x>=0&&x<=max;
const bool=x=>typeof x==="boolean";
const key=x=>typeof x==="string"&&/^[A-Za-z0-9_#-]{1,100}$/.test(x);
const digit=x=>typeof x==="string"&&/^[0-9]{1,2}$/.test(x);
export const detailFields=a=>a.view==="RULE_EVIDENCE"?["view","bookId","ruleKey","period"]:a.view==="RULE_INDEX"?["view","offset",...(Object.hasOwn(a,"bookId")?["bookId"]:[])]:["view","date","session","start","end","check",...(a.check==="A06"?["stream","value"]:[])];
export function validDetailAction(a){
 if(!a||!detailViews.includes(a.view)||!exact(a,detailFields(a)))return false;
 if(a.view==="RULE_INDEX")return count(a.offset,1000)&&(!Object.hasOwn(a,"bookId")||key(a.bookId));
 if(a.view==="RULE_EVIDENCE")return key(a.bookId)&&key(a.ruleKey)&&[10,20].includes(a.period);
 return /^A0[1-8]$/.test(a.check)&&typeof a.check==="string"&&validAnalyticsAction({view:"HISTORY_ANALYSIS",date:a.date,session:a.session,start:a.start,end:a.end})&&
 (a.check!=="A06"||["morning","evening","combined"].includes(a.stream)&&digit(a.value));
}
const label=x=>exact(x,["id","title"])&&key(x.id)&&typeof x.title==="string"&&x.title.trim().length>0&&x.title.length<=240;
const order=x=>x.date+"-"+(x.session==="MORNING"?"0":"1");
const row=(r,a)=>exact(r,["date","session","digit"])&&typeof r.digit==="string"&&/^[0-9]{2}$/.test(r.digit)&&
 validAnalyticsAction({view:"HISTORY_ANALYSIS",date:r.date,session:r.session,start:r.date,end:r.date})&&order(r)<order(a);
const optional=(r,a)=>r===null||row(r,a);
const rows=(xs,a,max)=>Array.isArray(xs)&&xs.length<=max&&xs.every((r,i)=>row(r,a)&&(!i||order(xs[i-1])<order(r)));
const digits=xs=>Array.isArray(xs)&&xs.length<=10&&xs.every((x,i)=>typeof x==="string"&&/^[0-9]$/.test(x)&&(!i||xs[i-1]<x));
const freq=(xs,max=53)=>Array.isArray(xs)&&xs.length<=100&&xs.every((x,i)=>exact(x,["digit","count"])&&typeof x.digit==="string"&&/^[0-9]{2}$/.test(x.digit)&&count(x.count,max)&&x.count>0&&(!i||xs[i-1].digit<x.digit))&&xs.reduce((n,x)=>n+x.count,0)<=max;
const conditional=(c,source)=>exact(c,["source","matched","missing","frequency"])&&c.source===source&&count(c.matched,53)&&count(c.missing,53)&&c.matched+c.missing<=53&&freq(c.frequency)&&c.frequency.reduce((n,x)=>n+x.count,0)===c.matched&&(source!==null||c.matched===0&&c.missing===0);
export function validateDetailResult(r,a){
 if(!exact(r,["scope","status","action","observedAt","analytics"]))return false;
 const x=r.analytics;
 if(a.view==="RULE_INDEX"){
  return exact(x,["total","rows","nextOffset"])&&count(x.total,1000)&&a.offset<=x.total&&Array.isArray(x.rows)&&x.rows.length===Math.min(10,x.total-a.offset)&&x.rows.every(label)&&new Set(x.rows.map(y=>y.id)).size===x.rows.length&&x.nextOffset===(a.offset+x.rows.length<x.total?a.offset+x.rows.length:null);
 }
 if(a.view==="RULE_EVIDENCE"){
  if(!exact(x,["rule","confirmedInWindow","scoredInWindow","mark"])||!label(x.rule)||x.rule.id!==a.ruleKey||!count(x.confirmedInWindow,a.period)||!count(x.scoredInWindow,x.confirmedInWindow))return false;
  if(x.mark===null)return true;
  const m=x.mark,groups={OFFERED_PAIR:"OFFERED",RAW_PAIR:"DRAW",MATH_LONE:"DRAW",MATH_WAM:"DRAW",MATH_BREAK:"DRAW",OFFERED_LIFETIME:"BIRTH",RAW_LIFETIME:"BIRTH",EXCLUSION:"CUT"};
  return exact(m,["kind","group","correct","evaluated"])&&Object.hasOwn(groups,m.group)&&m.kind===groups[m.group]&&count(m.evaluated,1000000)&&m.evaluated>0&&count(m.correct,m.evaluated);
 }
 if(!exact(x,["cutoff","detail"])||!exact(x.cutoff,["date","session"])||x.cutoff.date!==a.date||x.cutoff.session!==a.session)return false;
 const d=x.detail;
 const monday=new Date(Date.parse(a.date)-(new Date(a.date).getUTCDay()-1)*86400000).toISOString().slice(0,10);
 const prev=new Date(Date.parse(monday)-7*86400000).toISOString().slice(0,10);
 switch(a.check){
 case "A01":return exact(d,["previousWeekComplete","missingDigits","returns"])&&bool(d.previousWeekComplete)&&digits(d.missingDigits)&&Array.isArray(d.returns)&&d.returns.length===d.missingDigits.length&&d.returns.every((t,i)=>exact(t,["digit","firstSeen","firstSeenVerified","missingWeeks","noReturnWeeks","unknownNextWeeks","firstReturnEpisodes"])&&t.digit===d.missingDigits[i]&&optional(t.firstSeen,a)&&(t.firstSeen===null||t.firstSeen.date>=monday&&t.firstSeen.digit.includes(t.digit))&&bool(t.firstSeenVerified)&&[t.missingWeeks,t.noReturnWeeks,t.unknownNextWeeks,t.firstReturnEpisodes].every(n=>count(n,53))&&t.noReturnWeeks+t.unknownNextWeeks+t.firstReturnEpisodes===t.missingWeeks);
 case "A02":return exact(d,["rows"])&&rows(d.rows,a,53)&&d.rows.every(t=>t.date>=a.start&&t.date<=a.end&&t.session===a.session&&new Date(t.date).getUTCDay()===new Date(a.date).getUTCDay());
 case "A03":return exact(d,["eligible","preceding","matched","missing"])&&bool(d.eligible)&&rows(d.preceding,a,9)&&d.preceding.every(t=>t.date>=monday)&&count(d.matched)&&count(d.missing)&&(d.eligible||d.matched===0&&d.missing===0);
 case "A04":return exact(d,["observed","expected","complete","rows","remainingDigits","repeated"])&&count(d.expected,10)&&count(d.observed,d.expected)&&d.complete===(d.expected>0&&d.observed===d.expected)&&rows(d.rows,a,10)&&d.rows.length===d.observed&&d.rows.every(t=>t.date>=prev&&t.date<monday)&&digits(d.remainingDigits)&&freq(d.repeated,d.observed);
 case "A05":return exact(d,["complete","remainingDigits","transitions"])&&bool(d.complete)&&digits(d.remainingDigits)&&Array.isArray(d.transitions)&&d.transitions.every(t=>exact(t,["result","newTens","newOnes","newlySeenDigits","verified"])&&bool(t.newTens)&&bool(t.newOnes)&&bool(t.verified)&&digits(t.newlySeenDigits)&&row(t.result,a)&&t.result.date>=monday&&t.newlySeenDigits.every(v=>t.result.digit.includes(v)))&&rows(d.transitions.map(t=>t.result),a,9);
 case "A06":return exact(d,["observed","unknownSlots","since","lastSeen","truncated"])&&count(d.observed,732)&&count(d.since,d.observed)&&bool(d.unknownSlots)&&bool(d.truncated)&&optional(d.lastSeen,a)&&(d.lastSeen===null?d.since===d.observed&&d.truncated:!d.truncated&&d.since<d.observed&&d.lastSeen.date>=a.start&&d.lastSeen.date<=a.end&&(a.stream==="combined"||d.lastSeen.session.toLowerCase()===a.stream)&&(a.value.length===1?d.lastSeen.digit.includes(a.value):d.lastSeen.digit===a.value));
 case "A07":return exact(d,["observed","complete","repeated"])&&count(d.observed,9)&&bool(d.complete)&&freq(d.repeated,d.observed);
 case "A08":return exact(d,["first","second","both","firstOnly","secondOnly"])&&optional(d.first,a)&&optional(d.second,a)&&(d.first===null||d.second===null||order(d.first)<order(d.second))&&conditional(d.firstOnly,d.first?.digit??null)&&conditional(d.secondOnly,d.second?.digit??null)&&conditional(d.both,d.first&&d.second?d.first.digit+" + "+d.second.digit:null)&&d.both.matched<=Math.min(d.firstOnly.matched,d.secondOnly.matched)&&d.both.missing<=Math.min(d.firstOnly.missing,d.secondOnly.missing);
 default:return false;
 }
}
