// Read-only, short-lived capability for exactly one next page of an already
// validated and completed scoped read. Never a mutation or identity grant.
const enc=new TextEncoder(),dec=new TextDecoder("utf-8",{fatal:true});
const salt="cherry-reviewed-page-v53";
const aad=enc.encode(salt);
const ttl=15*60*1000;
const maxLength=4096;
const specs={HISTORY_RESEARCH_EVIDENCE:"rowCount",CUSTOMER_LIMIT_WARNING_PAGE:"rowCount",AGENT_ENTRY_HISTORY:"entryCount",AGENT_DRAW_REPORT:"rowCount",COMMISSION_DETAIL:"rowCount",AGENT_PERIOD:"rowCount",CUSTOMER_PERIOD:"rowCount"};
const stable=a=>a===null||typeof a!=="object"?JSON.stringify(a):Array.isArray(a)?"["+a.map(stable).join(",")+"]":"{"+Object.keys(a).sort().map(k=>JSON.stringify(k)+":"+stable(a[k])).join(",")+"}";
const key=async secret=>crypto.subtle.importKey("raw",await crypto.subtle.digest("SHA-256",enc.encode(salt+":"+secret)),{name:"AES-GCM"},false,["encrypt","decrypt"]);
const b64=v=>btoa(String.fromCharCode(...new Uint8Array(v))).replace(/\+/g,"-").replace(/\//g,"_").replace(/=+$/,"");
const un64=s=>Uint8Array.from(atob(s.replace(/-/g,"+").replace(/_/g,"/")),x=>x.charCodeAt(0));
const validToken=s=>typeof s==="string"&&s.length<=maxLength&&/^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(s);
const safeCount=n=>Number.isInteger(n)&&n>=0&&n<=2000;
const hex=x=>typeof x==="string"&&/^[a-f0-9]{64}$/.test(x);
const validTicket=t=>t&&typeof t==="object"&&Object.hasOwn(specs,t.action?.view)&&safeCount(t.total)&&safeCount(t.action.offset)&&t.action.offset>0&&t.action.offset<t.total&&typeof t.action.snapshot==="string"&&/^[a-f0-9]{64}$/.test(t.action.snapshot)&&typeof t.chat==="string"&&Number.isSafeInteger(t.expires)&&hex(t.summaryHash)&&typeof t.boundary==="string"&&t.boundary.length<=100&&Array.isArray(t.warningIds)&&t.warningIds.length<=100&&t.warningIds.every(x=>typeof x==="string"&&x.length<=20);
export function resumeMatches(ticket,entry){return !!ticket&&entry?.scope==="dashboard_detail"&&stable(ticket.action)===stable(entry.action);}
const padded=x=>x.padStart(19,"0");
function boundary(a,r){
 switch(a.view){
  case "HISTORY_RESEARCH_EVIDENCE":return r.source.date+(r.source.session==="MORNING"?"0":"1");
  case "AGENT_ENTRY_HISTORY":return padded(r.entryId);
  case "AGENT_DRAW_REPORT":return padded(r.customerId);
  case "COMMISSION_DETAIL":return r.date+":"+r.session+":"+padded(r.customerId);
  case "AGENT_PERIOD":case "CUSTOMER_PERIOD":return a.breakdown==="ACCOUNT"?padded(r.id):r.date+(r.session==="MORNING"?"0":"1")+padded(r.id);
  case "CUSTOMER_LIMIT_WARNING_PAGE":return "";
 }
}
async function summaryHash(r){
 const {action,observedAt,rows,nextOffset,snapshot,...summary}=r;
 return [...new Uint8Array(await crypto.subtle.digest("SHA-256",enc.encode(stable(summary))))].map(x=>x.toString(16).padStart(2,"0")).join("");
}
export async function resumeSummaryMatches(ticket,r){return r?.status==="unavailable"||r?.status==="ok"&&await summaryHash(r)===ticket.summaryHash;}
export function resumeResultMatches(ticket,r){
 if(r?.status==="unavailable")return true;
 if(r?.status!=="ok"||r.snapshot!==ticket.action.snapshot||r[specs[ticket.action.view]]!==ticket.total||!r.rows.length)return false;
 if(ticket.action.view==="CUSTOMER_LIMIT_WARNING_PAGE")return r.rows.every(x=>!ticket.warningIds.includes(x.id));
 const first=boundary(ticket.action,r.rows[0]);
 return ticket.action.view==="HISTORY_RESEARCH_EVIDENCE"?first<ticket.boundary:first>ticket.boundary;
}
export async function openPageTicket(secret,token,chat){
 try{
  if(!validToken(token))return null;
  const [nonce,cipher]=token.split(".").map(un64);
  if(nonce.length!==12)return null;
  const t=JSON.parse(dec.decode(await crypto.subtle.decrypt({name:"AES-GCM",iv:nonce,additionalData:aad},await key(secret),cipher)));
  const now=Date.now();
  return validTicket(t)&&t.chat===chat&&t.expires>=now&&t.expires<=now+ttl?t:null;
 }catch{return null;}
}
async function seal(secret,t){
 if(!validTicket(t))return null;
 const nonce=crypto.getRandomValues(new Uint8Array(12));
 const cipher=await crypto.subtle.encrypt({name:"AES-GCM",iv:nonce,additionalData:aad},await key(secret),enc.encode(JSON.stringify(t)));
 const token=b64(nonce)+"."+b64(cipher);
 return validToken(token)?token:null;
}
export async function pageTickets(secret,chat,steps,priorTicket=null){
 // Never issue page tickets from a turn containing a prepared write or handoff.
 if(steps.some(e=>["entry_draft","entry_batch","entry_mutation","directory_profile","voucher_preview","agent_settlement_preview","customer_settlement_preview","commission_change","payout_change","session_rule_change"].includes(e.scope)||e.action?.view==="SCREEN_HANDOFF"))return [];
 const scopes=new Map();
 for(const e of steps){
  const r=e.result,a=r?.action;
  if(r?.scope!=="dashboard_detail"||r.status!=="ok"||!Object.hasOwn(specs,a?.view))continue;
  const {offset,snapshot,...selector}=a;
  const k=stable(selector);
  if(!scopes.has(k)||(offset??0)>=(scopes.get(k).action.offset??0))scopes.set(k,r);
 }
 const out=[];
 for(const r of scopes.values()){
  if(!safeCount(r.nextOffset)||r.nextOffset===0)continue;
  const action={...r.action,offset:r.nextOffset,snapshot:r.snapshot};
  const warningIds=action.view==="CUSTOMER_LIMIT_WARNING_PAGE"?[...new Set([...(priorTicket?.warningIds??[]),...steps.filter(e=>e.result?.status==="ok"&&e.result.snapshot===r.snapshot&&e.result.action?.view===action.view).flatMap(e=>e.result.rows.map(w=>w.id))])]:[];
  const ticket={chat,action,total:r[specs[action.view]],summaryHash:await summaryHash(r),boundary:boundary(action,r.rows.at(-1)),warningIds,expires:priorTicket?.expires??Date.now()+ttl};
  if(ticket.expires<Date.now())continue;
  const token=await seal(secret,ticket);
  if(token)out.push({action,token});
 }
 return out.slice(0,4);
}
export function resumeGuidance(ticket,result){
 if(!ticket)return "";
 if(result?.status!=="ok")return " The explicitly requested next page could not be read. Explain it is unavailable or changed; ask owner to start a fresh scoped read. No previous receipt is fresh data.";
 const start=ticket.action.offset+1,end=ticket.action.offset+result.rows.length;
 return " Owner explicitly requested only the next page of a previous reviewed scope. This turn received rows "+start+"–"+end+" of "+ticket.total+". Prior rows are not supplied as verified data in THIS turn. Do not claim the whole list was read now or merge earlier rows from memory. Explain this page only; no other tool or mutation is authorized. If more rows remain, the owner may explicitly select the next AI page.";
}
