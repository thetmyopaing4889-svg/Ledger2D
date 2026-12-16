// Private, one-use activation. Nothing in this module calls an AI provider.
const enc=new TextEncoder(),hex=/^[a-f0-9]{64}$/;
const MAX_BODY=256,MAX_TTL=24*60*60*1000;
export const ACTIVATION_PATH="/v1/lite/activate";
export const ACTIVATION_INTERNAL="/internal/lite-activate";
const json=(body,status)=>Response.json(body,{status,headers:{"Cache-Control":"no-store","X-Content-Type-Options":"nosniff"}});
const error=(code,status)=>json({error:code},status);
async function readGrant(request){
 if(request.method!=="POST"||!request.headers.get("Content-Type")?.startsWith("application/json")||!request.body)return null;
 const r=request.body.getReader();let size=0;const chunks=[];
 try{
  for(;;){const {value,done}=await r.read();if(done)break;size+=value.byteLength;if(size>MAX_BODY)return null;chunks.push(value);}
  const bytes=new Uint8Array(size);let p=0;for(const c of chunks){bytes.set(c,p);p+=c.byteLength;}
  const b=JSON.parse(new TextDecoder("utf-8",{fatal:true}).decode(bytes));
  return b&&Object.keys(b).length===1&&typeof b.grant==="string"&&hex.test(b.grant)?b.grant:null;
 }catch{return null;}finally{void r.cancel().catch(()=>{});r.releaseLock();}
}
async function digest(grant){
 const bytes=new Uint8Array(await crypto.subtle.digest("SHA-256",enc.encode(grant)));
 return Array.from(bytes,b=>b.toString(16).padStart(2,"0")).join("");
}
function equal(a,b){let diff=0;for(let i=0;i<64;i++)diff|=a.charCodeAt(i)^b.charCodeAt(i);return diff===0;}
async function validate(request,env,clock){
 if(env.DEV_GATEWAY_ENABLED!=="true"||env.FREE_ACCOUNTS_CONFIRMED!=="true"||env.CHERRY_LITE_ENABLED!=="true"||
  !hex.test(env.CHERRY_APP_SECRET??""))return {response:error("disabled",503)};
 const m=/^([a-f0-9]{64}):([0-9]{13})$/.exec(env.CHERRY_ACTIVATION_GRANT??"");
 if(!m)return {response:error("activation_unavailable",503)};
 if(request.method!=="POST")return {response:error("method_not_allowed",405)};
 const grant=await readGrant(request);
 if(!grant)return {response:error("invalid_activation",400)};
 const hash=await digest(grant);
 if(!equal(hash,m[1]))return {response:error("invalid_activation",401)};
 const expires=Number(m[2]),now=clock();
 if(expires<=now)return {response:error("activation_expired",410)};
 if(expires-now>MAX_TTL)return {response:error("activation_unavailable",503)};
 return {grant,hash,expires};
}
// Only validated, unguessable invitations can reach the dedicated state instance.
export async function activate(request,env,forward,clock=Date.now){
 const v=await validate(request,env,clock);if(v.response)return v.response;
 if(!forward)return error("activation_unavailable",503);
 try{
  return await forward(new Request("https://internal.invalid"+ACTIVATION_INTERNAL,{
    method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({grant:v.grant})
  }));
 }catch{return error("activation_unavailable",503);}
}
// Revalidate inside the state object. The transaction consumes exactly once
// across concurrent requests; only a digest is stored in the isolated object.
export async function consumeActivation(request,env,storage,clock=Date.now){
 const v=await validate(request,env,clock);if(v.response)return v.response;
 try{
  const outcome=storage.transactionSync(()=>{
    if(v.expires<=clock())return "expired";
    const key="lite-activation-used:"+v.hash;
    if(storage.kv.get(key)===true)return "used";
    storage.kv.put(key,true);return "ok";
  });
  if(outcome==="expired")return error("activation_expired",410);
  if(outcome==="used")return error("activation_used",409);
  return json({status:"ready",credential:env.CHERRY_APP_SECRET},200);
 }catch{return error("activation_unavailable",503);}
}
