import {validAnalyticsAction,validateAnalyticsResult} from "./history-analytics.mjs";
import {validReportAction} from "./agent-report.mjs";
export const researchEvidenceView="HISTORY_RESEARCH_EVIDENCE",researchAuditView="HISTORY_RESEARCH_AUDIT";
export const researchDetailViews=[researchEvidenceView,researchAuditView];
const exact=(o,k)=>o&&typeof o==="object"&&!Array.isArray(o)&&Object.keys(o).length===k.length&&k.every(x=>Object.hasOwn(o,x));
const count=(x,max=24000)=>Number.isInteger(x)&&x>=0&&x<=max;
const digest=x=>typeof x==="string"&&/^[a-f0-9]{64}$/.test(x);
const day=x=>typeof x==="string"&&x>="1900-01-01"&&x<="9998-12-31"&&validReportAction({agentId:"1",view:"REPORT",start:x,end:x});
const weekday=d=>![0,6].includes(new Date(d+"T00:00:00Z").getUTCDay());
const slot=x=>exact(x,["date","session"])&&day(x.date)&&weekday(x.date)&&["MORNING","EVENING"].includes(x.session);
const order=x=>x.date+(x.session==="MORNING"?"0":"1");
const draw=x=>exact(x,["date","session","digit","source"])&&slot({date:x.date,session:x.session})&&typeof x.digit==="string"&&/^[0-9]{2}$/.test(x.digit)&&["DAILY","HISTORY","WINNER"].includes(x.source);
const baseKeys=["view","start","end","sourceKind","sourceValue","sourceScope","relation","evidenceFilter"];
export const researchDetailFields=a=>a.view===researchAuditView?["view",...(Object.hasOwn(a,"start")?["start","end"]:[])]:[...baseKeys,...(Object.hasOwn(a,"targetKind")?["targetKind","targetValue"]:[]),...(Object.hasOwn(a,"offset")?["offset","snapshot"]:[])];
function query(a){const {offset,snapshot,evidenceFilter,...q}=a;return {...q,view:"HISTORY_RESEARCH"};}
export function validResearchDetail(a){
 if(!a||!researchDetailViews.includes(a.view)||!exact(a,researchDetailFields(a)))return false;
 if(a.view===researchAuditView)return !Object.hasOwn(a,"start")||day(a.start)&&day(a.end)&&validReportAction({agentId:"1",view:"REPORT",start:a.start,end:a.end});
 return ["ALL","MATCH","OTHER","UNAVAILABLE"].includes(a.evidenceFilter)&&(!["MATCH","OTHER"].includes(a.evidenceFilter)||Object.hasOwn(a,"targetKind"))&&
  validAnalyticsAction(query(a))&&(!Object.hasOwn(a,"offset")||count(a.offset,732)&&a.offset>=25&&a.offset%25===0&&digest(a.snapshot));
}
const match=(k,v,d)=>k==="PAIR"?v===d:k==="DIGIT"?d.includes(v):k==="TENS"?d[0]===v:k==="ONES"?d[1]===v:k==="DOUBLE"?d[0]===d[1]:d.split("").map(x=>Number(x)%2?"O":"E").join("")===v;
function validateEvidenceRows(rows,a,s,complete){
 let last=null;
 const counts={OBSERVED:0,MATCH:0,OTHER:0,MISSING:0,PENDING:0,OUT_OF_RANGE:0},frequency=new Map(),matched=new Map();
 for(const e of rows){
  if(!exact(e,["source","expected","following","status"])||!draw(e.source)||!slot(e.expected)||
    e.source.date<a.start||e.source.date>a.end||order(e.source)>=order(s.cutoff))return false;
  // Native UI is newest-first. Source criterion and declared AM/PM scope must match.
  if(last&&order(last)<=order(e.source)||!match(a.sourceKind,a.sourceValue,e.source.digit)||
     a.sourceScope!=="ALL"&&e.source.session!==(a.sourceScope==="AM"?"MORNING":"EVENING"))return false;
  if(e.source.session==="MORNING"){if(e.expected.date!==e.source.date||e.expected.session!=="EVENING")return false;}
  else if(a.relation!=="NEXT_DRAW"||e.expected.date<=e.source.date||e.expected.session!=="MORNING")return false;
  const outside=e.expected.date<a.start||e.expected.date>a.end,arrived=order(e.expected)<order(s.cutoff);
  if(e.following!==null&&(!draw(e.following)||order(e.following)!==order(e.expected)||outside||!arrived))return false;
  const expected=outside?"OUT_OF_RANGE":!arrived?"PENDING":e.following===null?"MISSING":
    !Object.hasOwn(a,"targetKind")?"OBSERVED":match(a.targetKind,a.targetValue,e.following.digit)?"MATCH":"OTHER";
  if(e.status!==expected||a.evidenceFilter==="MATCH"&&expected!=="MATCH"||a.evidenceFilter==="OTHER"&&expected!=="OTHER"||
     a.evidenceFilter==="UNAVAILABLE"&&e.following!==null)return false;
  counts[expected]++;
  if(e.following!==null){
   const d=e.following.digit;frequency.set(d,(frequency.get(d)??0)+1);
   if(expected==="MATCH")matched.set(d,(matched.get(d)??0)+1);
  }
  last=e.source;
 }
 const expectedCounts={OBSERVED:s.observed-s.matches-s.other,MATCH:s.matches,OTHER:s.other,MISSING:s.missing,PENDING:s.pending,OUT_OF_RANGE:s.outside};
 for(const [key,n] of Object.entries(counts)){
  const required=complete&&(a.evidenceFilter==="ALL"||a.evidenceFilter===key||a.evidenceFilter==="UNAVAILABLE"&&["MISSING","PENDING","OUT_OF_RANGE"].includes(key));
  if(required?n!==expectedCounts[key]:n>expectedCounts[key])return false;
 }
 for(const [map,list,required] of [[frequency,s.frequency,complete&&a.evidenceFilter==="ALL"],[matched,s.matchedFrequency,complete&&["ALL","MATCH"].includes(a.evidenceFilter)]]){
  if([...map].some(([d,n])=>n>(list.find(v=>v.digit===d)?.count??0))||required&&list.some(v=>(map.get(v.digit)??0)!==v.count))return false;
 }
 return true;
}
const same=(r,a)=>r?.scope==="dashboard_detail"&&r.status==="ok"&&r.snapshot===a.snapshot&&researchDetailFields(a).filter(k=>k!=="offset"&&k!=="snapshot").every(k=>r.action?.[k]===a[k])&&researchDetailFields(a).filter(k=>k!=="offset"&&k!=="snapshot").length===researchDetailFields(r.action).filter(k=>k!=="offset"&&k!=="snapshot").length;
export const verifiedResearchPage=(steps,a)=>a.offset===undefined||steps.some(({result:r})=>same(r,a)&&r.nextOffset===a.offset);
export function researchPageMatches(steps,a,r){
 if(a.view!==researchEvidenceView||a.offset===undefined||r?.status==="unavailable")return true;
 const pages=new Map();
 for(const {result:q} of steps)if(same(q,a)){
  if(q.rowCount!==r.rowCount||JSON.stringify(q.analytics)!==JSON.stringify(r.analytics))return false;
  const offset=q.action.offset??0;
  if(pages.has(offset)&&JSON.stringify(pages.get(offset).rows)!==JSON.stringify(q.rows))return false;
  pages.set(offset,q);
 }
 const rows=[];
 for(let i=0;i<a.offset;i+=25){if(!pages.has(i))return false;rows.push(...pages.get(i).rows);}
 rows.push(...r.rows);
 return validateEvidenceRows(rows,a,r.analytics,r.nextOffset===null);
}
export function validateResearchDetail(r,a){
 if(a.view===researchEvidenceView){
  if(!exact(r,["scope","status","action","observedAt","analytics","rowCount","rows","snapshot","nextOffset"])||
    !digest(r.snapshot)||a.snapshot!==undefined&&r.snapshot!==a.snapshot||
    !validateAnalyticsResult({scope:r.scope,status:r.status,action:query(a),observedAt:r.observedAt,analytics:r.analytics},query(a)))return false;
  const s=r.analytics,offset=a.offset??0,total=a.evidenceFilter==="MATCH"?s.matches:a.evidenceFilter==="OTHER"?s.other:a.evidenceFilter==="UNAVAILABLE"?s.missing+s.pending+s.outside:s.sources;
  return r.rowCount===total&&Array.isArray(r.rows)&&r.rows.length===Math.min(25,total-offset)&&(!offset||offset<total)&&
    r.nextOffset===(offset+25<total?offset+25:null)&&validateEvidenceRows(r.rows,a,s,offset===0&&r.nextOffset===null);
 }
 if(!exact(r,["scope","status","action","observedAt","analytics"]))return false;
 const x=r.analytics;
 if(!exact(x,["cutoff","sourceRows","verifiedSlots","earliestVerified","latestVerified","invalidPairRows","nonWorkingDayRows","atOrAfterCutoffRows","duplicateSlotRows","conflictingSlots","expectedOpenSlots","unverifiedCount","coverageComplete","slots"])||
 !slot(x.cutoff)||![x.sourceRows,x.verifiedSlots,x.invalidPairRows,x.nonWorkingDayRows,x.atOrAfterCutoffRows,x.duplicateSlotRows,x.conflictingSlots].every(v=>count(v))||
 !count(x.expectedOpenSlots,100000)||!count(x.unverifiedCount,x.expectedOpenSlots)||x.verifiedSlots+x.unverifiedCount!==x.expectedOpenSlots||
 x.sourceRows!==x.verifiedSlots+x.invalidPairRows+x.nonWorkingDayRows+x.atOrAfterCutoffRows+x.duplicateSlotRows||
 x.conflictingSlots>Math.min(x.duplicateSlotRows,x.verifiedSlots)||x.coverageComplete!==(x.expectedOpenSlots>0&&x.unverifiedCount===0))return false;
 if(x.verifiedSlots===0){if(x.earliestVerified!==null||x.latestVerified!==null||x.expectedOpenSlots!==0)return false;}
 else if(!slot(x.earliestVerified)||!slot(x.latestVerified)||order(x.earliestVerified)>order(x.latestVerified)||order(x.latestVerified)>=order(x.cutoff)||
  (order(x.earliestVerified)===order(x.latestVerified))!==(x.verifiedSlots===1))return false;
 if(!Object.hasOwn(a,"start"))return x.slots===null;
 return Array.isArray(x.slots)&&x.slots.length<=Math.min(62,x.unverifiedCount)&&x.slots.every((v,i)=>slot(v)&&v.date>=a.start&&v.date<=a.end&&
  x.earliestVerified!==null&&v.date>=x.earliestVerified.date&&order(v)<order(x.cutoff)&&(!i||order(x.slots[i-1])>order(v)));
}
