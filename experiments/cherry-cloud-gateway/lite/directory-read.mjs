// Version 6: bounded exact directory resolution and session aggregates. No personal contacts or raw entries.
const bytes=v=>new TextEncoder().encode(v).length;
const exact=(v,keys)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const decimal=v=>typeof v==="string"&&/^(0|[1-9][0-9]{0,18})$/.test(v)&&BigInt(v)<=9223372036854775807n;
const id=v=>decimal(v)&&v!=="0";
const name=v=>typeof v==="string"&&v.trim().length>0&&bytes(v)<=180&&!/[\x00-\x1f\x7f]/.test(v);
export const directoryScopes=["directory_identity","session_summary"];
const properties={kind:{type:"string",enum:["agent","customer"]},name:{type:"string",description:"Exact saved name OR id. In Burmese, မိုးမိုးဒိုင်ရဲ့ means agent မိုးမိုး. Exclude unquoted role words ဒိုင် or ထိုးသား and possessives. Keep a quoted name intact. Never guess or fuzzy match."},id:{type:"string",description:"Known positive decimal ID, never guess. Specify name OR id."},agentId:{type:"string",description:"Optional known current parent agent ID to disambiguate a customer only."}};
const date=v=>typeof v==="string"&&/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(v)&&!v.startsWith("0000")&&Number.isFinite(Date.parse(v+"T00:00:00Z"))&&new Date(v+"T00:00:00Z").toISOString().slice(0,10)===v;
const session=v=>["MORNING","EVENING"].includes(v);
export const directoryReadTools=[
 {type:"function",function:{name:"read_directory_identity",description:"Find exact registered agent (ဒိုင်) or customer (ထိုးသား) by one known ID or exact name. Optional current parent agentId only for customer. Return at most three identity matches, exact match count; clarify duplicates, do not guess. No contacts or writes.",parameters:{type:"object",properties,required:["kind"],additionalProperties:false}}},
 {type:"function",function:{name:"read_session_summary",description:"Read accepted entry count, total stake, stored commission, saved operational winning digit and payout (only when winner saved) for one exact agent or customer identity and explicit date/session. Customer totals belong to that customer ID, not necessarily historical parent agent. No full statement, rebate, net balance, prediction, contact details or write. If ambiguous or missing, do not return financial values.",parameters:{type:"object",properties:{...properties,date:{type:"string",description:"Exact YYYY-MM-DD"},session:{type:"string",enum:["MORNING","EVENING"]}},required:["kind","date","session"],additionalProperties:false}}}
];
export const directoryScopeForTool=n=>n==="read_directory_identity"?"directory_identity":n==="read_session_summary"?"session_summary":null;
export function validDirectoryAction(scope,a){
 if(!directoryScopes.includes(scope)||!a||typeof a!=="object"||Array.isArray(a)||!["agent","customer"].includes(a.kind))return false;
 const byName=Object.hasOwn(a,"name"),byId=Object.hasOwn(a,"id"),byParent=Object.hasOwn(a,"agentId");
 if(byName===byId||(byName?!name(a.name):!id(a.id))||(byParent&&(a.kind!=="customer"||!id(a.agentId))))return false;
 return !!exact(a,["kind",byName?"name":"id",...(byParent?["agentId"]:[]),...(scope==="session_summary"?["date","session"]:[])])&&
 (scope!=="session_summary"||(date(a.date)&&session(a.session)));
}
export function validateDirectoryResult(result,scope,action){
 if(!validDirectoryAction(scope,action)||!result||result.scope!==scope||bytes(JSON.stringify(result))>2400)return null;
 if(result.status==="unavailable"&&exact(result,["scope","status"]))return result;
 const isSummary=scope==="session_summary";
 if(!exact(result,["scope","status","kind","observedAt","matchCount","matches",...(isSummary?["date","session","summary"]:[])])||
 result.status!=="ok"||result.kind!==action.kind||!Number.isSafeInteger(result.observedAt)||result.observedAt<0||
 !Number.isSafeInteger(result.matchCount)||result.matchCount<0||!Array.isArray(result.matches)||result.matches.length!==Math.min(3,result.matchCount)||
 (action.id!==undefined&&result.matchCount>1))return null;
 let previous=0n;
 for(const m of result.matches){
  if(!exact(m,action.kind==="agent"?["id","name"]:["id","name","agentId","agentName"])||!id(m.id)||!name(m.name)||BigInt(m.id)<=previous||
   (action.id!==undefined&&m.id!==action.id)||(action.name!==undefined&&m.name!==action.name)||
   (action.kind==="customer"&&(!id(m.agentId)||!name(m.agentName)||(action.agentId!==undefined&&m.agentId!==action.agentId))))return null;
  previous=BigInt(m.id);
 }
 if(isSummary){
  if(result.date!==action.date||result.session!==action.session)return null;
  if(result.matchCount!==1)return result.summary===null?result:null;
  const s=result.summary;
  if(!exact(s,["entryCount","stake","commission","savedDigit","payout"])||!Number.isSafeInteger(s.entryCount)||s.entryCount<0||!decimal(s.stake)||!decimal(s.commission)||
   (s.savedDigit===null?s.payout!==null:typeof s.savedDigit!=="string"||!/^\d{2}$/.test(s.savedDigit)||!decimal(s.payout))||
   (s.entryCount===0&&(s.stake!=="0"||s.commission!=="0"||(s.payout!==null&&s.payout!=="0"))))return null;
 }
 return result;
}
export function directoryResolution(result){
 if(result.status!=="ok"||!directoryScopes.includes(result.scope))return null;
 return result.matchCount===0?"not_found":result.matchCount>1?"ambiguous":"matched";
}
export function directoryEmpty(result){
 if(result.status!=="ok")return null;
 if(result.scope==="directory_identity")return result.matchCount===0?true:result.matchCount===1?false:null;
 return result.matchCount===1?result.summary.entryCount===0:null;
}
