// Lite only. Never accept a model name, endpoint or a billing policy from chat.
import {MODELS,ProtocolError,buildPayload,normalizeStream,classifyHttp} from "../protocol.mjs";

export const sandModel="deepseek/deepseek-v4.1-flash-1214:free";
export const models=Object.freeze({...MODELS,sandbase:sandModel});
const defaultRoutes={work:["cloudflare","groq"],chat:["cloudflare","groq"]};

// Same-isolate routing hint only. No background probes or assumed reset time.
// The next new turn after the delay tests availability with its real request.
export function gemmaRecovery(now=Date.now){
 let until=0;
 return {
  observe(provider,code){
   if(provider==="cloudflare"&&code==="quota_exhausted")until=now()+60000;
  },
  remaining(){return Math.max(0,until-now())}
 };
}
const approved=e=>e.SANDBASE_FREE_REVIEWED==="true"&&
 typeof e.SANDBASE_API_KEY==="string"&&/^[!-~]{8,512}$/.test(e.SANDBASE_API_KEY)&&
 /^[a-f0-9]{64}$/.test(e.SANDBASE_FREE_PIN??"");

// An explicit policy is exhaustive. Removing a provider excludes it from
// preferences, fallback and resumed inferences. A malformed policy fails closed.
export function providerOrder(env,preferred,preference,compatible,legacyRole){
 let policy=defaultRoutes;
 if(env.CHERRY_FREE_ROUTES!==undefined){
  try{policy=JSON.parse(env.CHERRY_FREE_ROUTES)}catch{return []}
  if(!policy||Object.keys(policy).length!==2||!["chat","work"].every(role=>{
   const list=policy[role];
   return Array.isArray(list)&&new Set(list).size===list.length&&
    list.every(k=>typeof k==="string"&&Object.hasOwn(models,k));
  }))return [];
 }
 // Only a separately configured, asymmetric role policy requires legacy hints.
 // With equal routes, Auto does not consult user text to pick a provider.
 if(preference==="auto"&&legacyRole&&policy.work.join(",")!==policy.chat.join(","))preferred=legacyRole();
 const order=policy[preferred==="groq"?"work":"chat"].filter(k=>
  k!=="sandbase"||compatible&&approved(env));
 if(preference!=="auto"&&order.includes(preferred))
  return [preferred,...order.filter(k=>k!==preferred)];
 return order;
}

export function litePayload(provider,request,deep){
 if(provider==="sandbase"){
  const {messages,temperature,stream,max_completion_tokens}=buildPayload("groq",request);
  return {model:sandModel,messages,temperature,stream,max_tokens:max_completion_tokens};
 }
 const payload=buildPayload(provider,request);
 if(provider==="groq")payload.reasoning_effort=deep?"medium":"low";
 else payload.chat_template_kwargs={enable_thinking:deep};
 return payload;
}

// Reuse the OpenAI-compatible SSE parser only. Never label a SandBase event
// or its cache accounting as Groq. Legacy protocol allowlists stay untouched.
export async function* liteStream(provider,r,chunks,collector,diagnostic){
 const sand=provider==="sandbase";
 for await(const event of normalizeStream(sand?"groq":provider,r,chunks,collector,!sand&&diagnostic))
  yield sand?{...event,provider,model:sandModel}:event;
}

const canonical=v=>Array.isArray(v)?v.map(canonical):v&&typeof v==="object"?
 Object.fromEntries(Object.keys(v).sort().map(k=>[k,canonical(v[k])])):v;
const blocked=()=>new ProtocolError("free_policy_blocked");
export async function modelPin(detail){
 // Pin the complete reviewed pricing formula, not just two token prices.
 const {id,model_card,unified_schema,supported_modes}=detail??{};
 if(id!==sandModel||![model_card,unified_schema,supported_modes].every(
  v=>v&&typeof v==="object"&&Object.keys(v).length))throw blocked();
 const bytes=new TextEncoder().encode(JSON.stringify(canonical({id,model_card,unified_schema,supported_modes})));
 const digest=await crypto.subtle.digest("SHA-256",bytes);
 return Array.from(new Uint8Array(digest),b=>b.toString(16).padStart(2,"0")).join("");
}

async function readDetail(response){
 if(!response.ok||!response.body||!response.headers.get("content-type")?.includes("application/json")){
  await response.body?.cancel();throw blocked();
 }
 const reader=response.body.getReader(), decoder=new TextDecoder("utf-8",{fatal:true});
 let text="",bytes=0;
 try{
  while(true){
   const {value,done}=await reader.read();
   if(done)return JSON.parse(text+decoder.decode());
   if((bytes+=value.byteLength)>262144)throw blocked();
   text+=decoder.decode(value,{stream:true});
  }
 }finally{void reader.cancel().catch(()=>{})}
}

const api="https://api.sandbase.ai/v1/";
export function liteOpen(env,existing,fetcher=globalThis.fetch){
 return async(provider,payload,signal,rate)=>{
  if(provider!=="sandbase")return existing(provider,payload,signal,rate);
  if(!approved(env)||env.FREE_ACCOUNTS_CONFIRMED!=="true"||payload.model!==sandModel)throw blocked();
  const headers={Authorization:"Bearer "+env.SANDBASE_API_KEY};
  // No conversation or app identifiers in preflight. Do not cache across
  // inferences. A removed route or ANY metadata drift needs fresh review.
  try{
   const res=await fetcher(api+"models/"+sandModel,{method:"GET",headers,
    redirect:"manual",cache:"no-store",signal});
   if(await modelPin(await readDetail(res))!==env.SANDBASE_FREE_PIN)throw blocked();
  }catch{throw signal.aborted?new ProtocolError("canceled"):blocked()}
  if(signal.aborted)throw new ProtocolError("canceled");
  let res;
  try{
   res=await fetcher(api+"chat/completions",{method:"POST",redirect:"manual",signal,
    headers:{...headers,"Content-Type":"application/json"},body:JSON.stringify(payload)});
  }catch{throw new ProtocolError(signal.aborted?"canceled":"upstream_transport_unknown")}
  if(!res.ok||!res.body||!res.headers.get("content-type")?.includes("text/event-stream")){
   void res.body?.cancel().catch(()=>{});
   const code=res.status===404||res.status===410?"free_policy_blocked":
    res.status>=300&&res.status<400?"upstream_redirect_blocked":res.ok?"unsupported_stream":classifyHttp(res.status);
   throw new ProtocolError(code);
  }
  return res.body;
 };
}
