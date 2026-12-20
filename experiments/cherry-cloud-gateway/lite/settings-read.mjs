import {validReportAction} from "./agent-report.mjs";
export const settingsViews=["APP_SETTINGS","HISTORY_RECOVERY"];
const exact=(v,k)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===k.length&&k.every(x=>Object.hasOwn(v,x));
const count=x=>Number.isInteger(x)&&x>=0&&x<=2147483647;
const id=x=>typeof x==="string"&&/^[1-9][0-9]{0,18}$/.test(x)&&BigInt(x)<=9223372036854775807n;
const label=x=>typeof x==="string"&&x.trim().length>0&&new TextEncoder().encode(x).length<=180&&!/[\x00-\x1f\x7f]/.test(x);
const profile=x=>exact(x,["id","name"])&&id(x.id)&&label(x.name);
const date=x=>validReportAction({agentId:"1",view:"REPORT",start:x,end:x});
export const validSettingsAction=a=>exact(a,["view"])&&settingsViews.includes(a.view);
export function validateSettingsResult(r,a){
 if(!exact(r,["scope","status","action","observedAt","settings"]))return false;
 const s=r.settings;
 if(a.view==="APP_SETTINGS"){
  if(!exact(s,["language","agent","customer","agentSelection","customerSelection"])||!["my","en"].includes(s.language))return false;
  for(const key of ["agent","customer"]){
   const state=s[key+"Selection"];
   if(!["SELECTED","UNSET","STALE"].includes(state)||!(state==="SELECTED"?profile(s[key]):s[key]===null))return false;
  }
  return s.customer===null||s.agent!==null;
 }
 if(!exact(s,["state","result"])||!["IDLE","WORKING","FINISHED","ERROR"].includes(s.state))return false;
 if(s.state!=="FINISHED")return s.result===null;
 const x=s.result;
 return exact(x,["initial","from","through","history","daily","winners","pending","conflicts","sourceUnavailable"])&&
  typeof x.initial==="boolean"&&typeof x.sourceUnavailable==="boolean"&&date(x.from)&&date(x.through)&&
  [x.history,x.daily,x.winners,x.pending,x.conflicts].every(count)&&
  (!x.initial||x.daily===0&&x.winners===0&&!x.sourceUnavailable)&&
  (!x.initial||x.through>=x.from||[x.history,x.pending,x.conflicts].every(n=>n===0));
}
