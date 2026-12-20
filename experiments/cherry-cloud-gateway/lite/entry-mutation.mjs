import {entryDraftTool,validEntryDraftAction} from "./entry-draft.mjs";
const exact=(x,ks)=>x&&typeof x==="object"&&!Array.isArray(x)&&Object.keys(x).length===ks.length&&ks.every(k=>Object.hasOwn(x,k));
const fields=["agentId","customerId","date","session"],enc=new TextEncoder(),max=9223372036854775807n;
const positive=v=>typeof v==="string"&&/^[1-9][0-9]{0,18}$/.test(v)&&BigInt(v)<=max;
const scope=a=>Object.fromEntries(fields.map(k=>[k,a[k]]));
const validScope=a=>a&&validEntryDraftAction({...scope(a),format:"MANUAL",raw:"scope"});
const p=entryDraftTool.function.parameters.properties,ids={agentId:p.agentId,customerId:p.customerId,date:p.date,session:p.session};
export const entryCandidatesTool={type:"function",function:{name:"read_entry_candidates",description:"Read existing entries for one verified agent/customer/date/session. Returns up to 5 exact entry IDs, totals and first 12 rows; use nextAfterId as afterId for next page, or entryId to read all rows of one entry. Never modifies. Do not guess a target or use an ambiguous match.",parameters:{type:"object",properties:{...ids,entryId:{type:"string"},afterId:{type:"string"}},required:fields,additionalProperties:false}}};
export const entryCandidatesToolV18={...entryCandidatesTool,function:{...entryCandidatesTool.function,
 description:entryCandidatesTool.function.description+" For latest N (1–5) use latestCount alone with scope; selects by saved entry ID across the draw, returns oldest-to-newest within selection; count is selected count. Local scope approval required. No export or mutation.",
 parameters:{...entryCandidatesTool.function.parameters,properties:{...entryCandidatesTool.function.parameters.properties,latestCount:{type:"integer",minimum:1,maximum:5}}}}};
