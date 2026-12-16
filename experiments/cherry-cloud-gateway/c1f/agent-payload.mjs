// Server-only plans. The ordinary prepared-payload contract remains closed.
import {buildPayload} from "../protocol.mjs";
const issued=new WeakMap();
function freeze(x){
 if(x&&typeof x==="object"){ for(const y of Object.values(x))freeze(y);Object.freeze(x); }
 return x;
}
export function matchesAgent(request,payloads){
 return issued.has(payloads)&&issued.get(payloads)===JSON.stringify(request);
}
const tool=freeze({type:"function",function:{
 name:"search_cherry",description:"Read offline Build 2205 documentation. Query in Burmese or English. Use glossary for terms. Optional document ID and line from a previous result.",
 parameters:{type:"object",properties:{
  query:{type:"string"},collection:{type:"string",enum:["knowledge","glossary"]},
  document:{type:"string"},line:{type:"integer"}
 },required:["query","collection"],additionalProperties:false}
}});
export function agentPayloads(request,{suffix,thinking,offer,previous,result}){
 const pair={};
 for(const provider of ["cloudflare","groq"]){
  const p=buildPayload(provider,request);
  p.messages[0].content+=suffix;
  if(provider==="groq")p.reasoning_effort=thinking;
  if(offer){p.tools=[tool];p.tool_choice="auto";}
  if(previous){
   const id="call_cherry_"+previous.round;
   p.messages.push({role:"assistant",content:null,tool_calls:[{type:"function",id,
    function:{name:"search_cherry",arguments:JSON.stringify(previous.action)}}]},
    {role:"tool",tool_call_id:id,content:result});
  }
  pair[provider]=p;
 }
 issued.set(pair,JSON.stringify(request));
 return freeze(pair);
}
