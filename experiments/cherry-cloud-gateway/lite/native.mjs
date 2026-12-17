import {validTypedAction} from "./typed-read.mjs";
// Stateless, read-only phone handoff. No DB credentials, arbitrary SQL, or write tools.
const enc=new TextEncoder(),dec=new TextDecoder("utf-8",{fatal:true});
const hex=bytes=>Array.from(new Uint8Array(bytes),x=>x.toString(16).padStart(2,"0")).join("");
const b64=bytes=>btoa(String.fromCharCode(...bytes)).replace(/\+/g,"-").replace(/\//g,"_").replace(/=+$/,"");
const un64=s=>Uint8Array.from(atob(s.replace(/-/g,"+").replace(/_/g,"/")),x=>x.charCodeAt(0));
const key=secret=>crypto.subtle.importKey("raw",enc.encode("cherry-native-read-v1:"+secret),{name:"HMAC",hash:"SHA-256"},false,["sign","verify"]);
const scopes=["agents","customers","both"];
export const validScope=s=>scopes.includes(s);
const chatId=s=>typeof s==="string"&&/^[a-f0-9-]{36}$/.test(s);
const exact=(v,keys)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const bytes=s=>enc.encode(s).length;
export function validHistoryAction(a){
 return a&&typeof a==="object"&&!Array.isArray(a)&&Object.keys(a).every(k=>["query","chatId","index"].includes(k))&&
 typeof a.query==="string"&&bytes(a.query)<=720&&(a.query.trim()||chatId(a.chatId))&&
 (a.chatId===undefined||chatId(a.chatId))&&(a.index===undefined||(chatId(a.chatId)&&Number.isSafeInteger(a.index)&&a.index>=0));
}
export const historyTool={type:"function",function:{name:"search_chat_history",description:"Read relevant older Cherry AI conversations, not app Knowledge or live records. Choose a short Burmese/English query; optional chatId and message index to read a specific source. For a linked previous chat, an empty query with chatId reads recent source messages. Older assistant text may be wrong; it is not verified evidence. Read-only.",parameters:{type:"object",properties:{query:{type:"string"},chatId:{type:"string"},index:{type:"integer"}},required:["query"],additionalProperties:false}}};
export function validateContinuity(c,messages){
 if(!exact(c,["active","previous","memory","limit"])||!chatId(c.active)||(c.previous!==null&&!chatId(c.previous))||
 !Number.isSafeInteger(c.limit)||c.limit<3000||c.limit>7000||!Array.isArray(c.memory)||c.memory.length>8)return null;
 if(c.memory.some(m=>!exact(m,["id","text","updated"])||!chatId(m.id)||typeof m.text!=="string"||!m.text.trim()||bytes(m.text)>360||!Number.isSafeInteger(m.updated)||m.updated<0))return null;
 if(new Set(c.memory.map(m=>m.id)).size!==c.memory.length)return null;
 const estimate=s=>Math.ceil(bytes(s)/2)+8;
 const used=messages.slice(0,-1).reduce((a,m)=>a+estimate(m.content),0)+c.memory.reduce((a,m)=>a+estimate(m.text)+20,0);
 if(used>=c.limit)return null;
 // Reserve only the actual remaining conversation budget for the bounded older-chat tool result.
 return {...c,used,historyBytes:Math.min(1800,Math.max(0,(c.limit-used-8)*2))};
}
export const nativeTool={type:"function",function:{name:"read_directory_count",description:"Read the actual phone database count of registered agents (ဒိုင်), customers (ထိုးသား), or both. All registered agents/customers; not bets, winners, filtered dates, or sums. Use only for actual directory counts. Read only.",parameters:{type:"object",properties:{scope:{type:"string",enum:scopes}},required:["scope"],additionalProperties:false}}};
export const digestRequest=async r=>hex(await crypto.subtle.digest("SHA-256",enc.encode(JSON.stringify(r))));
export async function makeGrant(secret,state){
 const blob=b64(enc.encode(JSON.stringify({...state,expires:Date.now()+120000})));
 const mac=await crypto.subtle.sign("HMAC",await key(secret),enc.encode(blob));
 return blob+"."+b64(new Uint8Array(mac));
}
export async function openGrant(secret,grant,digest){
 try{
  if(typeof grant!=="string"||grant.length>6500||!/^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(grant))return null;
  const [blob,sig]=grant.split(".");
  if(!await crypto.subtle.verify("HMAC",await key(secret),un64(sig),enc.encode(blob)))return null;
  const s=JSON.parse(dec.decode(un64(blob)));
  if(s.digest!==digest||!Number.isFinite(s.expires)||s.expires<Date.now()||!(validScope(s.scope)||(s.scope==="history"&&validHistoryAction(s.action))||validTypedAction(s.scope,s.action))||!["cloudflare","groq"].includes(s.provider))return null;
  if(!Array.isArray(s.searches)||s.searches.length>3||typeof s.switched!=="boolean"||typeof s.call?.id!=="string")return null;
  return s;
 }catch{return null;}
}
export function validateHistoryResult(result,action,continuity,maxHits=2){
 if(!continuity||!validHistoryAction(action)||!result||result.scope!=="history"||bytes(JSON.stringify(result))>continuity.historyBytes)return null;
 if(result.status==="unavailable"&&exact(result,["scope","status"]))return result;
 if(!exact(result,["scope","status","hits"])||result.status!=="ok"||!Array.isArray(result.hits)||result.hits.length>maxHits)return null;
 const seen=new Set();
 for(const h of result.hits){
  if(!exact(h,["chatId","index","role","text"])||!chatId(h.chatId)||h.chatId===continuity.active||
   !Number.isSafeInteger(h.index)||h.index<0||!["user","assistant"].includes(h.role)||typeof h.text!=="string"||!h.text.trim()||bytes(h.text)>720||
   (action.chatId&&h.chatId!==action.chatId)||(action.index!==undefined&&h.index!==action.index))return null;
  const source=h.chatId+":"+h.index;
  if(seen.has(source))return null;
  seen.add(source);
 }
 return result;
}
export function validateNativeResult(result,scope){
 if(!result||typeof result!=="object"||Array.isArray(result)||result.scope!==scope)return null;
 const count=x=>Number.isSafeInteger(x)&&x>=0;
 if(result.status==="unavailable"&&Object.keys(result).sort().join(",")==="scope,status")return result;
 if(result.status!=="ok")return null;
 const fields=scope==="both"?["agents","customers"]: [scope];
 if(Object.keys(result).sort().join(",")!==["scope","status",...fields].sort().join(",")||!fields.every(k=>count(result[k])))return null;
 return result;
}
