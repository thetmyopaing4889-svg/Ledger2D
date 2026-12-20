// Version 5+ typed native read contract.
import {directoryScopes,directoryReadTools,directoryScopeForTool,validDirectoryAction,validateDirectoryResult,directoryEmpty} from "./directory-read.mjs"; // Only explicit, bounded, local snapshots.
// No direct database queries, mutation, network refresh, or guessed session.
const scopes=Object.freeze({read_saved_draw:"draw_result",read_working_context:"working_context"});
const enc=new TextEncoder();
const exact=(v,keys)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const date=v=>typeof v==="string"&&/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(v)&&v.slice(0,4)!=="0000"&&
 Number.isFinite(Date.parse(v+"T00:00:00Z"))&&new Date(v+"T00:00:00Z").toISOString().slice(0,10)===v;
const calendarDays=a=>Math.round((Date.parse(a.end)-Date.parse(a.start))/86400000)+1;
export const validCalendarAction=a=>!!a&&(exact(a,["start","end"])||exact(a,["start","end","session"]))&&
 date(a.start)&&date(a.end)&&calendarDays(a)>=1&&calendarDays(a)<=7&&(!Object.hasOwn(a,"session")||session(a.session));
export const calendarTool={type:"function",function:{name:"read_draw_calendar",description:"Read 1–7 explicit consecutive calendar dates of stored draw evidence from the phone in one snapshot. Optional MORNING or EVENING; omit session only when both requested. No live refresh or financial totals. Saved winner, archive, cached digit, raw OFF markers, manual lock and user closed date remain separate. Includes missing dates and weekends; not the projected UI calendar. For a longer period use separate explicit date ranges.",parameters:{type:"object",properties:{start:{type:"string",description:"Inclusive YYYY-MM-DD"},end:{type:"string",description:"Inclusive YYYY-MM-DD, maximum 7 days"},session:{type:"string",enum:["MORNING","EVENING"]}},required:["start","end"],additionalProperties:false}}};
const session=v=>["MORNING","EVENING"].includes(v);
const timestamp=v=>Number.isSafeInteger(v)&&v>=0;
const digit=v=>v===null||(typeof v==="string"&&/^[0-9]{2}$/.test(v));
export const typedScopeForTool=name=>Object.hasOwn(scopes,name)?scopes[name]:directoryScopeForTool(name);
export const validTypedScope=scope=>Object.values(scopes).includes(scope)||scope==="draw_calendar"||directoryScopes.includes(scope);
export function validTypedAction(scope,a){
 if(scope==="draw_calendar")return validCalendarAction(a);
 if(directoryScopes.includes(scope))return validDirectoryAction(scope,a);
 if(scope==="working_context")return !!exact(a,[]);
 return scope==="draw_result"&&!!exact(a,["date","session"])&&date(a.date)&&session(a.session);
}
export const typedReadTools=[
 {type:"function",function:{name:"read_saved_draw",description:"Read one date and MORNING or EVENING session from the actual phone, without fetching or modifying data. Distinct saved operational winner, historical archive digit, cached live digit, manual lock and registered closed-day flag. Results may disagree or be absent. Never treat them as a live official update or guess a date/session. Ask for missing scope.",parameters:{type:"object",properties:{date:{type:"string",description:"Exact YYYY-MM-DD calendar date"},session:{type:"string",enum:["MORNING","EVENING"]}},required:["date","session"],additionalProperties:false}}},
 {type:"function",function:{name:"read_working_context",description:"Read the app's currently selected working date and MORNING or EVENING, not today's clock, an official draw result or a permission to enter a bet. Read only.",parameters:{type:"object",properties:{},required:[],additionalProperties:false}}}
];
export const typedReadToolsV6=[...typedReadTools,...directoryReadTools];
export function validateTypedResult(result,scope,action){
 if(scope==="draw_calendar"){
  if(!validCalendarAction(action)||!result||result.scope!==scope||enc.encode(JSON.stringify(result)).length>10000)return null;
  if(result.status==="unavailable")return exact(result,["scope","status"])?result:null;
  if(!exact(result,["scope","status","action","observedAt","rows"])||result.status!=="ok"||
    !validCalendarAction(result.action)||result.action.start!==action.start||result.action.end!==action.end||
    result.action.session!==action.session||!timestamp(result.observedAt)||!Array.isArray(result.rows))return null;
  const sessions=action.session?[action.session]:["MORNING","EVENING"];
  if(result.rows.length!==calendarDays(action)*sessions.length)return null;
  for(let i=0;i<result.rows.length;i++){
   const d=new Date(Date.parse(action.start)+Math.floor(i/sessions.length)*86400000).toISOString().slice(0,10);
   const row=result.rows[i];
   if(!row||typeof row!=="object"||Array.isArray(row))return null;
   const {archiveOffMarker,liveOffMarker,...draw}=row;
   if(typeof archiveOffMarker!=="boolean"||typeof liveOffMarker!=="boolean"||
     !validateTypedResult(draw,"draw_result",{date:d,session:sessions[i%sessions.length]})||draw.status!=="ok"||
     draw.observedAt!==result.observedAt||(archiveOffMarker&&(!draw.archiveRowPresent||draw.archiveDigit!==null))||
     (liveOffMarker&&(!draw.liveRowPresent||draw.liveDigit!==null)))return null;
   if(i%sessions.length===1){
    const first=result.rows[i-1];
    if(first.closedDay!==draw.closedDay||first.archiveRowPresent!==draw.archiveRowPresent||first.liveRowPresent!==draw.liveRowPresent)return null;
   }
  }
  return result;
 }
 if(directoryScopes.includes(scope))return validateDirectoryResult(result,scope,action);
 if(!validTypedAction(scope,action)||!result||result.scope!==scope||enc.encode(JSON.stringify(result)).length>1200)return null;
 if(result.status==="unavailable"&&exact(result,["scope","status"]))return result;
 if(result.status!=="ok"||!date(result.date)||!session(result.session)||!timestamp(result.observedAt))return null;
 if(scope==="working_context")return exact(result,["scope","status","date","session","observedAt"])?result:null;
 const fields=["scope","status","date","session","observedAt","savedDigit","savedUpdatedAt","archiveRowPresent","archiveDigit","liveRowPresent","liveDigit","liveSourceAt","manualLock","closedDay","conflict"];
 if(!exact(result,fields)||result.date!==action.date||result.session!==action.session||
 ![result.savedDigit,result.archiveDigit,result.liveDigit].every(digit)||
 ![result.archiveRowPresent,result.liveRowPresent,result.manualLock,result.closedDay,result.conflict].every(v=>typeof v==="boolean")||
 (result.savedDigit===null?result.savedUpdatedAt!==null:!timestamp(result.savedUpdatedAt))||
 (result.liveSourceAt!==null&&!timestamp(result.liveSourceAt))||
 (!result.archiveRowPresent&&result.archiveDigit!==null)||
 (!result.liveRowPresent&&(result.liveDigit!==null||result.liveSourceAt!==null)))return null;
 const conflict=new Set([result.savedDigit,result.archiveDigit,result.liveDigit].filter(v=>v!==null)).size>1;
 return result.conflict===conflict?result:null;
}
export function typedReadEmpty(result){
 if(result.scope==="draw_calendar")return result.status==="ok"?result.rows.every(typedReadEmpty):null;
 if(directoryScopes.includes(result.scope))return directoryEmpty(result);
 if(result.status!=="ok"||result.scope==="working_context")return null;
 return result.savedDigit===null&&!result.archiveRowPresent&&!result.liveRowPresent&&!result.manualLock&&!result.closedDay;
}
