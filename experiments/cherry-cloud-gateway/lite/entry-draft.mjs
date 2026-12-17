// v9: native preview only. No write capability and no automatic backdate.
const exact=(v,keys)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const enc=new TextEncoder(),max=9223372036854775807n;
const positive=v=>typeof v==="string"&&/^[1-9][0-9]{0,18}$/.test(v)&&BigInt(v)<=max;
const date=v=>typeof v==="string"&&/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(v)&&!v.startsWith("0000")&&Number.isFinite(Date.parse(v))&&new Date(v).toISOString().slice(0,10)===v;
const formats=["MANUAL","POWER","ASTROLOGY","DOUBLES","SIBLINGS","COMBINATION","COMBINATION_DOUBLES","ROUND","HEAD","TAIL","EVEN_ODD","ODD_EVEN","EVEN_EVEN","ODD_ODD"];
const fields=["agentId","customerId","date","session","format","raw"];
export const entryDraftTool={type:"function",function:{name:"prepare_entry_draft",description:"Preview a single Quick Entry draft using the phone's real parser, directory, closed days/numbers and session limits. Never saves. Use verified agent and customer IDs and the explicitly intended date/session (read working context when needed); preserve the user's original text. MANUAL is smart parsing. Do not silently backdate.",parameters:{type:"object",properties:{agentId:{type:"string"},customerId:{type:"string"},date:{type:"string"},session:{type:"string",enum:["MORNING","EVENING"]},format:{type:"string",enum:formats},raw:{type:"string"}},required:fields,additionalProperties:false}}};
export function validEntryDraftAction(a){
 return exact(a,fields)&&positive(a.agentId)&&positive(a.customerId)&&date(a.date)&&["MORNING","EVENING"].includes(a.session)&&formats.includes(a.format)&&typeof a.raw==="string"&&!!a.raw.trim()&&enc.encode(a.raw).length<=1200&&a.raw.split(/\r\n|\r|\n/).length<=20&&!/[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]/.test(a.raw);
}
export function validateEntryDraftResult(r,a){
 if(!validEntryDraftAction(a)||r?.scope!=="entry_draft")return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 const identity=fields.filter(k=>k!=="raw");
 if(!exact(r,["scope","status",...identity,"state","rows","total","issue"])||r.status!=="ok"||!identity.every(k=>r[k]===a[k])||!Array.isArray(r.rows)||r.rows.length>100||enc.encode(JSON.stringify(r)).length>14000)return null;
 if(r.state==="rejected")return r.rows.length===0&&r.total===null&&typeof r.issue==="string"&&!!r.issue.trim()&&enc.encode(r.issue).length<=400?r:null;
 if(!["ready","blocked"].includes(r.state)||!r.rows.length||!positive(r.total)||r.issue!==null)return null;
 let sum=0n,last="",blocked=false;
 for(const row of r.rows){
  if(!exact(row,["digit","amount","isClosed","exceedsLimit"])||typeof row.digit!=="string"||!/^[0-9]{2}$/.test(row.digit)||row.digit<=last||!positive(row.amount)||typeof row.isClosed!=="boolean"||typeof row.exceedsLimit!=="boolean")return null;
  last=row.digit;sum+=BigInt(row.amount);blocked||=row.isClosed||row.exceedsLimit;
 }
 return sum===BigInt(r.total)&&blocked===(r.state==="blocked")?r:null;
}
