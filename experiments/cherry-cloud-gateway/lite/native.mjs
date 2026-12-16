// Stateless, read-only phone handoff. No DB credentials, arbitrary SQL, or write tools.
const enc=new TextEncoder(),dec=new TextDecoder("utf-8",{fatal:true});
const hex=bytes=>Array.from(new Uint8Array(bytes),x=>x.toString(16).padStart(2,"0")).join("");
const b64=bytes=>btoa(String.fromCharCode(...bytes)).replace(/\+/g,"-").replace(/\//g,"_").replace(/=+$/,"");
const un64=s=>Uint8Array.from(atob(s.replace(/-/g,"+").replace(/_/g,"/")),x=>x.charCodeAt(0));
const key=secret=>crypto.subtle.importKey("raw",enc.encode("cherry-native-read-v1:"+secret),{name:"HMAC",hash:"SHA-256"},false,["sign","verify"]);
const scopes=["agents","customers","both"];
export const validScope=s=>scopes.includes(s);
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
  if(s.digest!==digest||!Number.isFinite(s.expires)||s.expires<Date.now()||!validScope(s.scope)||!["cloudflare","groq"].includes(s.provider))return null;
  if(!Array.isArray(s.searches)||s.searches.length>3||typeof s.switched!=="boolean"||typeof s.call?.id!=="string")return null;
  return s;
 }catch{return null;}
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
