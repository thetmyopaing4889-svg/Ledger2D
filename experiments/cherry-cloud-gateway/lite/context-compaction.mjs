// Model-payload projection only. Original tool results, signed continuation,
// authorization checks, diagnostic source references and archive are not modified.
const bytes=s=>new TextEncoder().encode(s).length;
const guidance=" Repeated reference excerpts are compacted only when exactly equal to an earlier full excerpt. sameTextAs points to its original source (initial evidence or a tool call, zero-based index); use the original text and provenance. This is not missing or newly verified evidence. All unique excerpts and native ledger results are unchanged. ";
export function compactContext(initial,history){
 const knowledge=new Map(),archive=new Map();
 for(const [index,hit] of (initial?.evidence??[]).entries())
  knowledge.set(JSON.stringify(hit),{source:"initial",index});
 let repeated=0;
 const projected=history.map((m,i)=>{
  if(m.role!=="tool")return m;
  const call=history[i-1]?.tool_calls?.find(c=>c.id===m.tool_call_id);
  const name=call?.function?.name;
  if(name!=="search_cherry"&&name!=="search_chat_history")return m;
  let result;try{result=JSON.parse(m.content)}catch{return m}
  const isKnowledge=name==="search_cherry";
  const field=isKnowledge?"evidence":"hits";
  if(isKnowledge?result?.build!==2205:result?.scope!=="history"||result.status!=="ok")return m;
  if(!Array.isArray(result[field]))return m;
  const seen=isKnowledge?knowledge:archive;
  const values=result[field].map((hit,index)=>{
   if(!hit||typeof hit.text!=="string"||!hit.text)return hit;
   const key=JSON.stringify(hit);
   const original=seen.get(key);
   if(!original){
    seen.set(key,{source:"tool",toolCallId:m.tool_call_id,index});
    return hit;
   }
   const {text,...metadata}=hit;
   const ref={...metadata,sameTextAs:original};
   if(bytes(JSON.stringify(ref))>=bytes(key))return hit;
   repeated++;
   return ref;
  });
  return {...m,content:JSON.stringify({...result,[field]:values})};
 });
 const before=bytes(JSON.stringify(history)),after=bytes(JSON.stringify(projected));
 // Account for escaped JSON string bytes and the explanatory instruction.
 const overhead=bytes(JSON.stringify(guidance))-2;
 return repeated>0&&before-after>overhead?
  {history:projected,guidance,repeated,savedBytes:before-after-overhead}
  :{history,guidance:"",repeated:0,savedBytes:0};
}
