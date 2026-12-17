import {validEntryDraftAction,validateEntryDraftResult,entryDraftTool} from "./entry-draft.mjs";
const exact=(v,keys)=>v&&typeof v==="object"&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const enc=new TextEncoder(),identity=["agentId","customerId","date","session"],max=9223372036854775807n;
const amount=v=>typeof v==="string"&&/^[1-9][0-9]{0,18}$/.test(v)&&BigInt(v)<=max;
const scope=a=>Object.fromEntries(identity.map(k=>[k,a[k]]));
const props=entryDraftTool.function.parameters.properties;
export const entryBatchTool={type:"function",function:{name:"prepare_entry_batch",description:"Preview 2–6 separate original Quick Entry messages for the SAME verified agent, customer, date and session in one native transaction. The phone checks combined limits, closure and exact individual totals. Never saves. For different scopes ask separately. Do not invent or merge original messages; preserve their text.",parameters:{type:"object",properties:{agentId:props.agentId,customerId:props.customerId,date:props.date,session:props.session,drafts:{type:"array",minItems:2,maxItems:6,items:{type:"object",properties:{format:props.format,raw:props.raw},required:["format","raw"],additionalProperties:false}}},required:[...identity,"drafts"],additionalProperties:false}}};
export function validEntryBatchAction(a){
 return exact(a,[...identity,"drafts"])&&Array.isArray(a.drafts)&&a.drafts.length>=2&&a.drafts.length<=6&&a.drafts.every(d=>exact(d,["format","raw"])&&validEntryDraftAction({...scope(a),...d}))&&a.drafts.reduce((n,d)=>n+enc.encode(d.raw).length,0)<=3200&&enc.encode(JSON.stringify(a)).length<=4200;
}
export function validateEntryBatchResult(r,a){
 if(!validEntryBatchAction(a)||r?.scope!=="entry_batch")return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 if(!exact(r,["scope","status",...identity,"state","rows","total","issue","draftTotals"])||!identity.every(k=>r[k]===a[k])||!Array.isArray(r.draftTotals)||enc.encode(JSON.stringify(r)).length>14500)return null;
 const {draftTotals,...rest}=r;
 const normalized={...rest,scope:"entry_draft",format:"MANUAL"};
 if(!validateEntryDraftResult(normalized,{...scope(a),format:"MANUAL",raw:"batch"}))return null;
 if(r.state==="rejected")return draftTotals.length===0?r:null;
 if(draftTotals.length!==a.drafts.length||!draftTotals.every(amount)||draftTotals.reduce((sum,n)=>sum+BigInt(n),0n)!==BigInt(r.total))return null;
 return r;
}