export const entryCandidatesToolV38=structuredClone(entryCandidatesToolV18);
entryCandidatesToolV38.function.description+=" Use independently verified recorded agent and customer IDs even if the customer has moved; current parent is not historic ownership. Read-only. For next page include afterId and snapshot from the previous successful page in this turn; changed snapshot is unavailable, restart the selection. This does not authorize edit/delete/export of transferred records.";
entryCandidatesToolV38.function.parameters.properties.snapshot={type:"string",description:"Opaque snapshot from preceding candidate page, required with afterId only."};
export const entryCandidatesToolV39=structuredClone(entryCandidatesToolV38);
entryCandidatesToolV39.function.description=entryCandidatesToolV39.function.description.replace("latest N (1–5) use latestCount alone","latest N (1–20) use latestCount on the first page; repeat it with afterId and snapshot on following pages");
entryCandidatesToolV39.function.parameters.properties.latestCount.maximum=20;
const recorded=mode=>mode==="recorded"||mode==="latest";
const snapshot=x=>typeof x==="string"&&/^[a-f0-9]{64}$/.test(x);
export function verifiedCandidatePage(steps,a){
 return !a.afterId||steps.some(({action:prior,result:r})=>prior?.latestCount===a.latestCount&&r?.scope==="entry_candidates"&&r.status==="ok"&&r.nextAfterId===a.afterId&&r.snapshot===a.snapshot&&fields.every(k=>r[k]===a[k]));
}
export function candidatePageMatches(steps,a,r){
 if(!a.afterId||r?.status==="unavailable")return true;
 const prev=steps.find(({action:prior,result:p})=>prior?.latestCount===a.latestCount&&p?.scope==="entry_candidates"&&p.status==="ok"&&p.nextAfterId===a.afterId&&p.snapshot===a.snapshot&&fields.every(k=>p[k]===a[k]))?.result;
 return !!prev&&r?.count===prev.count-prev.entries.length&&r.snapshot===a.snapshot;
}
export const entryMutationTool={type:"function",function:{name:"prepare_entry_mutation",description:"Preview editing or deleting ONE existing verified entry, within the same open draw and owner scope. For edit, provide the COMPLETE replacement raw text and format, preserving other intended rows; for delete, omit raw and format. Read exact entry first if not known. Only phone-owner confirmation can change records. Closed, completed, settled/rebated entries are not supported.",parameters:{type:"object",properties:{...ids,entryId:{type:"string"},operation:{type:"string",enum:["edit","delete"]},format:p.format,raw:p.raw},required:[...fields,"entryId","operation"],additionalProperties:false}}};
export function validCandidateAction(a,latest=false){
 return validScope(a)&&(exact(a,fields)||(exact(a,[...fields,"entryId"])&&positive(a.entryId))||(exact(a,[...fields,"afterId",...(recorded(latest)?["snapshot"]:[])])&&positive(a.afterId)&&(!recorded(latest)||snapshot(a.snapshot)))||(latest&&exact(a,[...fields,"latestCount"])&&Number.isInteger(a.latestCount)&&a.latestCount>=1&&a.latestCount<=(latest==="latest"?20:5))||(latest==="latest"&&exact(a,[...fields,"latestCount","afterId","snapshot"])&&Number.isInteger(a.latestCount)&&a.latestCount>=1&&a.latestCount<=20&&positive(a.afterId)&&snapshot(a.snapshot)));
}
export function validMutationAction(a){
 return validScope(a)&&positive(a.entryId)&&(
 a.operation==="edit"&&exact(a,[...fields,"entryId","operation","format","raw"])&&validEntryDraftAction({...scope(a),format:a.format,raw:a.raw})||
 a.operation==="delete"&&exact(a,[...fields,"entryId","operation"]));
}
export function validateCandidateResult(r,a,latest=false){
 if(!validCandidateAction(a,latest)||r?.scope!=="entry_candidates")return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 if(!exact(r,["scope","status",...fields,"count","entries","nextAfterId",...(recorded(latest)?["snapshot"]:[])])||r.status!=="ok"||!fields.every(k=>r[k]===a[k])||
 !Number.isSafeInteger(r.count)||r.count<0||r.count>2147483647||!Array.isArray(r.entries)||r.entries.length!==Math.min(5,r.count)||enc.encode(JSON.stringify(r)).length>14500)return null;
 if(recorded(latest)&&(!snapshot(r.snapshot)||(a.snapshot!==undefined&&a.snapshot!==r.snapshot)||r.count>1000))return null;
 if((a.entryId&&r.count>1)||(a.latestCount&&r.count>a.latestCount))return null;
 let last=BigInt(a.afterId??"0");
 for(const e of r.entries){
  if(!exact(e,["entryId","total","rowCount","rows"])||!positive(e.entryId)||BigInt(e.entryId)<=last||(a.entryId&&e.entryId!==a.entryId)||
    !positive(e.total)||!Number.isInteger(e.rowCount)||e.rowCount<1||e.rowCount>100||!Array.isArray(e.rows)||e.rows.length!==Math.min(a.entryId?100:12,e.rowCount))return null;
  last=BigInt(e.entryId);let sum=0n,prev="";
  for(const row of e.rows){
   if(!exact(row,["digit","amount"])||typeof row.digit!=="string"||!/^[0-9]{2}$/.test(row.digit)||row.digit<=prev||!positive(row.amount))return null;
   prev=row.digit;sum+=BigInt(row.amount);
  }
  if(e.rowCount===e.rows.length?sum!==BigInt(e.total):sum>=BigInt(e.total))return null;
 }
 return r.nextAfterId===(r.count>5?last.toString():null)?r:null;
}
export function validateMutationResult(r,a){
 if(!validMutationAction(a)||r?.scope!=="entry_mutation")return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 if(!exact(r,["scope","status",...fields,"entryId","operation","state","beforeTotal","afterTotal","issue"])||r.status!=="ok"||
 ![...fields,"entryId","operation"].every(k=>r[k]===a[k]))return null;
 const issue=typeof r.issue==="string"&&!!r.issue.trim()&&enc.encode(r.issue).length<=400;
 if(r.state==="rejected")return r.beforeTotal===null&&r.afterTotal===null&&issue?r:null;
 if(!positive(r.beforeTotal)||(a.operation==="delete"?r.afterTotal!=="0":!positive(r.afterTotal)))return null;
 return (r.state==="ready"&&r.issue===null||r.state==="blocked"&&a.operation==="edit"&&issue)?r:null;
}
