// v8 declarative native read composition. No arbitrary code or write authority.
// Gateway validates plan, dependencies, native result schemas and exact arithmetic.
import {validScope,validateNativeResult} from "./native.mjs";
import {typedScopeForTool,validTypedAction,validateTypedResult} from "./typed-read.mjs";
const enc=new TextEncoder(),bytes=x=>enc.encode(JSON.stringify(x)).length;
const exact=(v,keys)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const id=s=>typeof s==="string"&&/^[a-z][a-z0-9_]{0,15}$/.test(s);
const allowed=["read_directory_count","read_working_context","read_saved_draw","read_directory_identity","read_session_summary"];
const fields=["entryCount","stake","commission","payout","agents","customers"];
export const MAX_COMPOUND_STEPS=6, MAX_COMPOUND_RESULT=16000;
export const compoundTool={type:"function",function:{name:"run_cherry_compound",description:"Perform 2–6 ordered existing read-only operations or exact same-field arithmetic in one phone handoff. Optional prior-step references in read args: date/session from read_working_context, id from a unique read_directory_identity of the same kind. Reference syntax {ref:stepId,field:date|session|id}. calculate args are {operation:sum|difference,field:entryCount|stake|commission|payout|agents|customers,sources:[prior step IDs]}; difference has exactly two sources. Values are exact integer strings, no mixed units, payouts with no saved winner and ambiguous/missing reads block dependent operations. Independent steps continue. Each read is a separate snapshot, not an atomic whole-plan snapshot. No external fetch, prediction, write, full statement or arbitrary code. Use direct tools instead when appropriate.",parameters:{type:"object",properties:{steps:{type:"array",minItems:2,maxItems:6,items:{type:"object",properties:{id:{type:"string",description:"Unique lowercase step ID, up to 16 characters"},tool:{type:"string",enum:[...allowed,"calculate"]},args:{type:"object",description:"Existing typed read arguments, supported prior-step references, or calculate arguments described above"}},required:["id","tool","args"],additionalProperties:false}}},required:["steps"],additionalProperties:false}}};
const ref=(v)=>exact(v,["ref","field"])&&id(v.ref)&&["date","session","id"].includes(v.field);
const readScope=(tool,args)=>tool==="read_directory_count"?args.scope:typedScopeForTool(tool);
function validRead(tool,args){
 return tool==="read_directory_count"?exact(args,["scope"])&&validScope(args.scope):validTypedAction(readScope(tool,args),args);
}
// Only these deliberate references may flow into native read arguments; no arbitrary JSON paths.
function placeholder(key,value,step,prior){
 if(!ref(value)||value.field!==key)return undefined;
 const source=prior.get(value.ref);
 if(!source)return undefined;
 if((key==="date"||key==="session")&&source.tool==="read_working_context")return key==="date"?"2000-01-01":"MORNING";
 if(key==="id"&&source.tool==="read_directory_identity"&&source.args.kind===step.args.kind)return "1";
 return undefined;
}
function sourceSupports(field,source){
 if(!source)return false;
 if(source.tool==="calculate")return source.args.field===field;
 if(source.tool==="read_session_summary")return ["entryCount","stake","commission","payout"].includes(field);
 if(source.tool==="read_directory_count")return ["agents","customers"].includes(field)&&(source.args.scope==="both"||source.args.scope===field);
 return false;
}
export function validCompoundAction(a){
 if(!exact(a,["steps"])||!Array.isArray(a.steps)||a.steps.length<2||a.steps.length>MAX_COMPOUND_STEPS||bytes(a)>4200)return false;
 const prior=new Map();
 for(const s of a.steps){
  if(!exact(s,["id","tool","args"])||!id(s.id)||prior.has(s.id)||!s.args||typeof s.args!=="object"||Array.isArray(s.args))return false;
  if(s.tool==="calculate"){
   const x=s.args;
   if(!exact(x,["operation","field","sources"])||!["sum","difference"].includes(x.operation)||!fields.includes(x.field)||!Array.isArray(x.sources)||x.sources.length<2||x.sources.length>MAX_COMPOUND_STEPS||new Set(x.sources).size!==x.sources.length||
    (x.operation==="difference"&&x.sources.length!==2)||!x.sources.every(k=>id(k)&&sourceSupports(x.field,prior.get(k))))return false;
  }else{
   if(!allowed.includes(s.tool))return false;
   const transformed=Object.create(null);
   for(const [k,v] of Object.entries(s.args)){
    if(typeof v==="string")transformed[k]=v;
    else {const replacement=placeholder(k,v,s,prior);if(replacement===undefined)return false;transformed[k]=replacement;}
   }
   if(!validRead(s.tool,transformed))return false;
  }
  prior.set(s.id,s);
 }
 return true;
}
function resolveArgs(step,previous){
 const out=Object.create(null);
 for(const [key,v] of Object.entries(step.args)){
  if(typeof v==="string"){out[key]=v;continue;}
  const e=previous.get(v.ref);
  if(e?.status!=="ok")return null;
  const found=key==="id"?(e.result.matchCount===1?e.result.matches[0].id:null):e.result[key];
  if(typeof found!=="string")return null;
  out[key]=found;
 }
 return validRead(step.tool,out)?out:null;
}
function decimal(v){
 if(typeof v==="number"&&Number.isSafeInteger(v)&&v>=0)return BigInt(v);
 if(typeof v==="string"&&/^-?(0|[1-9][0-9]{0,23})$/.test(v))return BigInt(v);
 return null;
}
function calculate(step,previous){
 const vals=[];
 for(const k of step.args.sources){
  const e=previous.get(k);if(e?.status!=="ok")return null;
  const r=e.result;
  const v=r.scope==="calculation"?r.value:r.scope==="session_summary"?r.summary?.[step.args.field]:r[step.args.field];
  const n=decimal(v);if(n===null)return null;vals.push(n);
 }
 return {scope:"calculation",status:"ok",field:step.args.field,value:(step.args.operation==="sum"?vals.reduce((a,b)=>a+b,0n):vals[0]-vals[1]).toString()};
}
export function validateCompoundResult(result,action){
 if(!validCompoundAction(action)||!result||result.scope!=="compound_read"||bytes(result)>MAX_COMPOUND_RESULT)return null;
 if(result.status==="unavailable"&&exact(result,["scope","status"]))return result;
 if(!exact(result,["scope","status","steps"])||result.status!=="ok"||!Array.isArray(result.steps)||result.steps.length!==action.steps.length)return null;
 const prior=new Map();
 for(let i=0;i<action.steps.length;i++){
  const s=action.steps[i],e=result.steps[i];
  if(!e||e.id!==s.id)return null;
  const resolved=s.tool==="calculate"?calculate(s,prior):resolveArgs(s,prior);
  if(resolved===null){
   if(!exact(e,["id","status"])||e.status!=="blocked")return null;
  }else{
   if(!exact(e,["id","status","result"])||!["ok","unavailable"].includes(e.status)||e.result?.status!==e.status)return null;
   if(s.tool==="calculate"){
    if(e.status!=="ok"||!exact(e.result,["scope","status","field","value"])||Object.keys(resolved).some(k=>e.result[k]!==resolved[k]))return null;
   }else{
    const scope=readScope(s.tool,resolved);
    if(!(validScope(scope)?validateNativeResult(e.result,scope):validateTypedResult(e.result,scope,resolved)))return null;
   }
  }
  prior.set(s.id,e);
 }
 return result;
}
export function compoundReceipt(result){
 if(result?.scope!=="compound_read"||result.status!=="ok")return null;
 const out={ok:0,unavailable:0,blocked:0};
 for(const e of result.steps)out[e.status]++;
 return out;
}
