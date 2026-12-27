// B1b development gateway. Real provider traffic disabled unless explicitly enabled
// after account review; this file has no credentials and is not automatically deployed.
import {MODELS,ProtocolError,validateRequest,buildPayload,normalizeStream,classifyHttp,classifyCloudflareError,canFallback,EFFORT_ORDER} from "./protocol.mjs";
import {SecurityGate,durableAtomic,LEASE_MS,reserveEstimateForPayload} from "./security.mjs";
import {ownerPage} from "./owner.mjs";
import {createC1dEvaluationResponse,createC1dQualityEvaluationResponse,validateC1dCursor,C1D_QUALITY_SUITE_ID,C1D_QUALITY_CONFIRMATION} from "./c1d/run-evaluation.mjs";
const enc=new TextEncoder(), HEX=/^[0-9a-f]{64}$/;
const err=(code)=>new ProtocolError(code);
const requireOk=(v,c)=>{if(!v)throw err(c);};
const safeHeaders={"Cache-Control":"no-store","X-Content-Type-Options":"nosniff"};
const json=(v,status=200)=>Response.json(v,{status,headers:safeHeaders});
const statusOf=c=>({unauthorized:401,consent_required:403,invalid_request:400,invalid_body:400,
  quota_exhausted:429,groq_budget_too_large:429,budget_insufficient:429,quality_ceiling_too_low:400,
  context_too_large:413,deadline_too_short:408,busy:409,duplicate_request:409,device_limit:409,rate_limited:429,
  disabled:503,state_unavailable:503,not_found:404,method_not_allowed:405,body_timeout:408}[c]??503);
const bearer=r=>{const m=/^Bearer ([0-9a-f]{64})$/.exec(r.headers.get("Authorization")??"");requireOk(m,"unauthorized");return m[1];};
// Generated owner secrets may contain uppercase letters, digits and punctuation.
// Keep device credentials and pairing codes on their original strict hex contract.
const OWNER_FORMAT=/^[\x21-\x7e]{16,256}$/;
const ownerBearer=r=>{
  const m=/^Bearer (.+)$/.exec(r.headers.get("Authorization")??"");
  requireOk(m&&OWNER_FORMAT.test(m[1]),"unauthorized");
  return m[1];
};
async function equalSecret(a,b){
  if(typeof a!=="string"||typeof b!=="string"||!OWNER_FORMAT.test(a)||!OWNER_FORMAT.test(b))return false;
  const [x,y]=await Promise.all([a,b].map(s=>crypto.subtle.digest("SHA-256",enc.encode(s)).then(v=>new Uint8Array(v))));
  let d=0;for(let i=0;i<x.length;i++)d|=x[i]^y[i];return d===0;
}
function bounded(p,signal,ms,code){
  return new Promise((resolve,reject)=>{
    if(signal?.aborted){reject(err("canceled"));return;}
    let timer;
    const abort=()=>end(reject,err("canceled"));
    const end=(fn,value)=>{clearTimeout(timer);signal?.removeEventListener("abort",abort);fn(value);};
    timer=setTimeout(()=>end(reject,err(code)),ms);
    signal?.addEventListener("abort",abort,{once:true});
    Promise.resolve(p).then(v=>end(resolve,v),e=>end(reject,e));
  });
}
async function readJson(r){
  requireOk((r.headers.get("Content-Type")??"").split(";")[0].trim().toLowerCase()==="application/json","invalid_body");
  const size=r.headers.get("Content-Length");
  requireOk(size===null||(/^\d+$/.test(size)&&Number(size)<=24000),"invalid_body");
  requireOk(r.body,"invalid_body");
  const reader=r.body.getReader(),decoder=new TextDecoder("utf-8",{fatal:true});
  let n=0,s="",complete=false;
  const end=Date.now()+5000;
  try{
    while(true){
      const v=await bounded(reader.read(),r.signal,Math.max(1,end-Date.now()),"body_timeout");
      if(v.done){complete=true;break;}
      n+=v.value.byteLength;requireOk(n<=24000,"invalid_body");
      s+=decoder.decode(v.value,{stream:true});
    }
    s+=decoder.decode();
    const obj=JSON.parse(s);requireOk(obj&&typeof obj==="object"&&!Array.isArray(obj),"invalid_body");return obj;
  }catch(e){throw e instanceof ProtocolError?e:err("invalid_body");}
  finally{if(!complete)void reader.cancel().catch(()=>{});try{reader.releaseLock();}catch{}}
}
function fields(v,keys){requireOk(Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k)),"invalid_request");}
function safeCode(e){return e instanceof ProtocolError?e.code:"state_unavailable";}
// Validate only the transport-safe key representation; never echo or log it.
function groqAuthorization(env){
  const key=env.GROQ_API_KEY;
  requireOk(typeof key==="string"&&key.length>0,"groq_key_missing");
  requireOk(/^[\x21-\x7e]{1,512}$/.test(key),"groq_key_format");
  return "Bearer "+key;
}
// Map only known categories, never return raw exception strings or stack traces.
function transportCategory(e){
  const s=typeof e?.message==="string"?e.message.toLowerCase():"";
  if(/invalid.*header|header.*invalid|byte.?string|invalid character|header.*newline/.test(s))return "transport_header";
  if(/illegal invocation|request context|outside.*request|different request/.test(s))return "transport_runtime_context";
  if(/dns|name resolution|resolve host/.test(s))return "transport_dns";
  if(/tls|ssl|certificate/.test(s))return "transport_tls";
  if(/redirect/.test(s))return "transport_redirect";
  if(/network|connection|socket|fetch failed/.test(s))return "transport_network";
  return "transport_unknown";
}
// Manual mode is supported across Workers runtime versions. Never follow a
// redirect or resend credentials, including redirects to the same origin.
function isRedirect(response){return response.status>=300&&response.status<400;}
function redirectTarget(response,source){
  const location=response.headers.get("Location");
  if(!location)return "missing";
  try{
    const target=new URL(location,source);
    if(target.protocol!=="https:"||target.username||target.password)return "unsafe";
    return target.origin===new URL(source).origin?"same_origin":"different_origin";
  }catch{return "invalid";}
}
// Owner-authenticated, fixed read-only model lookup. No inference, no prompt,
// no model response body or credential returned; bounded, no retries.
export async function checkGroqModel(env,fetcher=(url,init)=>globalThis.fetch(url,init),timeoutMs=8000){
  let authorization;
  try{authorization=groqAuthorization(env);new Headers({Authorization:authorization});}
  catch(e){return {status:e instanceof ProtocolError?e.code:"transport_header"};}
  const abort=new AbortController();
  try{
    const pending=Promise.resolve().then(()=>fetcher("https://api.groq.com/openai/v1/models/openai/gpt-oss-120b",{
      method:"GET",redirect:"manual",signal:abort.signal,headers:{Authorization:authorization}
    }));
    pending.then(r=>{if(abort.signal.aborted)void r.body?.cancel().catch(()=>{});},()=>{});
    const response=await bounded(pending,abort.signal,timeoutMs,"diagnostic_timeout");
    void response.body?.cancel().catch(()=>{});
    if(isRedirect(response))return {status:"groq_redirect_blocked",httpStatus:response.status,redirectTarget:redirectTarget(response,"https://api.groq.com/openai/v1/models/openai/gpt-oss-120b")};
    return {status:response.ok?"groq_model_reachable":classifyHttp(response.status),httpStatus:response.status};
  }catch(e){return {status:e instanceof ProtocolError?e.code:transportCategory(e)};}
  finally{abort.abort();}
}
// Account-wide Workers AI usage, verified against the dashboard. Fixed aggregate
// query, no inference, no prompts, no provider keys or raw analytics exposed.
export function accountUsageReader(env,fetcher=(url,init)=>globalThis.fetch(url,init),timeoutMs=3000){
  const account=env.CF_ANALYTICS_ACCOUNT_ID,token=env.CF_ANALYTICS_READ_TOKEN;
  if(typeof account!=="string"||!/^[0-9a-f]{32}$/.test(account)||
    typeof token!=="string"||!/^[\x21-\x7e]{1,512}$/.test(token))return null;
  const query="query Usage($account:String!,$day:Date!) { viewer { accounts(filter:{accountTag:$account}) { aiInferenceAdaptiveGroups(limit:1,filter:{date:$day}) { count sum { totalNeurons } } } } }";
  return async day=>{
    const abort=new AbortController();
    const deadline=Date.now()+timeoutMs;
    const wait=p=>bounded(p,abort.signal,Math.max(1,deadline-Date.now()),"analytics_timeout");
    try{
      const pending=Promise.resolve().then(()=>fetcher("https://api.cloudflare.com/client/v4/graphql",{
        method:"POST",redirect:"manual",signal:abort.signal,
        headers:{Authorization:"Bearer "+token,"Content-Type":"application/json"},
        body:JSON.stringify({query,variables:{account,day:new Date(day).toISOString().slice(0,10)}})
      }));
      pending.then(r=>{if(abort.signal.aborted)void r.body?.cancel().catch(()=>{});},()=>{});
      const response=await wait(pending);
      if(response.status>=300&&response.status<400){void response.body?.cancel().catch(()=>{});return {status:"redirect_blocked"};}
      if(!response.ok){
        void response.body?.cancel().catch(()=>{});
        return {status:response.status===401?"http_401":response.status===403?"http_403":
          response.status===429?"http_429":response.status>=500?"http_5xx":"http_error"};
      }
      const reader=response.body?.getReader();if(!reader)return {status:"missing_body"};
      let size=0,body="";const decoder=new TextDecoder("utf-8",{fatal:true});
      try{
        while(true){
          const x=await wait(reader.read());if(x.done)break;size+=x.value.byteLength;
          if(size>16384)return {status:"response_too_large"};
          body+=decoder.decode(x.value,{stream:true});
        }
        body+=decoder.decode();
      }finally{void reader.cancel().catch(()=>{});try{reader.releaseLock();}catch{}}
      let j;try{j=JSON.parse(body);}catch{return {status:"invalid_json"};}
      if(j?.errors!=null){
        if(!Array.isArray(j.errors))return {status:"invalid_graphql_response"};
        if(j.errors.length){
          const messages=j.errors.map(x=>typeof x?.message==="string"?x.message.toLowerCase():"").join(" ");
          const status=messages.includes("not authorized")||messages.includes("unauthorized")||
            messages.includes("does not have access")?"graphql_forbidden":
            messages.includes("rate limiter")||messages.includes("too many queries")?"graphql_rate_limited":
            messages.includes("unknown field")||messages.includes("error parsing")||
            messages.includes("query contains error")?"graphql_query_error":
            messages.includes("unavailable")||messages.includes("try again later")?"graphql_temporary_error":"graphql_error";
          return {status};
        }
      }
      const a=j?.data?.viewer?.accounts;
      if(!Array.isArray(a)||a.length!==1)return {status:"invalid_account_shape"};
      const rows=a[0]?.aiInferenceAdaptiveGroups;
      if(!Array.isArray(rows)||rows.length>1)return {status:"invalid_rows"};
      if(rows.length===0)return {neurons:0};
      const v=rows[0]?.sum?.totalNeurons;
      return typeof v==="number"&&Number.isFinite(v)&&v>=0&&v<=1e12?{neurons:v}:{status:"invalid_neuron_value"};
    }catch(e){
      return {status:e instanceof ProtocolError&&e.code==="analytics_timeout"?"analytics_timeout":"analytics_transport_error"};
    }finally{abort.abort();}
  };
}
// Groq documents request headers as RPD and token headers as TPM.
// Parse only bounded numbers/durations; no raw header or body is persisted.
export function groqRateHeaders(headers,status){
  const num=name=>{
    const v=headers.get(name);
    return v!==null&&/^\d{1,10}$/.test(v)&&Number(v)<=1e9?Number(v):null;
  };
  const duration=name=>{
    const v=headers.get(name);
    if(v===null||v.length>40)return null;
    const m=/^(?:(\d+)h)?(?:(\d+)m)?(?:(\d+(?:\.\d{1,3})?)s)?(?:(\d+)ms)?$/.exec(v);
    if(!m||!m.slice(1).some(x=>x!==undefined))return null;
    const ms=Math.ceil((Number(m[1]??0)*3600+Number(m[2]??0)*60+Number(m[3]??0))*1000+Number(m[4]??0));
    return Number.isSafeInteger(ms)&&ms>=0&&ms<=86400000?ms:null;
  };
  const pair=name=>{
    const limit=num("x-ratelimit-limit-"+name),remaining=num("x-ratelimit-remaining-"+name),
      resetMs=duration("x-ratelimit-reset-"+name);
    return limit>0&&remaining!==null&&remaining<=limit&&resetMs!==null?{limit,remaining,resetMs}:null;
  };
  const rate={};
  if(status>=200&&status<300||status===429){
    const tokens=pair("tokens"),requests=pair("requests");
    if(tokens)rate.minuteTokens=tokens;
    if(requests)rate.dayRequests=requests;
    const quality=(name,value)=>value?"valid":
      ["limit","remaining","reset"].every(k=>headers.has("x-ratelimit-"+k+"-"+name))?"invalid":"missing";
    rate.headerStatus={minuteTokens:quality("tokens",tokens),dayRequests:quality("requests",requests)};
    if(status===429){
      const raw=headers.get("retry-after");
      // Missing/invalid Retry-After: avoid retry storms without claiming daily exhaustion.
      const seconds=raw!==null&&/^\d{1,5}(?:\.\d{1,3})?$/.test(raw)?Number(raw):NaN;
      rate.retryMs=Number.isFinite(seconds)&&seconds<=86400?Math.ceil(seconds*1000):60000;
    }
  }
  return rate;
}
// Real adapters are not invoked by tests. Unknown binding exceptions are not
// assumed to be safe fallback conditions. No raw error/response body logging.
// Resolve the runtime fetch at call time with its original global receiver.
export function providers(env,fetcher=(url,init)=>globalThis.fetch(url,init)){
  return async(provider,payload,signal,onGroqRate)=>{
    if(provider==="cloudflare"){
      requireOk(env.AI?.run,"disabled");
      try {
        // Fail fast on model capacity rather than waiting in a queue.
        const result=await env.AI.run(MODELS.cloudflare,payload,{rejectIfBusy:true});
        if(signal.aborted){if(result instanceof ReadableStream)void result.cancel().catch(()=>{});throw err("canceled");}
        if(result instanceof ReadableStream)return result;
        if(result instanceof Response){if(!result.ok){void result.body?.cancel().catch(()=>{});throw err(classifyHttp(result.status));}
          requireOk(result.body,"unsupported_stream");return result.body;}
        throw err("unsupported_stream");
      } catch(e) {
        if(e instanceof ProtocolError)throw e;
        const code=classifyCloudflareError(e);
        if(code)throw err(code);
        throw e;
      }
    }
    requireOk(provider==="groq","disabled");
    const authorization=groqAuthorization(env);
    let result;
    try {
      result=await fetcher("https://api.groq.com/openai/v1/chat/completions",{
        method:"POST",redirect:"manual",signal,headers:{Authorization:authorization,"Content-Type":"application/json"},
        body:JSON.stringify(payload)
      });
    } catch(e) {
      // No raw exception text, URL details, headers or secrets sent to the client.
      // Unknown transport outcome is not a verified retry/fallback opportunity.
      if(signal.aborted)throw err("canceled");
      if(e instanceof ProtocolError)throw e;
      throw err("upstream_transport_unknown");
    }
    if(isRedirect(result)){void result.body?.cancel().catch(()=>{});throw err("upstream_redirect_blocked");}
    const rate=groqRateHeaders(result.headers,result.status);
    if(Object.keys(rate).length&&typeof onGroqRate==="function"){
      // If state cannot be persisted after dispatch, remote completion is
      // uncertain. Keep the original lease rather than release/retry early.
      try{await onGroqRate(rate);}
      catch{void result.body?.cancel().catch(()=>{});throw err("upstream_transport_unknown");}
    }
    if(!result.ok){
      void result.body?.cancel().catch(()=>{});
      // Keep the legacy classification. Only pass the HTTP status internally,
      // never the provider response, headers, credentials or failed generation.
      throw Object.assign(err(classifyHttp(result.status)),{upstreamStatus:result.status});
    }
    requireOk(result.body&&(result.headers.get("Content-Type")??"").includes("text/event-stream"),"unsupported_stream");
    return result.body;
  };
}
export function createHandler({gate,open,ownerSecret,enabled=false,throttle,checkGroq,diagnosticThrottle,readCloudflareUsage,prepareRequest=null,autoChat=null,autoTiming=null,agentPilot=null,knowledgeChat=null,contextualKnowledgeChat=null,structuredTask=null,resolveStructuredFixture=null,runLegacyC1dEvaluation=null,runC1dQualityEvaluation=null,deadlineMs=90000,idleMs=20000,firstMs=20000,clock=()=>Date.now()}){
  // Active controls are local to the single account DO; persistent lease prevents
  // overlap across recreation. Cancellation is best effort upstream.
  const active=new Map();
  let evaluationActive=false;
  return async function handle(r){
    try{
      const path=new URL(r.url).pathname;
      if(evaluationActive&&path!=="/v1/c1d-eval"&&path!=="/v1/c1d-quality-eval")throw err("busy");
      const pilot=path==="/v1/agent"&&typeof agentPilot==="function";
      requireOk(pilot||["/v1/pairing","/v1/enroll","/v1/revoke","/v1/chat","/v1/structured-task","/v1/devices","/v1/diagnose-groq","/v1/cloudflare-usage","/v1/groq-usage","/v1/fallback-test","/v1/c1d-eval","/v1/c1d-quality-eval"].includes(path),"not_found");
      requireOk(r.method==="POST","method_not_allowed");
      requireOk(enabled===true,"disabled");
      if(path==="/v1/pairing"||path==="/v1/revoke"||path==="/v1/devices"||path==="/v1/diagnose-groq"||path==="/v1/cloudflare-usage"||path==="/v1/groq-usage"||path==="/v1/fallback-test"||path==="/v1/c1d-eval"||path==="/v1/c1d-quality-eval"){
        requireOk(await equalSecret(ownerBearer(r),ownerSecret),"unauthorized");
        const v=await readJson(r);
        if(path==="/v1/c1d-quality-eval"){
          fields(v,["suite","confirmation"]);
          requireOk(v.suite===C1D_QUALITY_SUITE_ID&&v.confirmation===C1D_QUALITY_CONFIRMATION,"invalid_request");
          requireOk(typeof runC1dQualityEvaluation==="function","disabled");
          requireOk(!evaluationActive,"busy");
          evaluationActive=true;
          try{return await runC1dQualityEvaluation({request:r,gate,open,readCloudflareUsage,onClose:()=>{evaluationActive=false;}});}
          catch(e){evaluationActive=false;throw e;}
        }
        if(path==="/v1/c1d-eval"){
          fields(v,Object.hasOwn(v,"resumeFrom")?["suite","resumeFrom"]:["suite"]);
          requireOk(v.suite==="synthetic-paired-pilot-v1","invalid_request");
          const resumeFrom=validateC1dCursor(Object.hasOwn(v,"resumeFrom")?v.resumeFrom:0);
          requireOk(typeof runLegacyC1dEvaluation==="function","disabled");
          requireOk(!evaluationActive,"busy");
          evaluationActive=true;
          try{return await runLegacyC1dEvaluation({request:r,gate,open,resumeFrom,onClose:()=>{evaluationActive=false;}});}
          catch(e){evaluationActive=false;throw e;}
        }
        if(path==="/v1/fallback-test"){
          if(Object.keys(v).length===0)return json(await gate.fallbackTestStatus());
          fields(v,["deviceId"]);return json(await gate.armFallbackTest(v.deviceId));
        }
        if(path==="/v1/groq-usage"){
          fields(v,[]);return json(await gate.groqUsageStatus());
        }
        if(path==="/v1/cloudflare-usage"){
          fields(v,[]);return json({...await gate.cloudflareUsageStatus(),analyticsConfigured:typeof readCloudflareUsage==="function"});
        }
        if(path==="/v1/diagnose-groq"){
          fields(v,[]);requireOk(typeof checkGroq==="function"&&typeof diagnosticThrottle==="function","disabled");
          await diagnosticThrottle();return json(await checkGroq());
        }
        if(path==="/v1/pairing"){
          fields(v,Object.hasOwn(v,"diagnosticProvider")?["secondaryAllowed","diagnosticProvider"]:["secondaryAllowed"]);
          return json({pairing:await gate.issuePairing(v.secondaryAllowed,v.diagnosticProvider??"auto")});
        }
        if(path==="/v1/devices"){fields(v,[]);return json({devices:await gate.listDevices()});}
        fields(v,["deviceId"]);requireOk(typeof v.deviceId==="string"&&HEX.test(v.deviceId),"invalid_request");
        const result=await gate.revoke(v.deviceId);
        for(const a of active.values())if(a.device===v.deviceId)a.abort.abort();
        return json(result);
      }
      if(path==="/v1/enroll"){
        // Account-wide throttle, persisted before validating the one-time code.
        requireOk(typeof throttle==="function","state_unavailable");
        await throttle();
        const v=await readJson(r);fields(v,["pairing"]);
        return json(await gate.enroll(v.pairing));
      }
      const credential=bearer(r),device=r.headers.get("X-Cherry-Device");
      requireOk(HEX.test(device??""),"unauthorized");
      const v=await readJson(r);fields(v,["request","consent"]);
      requireOk(v.consent&&typeof v.consent==="object"&&!Array.isArray(v.consent),"consent_required");
      fields(v.consent,["version","cloudflare","groq","scope"]);
      const reviewed=v.consent.scope==="reviewed-knowledge-v1",contextual=v.consent.scope==="app-knowledge-v2";
      let experiment=null;
      if(pilot){
        requireOk(v.consent.scope==="knowledge-agent-v1"&&v.consent.version===1&&
          v.consent.cloudflare===true&&v.consent.groq===true,"consent_required");
        const snapshot=await gate.admissionSnapshot(device,credential);
        requireOk(!snapshot.leaseActive,"busy");
        experiment=await agentPilot(v.request,device,snapshot,clock,r.signal);
      }else requireOk(v.consent.version===1&&v.consent.cloudflare===true&&typeof v.consent.groq==="boolean"&&
        (v.consent.scope==="synthetic-development-only"||((reviewed||contextual)&&path==="/v1/chat")),"consent_required");
      if(path==="/v1/structured-task"){
        requireOk(typeof structuredTask==="function"&&typeof resolveStructuredFixture==="function","disabled");
        const request=validateRequest(v.request),fixture=resolveStructuredFixture(request);
        requireOk(fixture!==null,"invalid_request");
        requireOk(v.consent.groq===true,"consent_required");
        requireOk(!r.signal.aborted,"canceled");
        // Existing account authentication is checked before the private task claim.
        await gate.admissionSnapshot(device,credential);
        requireOk(!r.signal.aborted,"canceled");
        const key="structured:"+device+":"+request.taskId;
        requireOk(!active.has(key),"duplicate_request");
        const abort=new AbortController(),cancel=()=>abort.abort();
        active.set(key,{device,abort});
        r.signal.addEventListener("abort",cancel,{once:true});
        if(r.signal.aborted)cancel();
        try{return json(await structuredTask({request,fixture,deviceId:device,credential,
          signal:abort.signal,consent:v.consent,clock}));}
        finally{abort.abort();active.delete(key);r.signal.removeEventListener("abort",cancel);}
      }
      // Reviewed Knowledge is a separate opt-in scope, with the same Auto path.
      // Authenticate the paired device before verifying any candidate content.
      let chatInput=experiment?.request??v.request;
      if(reviewed||contextual){
        const normalizeKnowledge=contextual?contextualKnowledgeChat:knowledgeChat;
        requireOk(typeof normalizeKnowledge==="function"&&autoChat!==null,"disabled");
        requireOk(!r.signal.aborted,"canceled");
        await gate.admissionSnapshot(device,credential);
        requireOk(!r.signal.aborted,"canceled");
        chatInput=await normalizeKnowledge(v.request,r.signal);
      }
      // v2 normal chat is explicitly injected; v1 diagnostics are unchanged.
      const automatic=chatInput?.version===2;
      if(automatic)requireOk(typeof autoChat?.normalizeRequest==="function"&&typeof autoChat?.prepareRequest==="function","disabled");
      const request=validateRequest(automatic?autoChat.normalizeRequest(chatInput):chatInput);
      const prepare=pilot?null:automatic?autoChat.prepareRequest:prepareRequest;
      const timing=(pilot||automatic)&&autoTiming?autoTiming:{deadlineMs,firstMs,idleMs};
      const chatDeadline=pilot?Math.min(timing.deadlineMs,experiment.until-clock()):timing.deadlineMs,chatFirst=timing.firstMs,chatIdle=timing.idleMs;
      const autoStart=automatic||pilot?clock():null;
      requireOk(!r.signal.aborted,"canceled");
      if(typeof readCloudflareUsage==="function"){
        const refresh=gate.refreshCloudflareUsage(device,credential,request,readCloudflareUsage);
        if(automatic||pilot)await bounded(refresh,r.signal,Math.max(1,chatDeadline-(clock()-autoStart)),"deadline_too_short");
        else await refresh;
        requireOk(!r.signal.aborted,"canceled");
      }
      // Optional server-injected C1c preparation. The default Worker does not
      // provide this callback yet, so the existing v1 path remains unchanged.
      const taskStart=autoStart??clock();
      const prepareRemaining=()=>chatDeadline-(clock()-taskStart);
      requireOk(prepareRemaining()>0,"deadline_too_short");
      const prepared=typeof prepare==="function"?await bounded(
        Promise.resolve().then(()=>prepare(request,{
          gate,deviceId:device,credential,requestConsent:v.consent.groq,
          ...(contextual?{knowledgeQuestion:v.request.question}:{}),
          deadlineMs:chatDeadline,remainingMs:Math.max(0,prepareRemaining()),firstMs:chatFirst,idleMs:chatIdle,leaseMs:LEASE_MS,now:clock(),signal:r.signal
        })),r.signal,Math.max(1,prepareRemaining()),"deadline_too_short"
      ):null;
      requireOk(!r.signal.aborted,"canceled");
      requireOk(prepareRemaining()>0,"deadline_too_short");
      if(automatic)requireOk(prepared!==null&&prepared!==undefined,"state_unavailable");
      let effectiveRequest=request,payloads=experiment?.payloads??null,routePolicy=experiment?.routePolicy??null;
      if(prepared!==null){
        requireOk(prepared&&typeof prepared==="object"&&!Array.isArray(prepared),"invalid_request");
        const hasRoutePolicy=Object.hasOwn(prepared,"routePolicy");
        fields(prepared,hasRoutePolicy?["mode","request","payloads","routePolicy"]:["mode","request","payloads"]);
        if(hasRoutePolicy){
          const rp=prepared.routePolicy;
          requireOk(rp&&typeof rp==="object"&&!Array.isArray(rp)&&Object.keys(rp).length===2&&
            Object.hasOwn(rp,"preferredProvider")&&Object.hasOwn(rp,"allowAlternate")&&
            ["cloudflare","groq"].includes(rp.preferredProvider)&&typeof rp.allowAlternate==="boolean","invalid_request");
          routePolicy={preferredProvider:rp.preferredProvider,allowAlternate:rp.allowAlternate};
        }
        requireOk(prepared.mode==="fixed"||prepared.mode==="adaptive","invalid_request");
        effectiveRequest=validateRequest(prepared.request);
        const selected=effectiveRequest.messages,offset=request.messages.length-selected.length;
        requireOk(offset>=0&&JSON.stringify(request.messages.slice(offset))===JSON.stringify(selected),"invalid_request");
        requireOk(effectiveRequest.version===request.version&&effectiveRequest.requestId===request.requestId&&
          effectiveRequest.taskId===request.taskId&&effectiveRequest.maxTokens<=request.maxTokens,"invalid_request");
        if(prepared.mode==="fixed"){
          requireOk(effectiveRequest.effort===request.effort&&effectiveRequest.maxTokens===request.maxTokens,"invalid_request");
        }else{
          const ceiling=EFFORT_ORDER.indexOf(request.effort),chosen=EFFORT_ORDER.indexOf(effectiveRequest.effort);
          requireOk(ceiling>=0&&chosen>=0&&chosen<=ceiling,"invalid_request");
        }
        payloads=prepared.payloads;
        if(automatic)requireOk(prepared.mode==="adaptive"&&routePolicy!==null&&payloads!==null&&payloads!==undefined&&
          offset===0&&effectiveRequest.effort===request.effort,"invalid_request");
      }
      experiment?.consume();
      const lease=await gate.begin(device,credential,effectiveRequest,v.consent.groq,payloads,routePolicy,automatic||pilot);
      const abort=new AbortController(),start=taskStart,key=lease.leaseId;
      active.set(key,{device,abort});
      const cancel=()=>abort.abort();
      r.signal.addEventListener("abort",cancel,{once:true});
      if(r.signal.aborted)cancel();
      let provider=lease.provider,fallbackTarget=lease.fallbackProvider??null,visible=false,usage=null,reader=null,finished=false,releaseSafe=true;
      const remaining=()=>Math.min(chatDeadline-(clock()-start),lease.expires-clock()-5000);
      const envelope=()=>({version:1,requestId:effectiveRequest.requestId,taskId:effectiveRequest.taskId,provider,model:MODELS[provider]});
      const wait=(p,ms,code)=>{
        requireOk(remaining()>0,"upstream_timeout");
        return bounded(p,abort.signal,Math.min(ms,remaining()),code);
      };
      async function* chunks(stream,phaseBudget){
        reader=stream.getReader();
        try{
          while(true){
            const budget=phaseBudget();
            requireOk(budget>0,"upstream_timeout");
            const x=await wait(reader.read(),budget,"upstream_timeout");
            if(x.done)break;
            yield x.value;
          }
        }finally{
          // Do not wait indefinitely on a provider's cancellation callback.
          try{void reader.cancel().catch(()=>{});reader.releaseLock();}catch{}
          reader=null;
        }
      }
      async function* events(){
        try{
          for(let attempt=0;attempt<2;attempt++){
            let stream,attemptError=null,opened=false;
            try{
              // If the binding has not returned a stream, timeout/cancel cannot
              // prove remote inference stopped. Keep reservation/lease until expiry.
              const opening=Promise.resolve().then(()=>{
                requireOk(!abort.signal.aborted,"canceled");
                // Explicit owner-armed diagnostic, only for the matching fixed
                // synthetic prompt. Inject before any Cloudflare inference;
                // reuse ordinary fallback path, not quota latch or special route.
                if(provider==="cloudflare"&&lease.simulatePrimaryFailure===true)throw err("upstream_unavailable");
                return open(provider,payloads?payloads[provider]:buildPayload(provider,effectiveRequest),abort.signal,
                  provider==="groq"?rate=>gate.noteGroqRate(key,rate):undefined);
              });
              opening.then(s=>{if(abort.signal.aborted||!releaseSafe)void s?.cancel?.().catch(()=>{});},()=>{});
              try{
                stream=await wait(opening,chatFirst,"upstream_timeout");opened=true;
                // An iterator return during a yielded text/usage event bypasses
                // the post-loop checks. Mark uncertainty as soon as a stream
                // opens; only a verified finish may release this lease early.
                releaseSafe=false;
              }
              catch(e){if(e.code==="upstream_timeout"||e.code==="canceled"||e.code==="upstream_transport_unknown")releaseSafe=false;throw e;}
              const firstDeadline=clock()+chatFirst;
              let meaningful=false;
              const phaseBudget=()=>meaningful?chatIdle:firstDeadline-clock();
              const it=normalizeStream(provider,effectiveRequest,chunks(stream,phaseBudget),experiment?.tools)[Symbol.asyncIterator]();
              try{
                while(true){
                  const budget=phaseBudget();
                  requireOk(budget>0,"upstream_timeout");
                  const next=await wait(it.next(),budget,"upstream_timeout");
                  if(next.done)break;
                  const e=next.value;
                  requireOk(!abort.signal.aborted,"canceled");
                  if(e.type==="start")continue; // only expose chosen provider on output
                  if(e.type==="error"){attemptError=e.code;break;}
                  if(e.type==="text_delta"){visible=true;meaningful=true;}
                  if(e.type==="usage"&&e.status==="actual")usage=e;
                  if(e.type==="finish"){await gate.finish(key,provider,usage,e.status);finished=true;}
                  if(pilot&&e.type==="finish"){
                    const {inputEstimate,outputCap}=reserveEstimateForPayload(provider,payloads[provider],effectiveRequest.maxTokens);
                    const waitMs=e.status==="search"&&provider==="groq"?
                      Math.min(61000,Math.max(0,lease.expires-LEASE_MS+61000-clock())):0;
                    yield {...e,inputEstimate,outputCap,waitMs};
                  }else yield e;
                }
              }finally{void it.return?.().catch(()=>{});}
            }catch(e){attemptError=safeCode(e);if(opened&&(e.code==="upstream_timeout"||e.code==="canceled"))releaseSafe=false;}
            if(finished)return;
            // An opened stream can still be computing remotely. Do not attempt
            // fallback or release its lease on any uncertain terminal outcome.
            if(opened)releaseSafe=false;
            // The Cloudflare adapter maps only confirmed 3036 to this code
            // before opening. Persist even when the owner denies secondary use.
            if(provider==="cloudflare"&&!opened&&attemptError==="quota_exhausted"){
              try{await gate.noteCloudflareQuota(key);}
              catch(e){attemptError=safeCode(e);releaseSafe=false;}
            }
            if(attemptError&&releaseSafe&&!abort.signal.aborted&&remaining()>0&&!usage&&fallbackTarget&&
              canFallback({provider,targetProvider:fallbackTarget,code:attemptError,visible,toolStarted:false,canceled:false,
                secondaryAllowed:lease.secondaryAllowed===true,primaryAllowed:lease.primaryAllowed===true})){
              try{
                const switched=await gate.fallback(key,{code:attemptError,visible,toolStarted:false,canceled:false,targetProvider:fallbackTarget});
                provider=switched.provider;fallbackTarget=null;usage=null;continue;
              }catch(e){attemptError=safeCode(e);}
            }
            yield {...envelope(),type:abort.signal.aborted?"canceled":"error",code:abort.signal.aborted?"canceled":attemptError??"interrupted_stream",partial:visible};
            return;
          }
        }finally{
          abort.abort();if(reader)void reader.cancel().catch(()=>{});
          if(!finished&&releaseSafe){try{await gate.finish(key,provider,usage);}catch{}}
          active.delete(key);r.signal.removeEventListener("abort",cancel);
        }
      }
      const iter=events();
      const stream=new ReadableStream({
        async pull(c){try{const x=await iter.next();if(x.done)c.close();else c.enqueue(enc.encode("data: "+JSON.stringify(x.value)+"\n\n"));}
          catch{abort.abort();c.error(err("stream_error"));}},
        async cancel(){abort.abort();try{await iter.return();}catch{}}
      });
      return new Response(stream,{headers:{...safeHeaders,"Content-Type":"text/event-stream; charset=utf-8"}});
    }catch(e){const code=safeCode(e);return json({error:code},statusOf(code));}
  };
}
// Private, account-scoped DO. No public access to state or internal lease methods.
// No deployment is performed by this source/CI. Default configuration is disabled.
export function createGatewayStateHandler(ctx,env,{autoChat=null,autoTiming=null,agentPilot=null,knowledgeChat=null,contextualKnowledgeChat=null,structuredCoordinatorFactory=null,resolveStructuredFixture=null}={}){
    const atomic=durableAtomic(ctx.storage);
    const throttle=()=>ctx.storage.transactionSync(()=>{
      const now=Date.now(), prior=ctx.storage.kv.get("enrollment-attempts")??[];
      const recent=prior.filter(t=>t>now-60000);
      requireOk(recent.length<5,"rate_limited");recent.push(now);
      ctx.storage.kv.put("enrollment-attempts",recent);
    });
    const diagnosticThrottle=()=>ctx.storage.transactionSync(()=>{
      const now=Date.now(),prior=ctx.storage.kv.get("groq-diagnostic-at")??0;
      requireOk(now-prior>=10000,"rate_limited");ctx.storage.kv.put("groq-diagnostic-at",now);
    });
    const gate=new SecurityGate(atomic),open=providers(env),readCloudflareUsage=accountUsageReader(env);
    const structuredTask=typeof structuredCoordinatorFactory==="function"&&typeof resolveStructuredFixture==="function"&&env.CHERRY_STRUCTURED_TASK_ENABLED==="true"&&
      env.CHERRY_COMMUNICATION_V11_ENABLED==="true"&&env.CHERRY_COMMUNICATION_V12_ENABLED==="true"&&autoChat!==null?
      async({request,fixture,deviceId,credential,signal,consent,clock})=>{
        const readConsent=p=>!signal.aborted&&consent[p]===true;
        const runtime={
          authorization:groqAuthorization(env),
          claim:(r,kind,e)=>gate.claimStructuredTask(deviceId,credential,r,kind,e),
          markDispatch:(claimId,leaseId,p)=>gate.markStructuredDispatch(deviceId,credential,claimId,leaseId,p),
          save:(claimId,outcome)=>gate.saveStructuredOutcome(deviceId,claimId,outcome),
          async openStream(input,stageSignal,limit){
            requireOk(input.provider==="cloudflare","invalid_request");
            const remaining=()=>limit-clock();
            const wait=(p,ms)=>{requireOk(remaining()>0,"upstream_timeout");return bounded(p,stageSignal,Math.min(ms,remaining()),"upstream_timeout");};
            const opening=Promise.resolve().then(()=>{
              requireOk(!stageSignal.aborted&&remaining()>0,"canceled");
              return open("cloudflare",input.payload,stageSignal);
            });
            let accepted=false,failed=false;
            opening.then(stream=>{if(failed||stageSignal.aborted)void stream?.cancel?.().catch(()=>{});},()=>{});
            let stream;
            try{stream=await wait(opening,45000);accepted=true;}
            finally{if(!accepted)failed=true;}
            return (async function*(){
              const reader=stream.getReader();const firstDeadline=clock()+45000;let gotBytes=false;
              try{while(true){
                const x=await wait(reader.read(),gotBytes?25000:firstDeadline-clock());
                if(x.done)break;
                if(x.value.byteLength)gotBytes=true;
                yield x.value;
              }}finally{try{void reader.cancel().catch(()=>{});reader.releaseLock();}catch{}}
            })();
          }
        };
        const coordinator=structuredCoordinatorFactory({gate,deviceId,credential,clock,readConsent,
          readAnalytics:readCloudflareUsage??(async()=>({status:'analytics_unavailable'})),fetchFixture:(url,init)=>globalThis.fetch(url,init)},runtime);
        return coordinator.run({request,conversationId:request.taskId,explanationRequestId:crypto.randomUUID(),
          materialExplanation:fixture==="pendingZero",signal});
      }:null;
    return createHandler({gate,open,agentPilot,structuredTask,resolveStructuredFixture,checkGroq:()=>checkGroqModel(env),diagnosticThrottle,readCloudflareUsage,autoChat,autoTiming,knowledgeChat,contextualKnowledgeChat,
      runLegacyC1dEvaluation:env.C1D_LEGACY_EVAL_ENABLED==="true"?({request,gate,open,resumeFrom,onClose})=>createC1dEvaluationResponse({request,gate,open,readCloudflareUsage,resumeFrom,onClose}):null,
      runC1dQualityEvaluation:env.C1D_QUALITY_EVAL_ENABLED==="true"?({request,gate,open,readCloudflareUsage,onClose})=>createC1dQualityEvaluationResponse({request,gate,open,readCloudflareUsage,onClose}):null,
      ownerSecret:env.OWNER_ADMIN_SECRET,enabled:env.DEV_GATEWAY_ENABLED==="true"&&env.FREE_ACCOUNTS_CONFIRMED==="true",throttle});
}
export class CherryGatewayState {
  constructor(ctx,env){this.handle=createGatewayStateHandler(ctx,env);}
  fetch(r){return this.handle(r);}
}
export default {fetch(r,env){
  if(env.DEV_GATEWAY_ENABLED!=="true"||env.FREE_ACCOUNTS_CONFIRMED!=="true"||!env.GATEWAY_STATE)return json({error:"disabled"},503);
  const page=ownerPage(r,{c1dQualityEnabled:env.C1D_QUALITY_EVAL_ENABLED==="true"});
  if(page)return page;
  return env.GATEWAY_STATE.get(env.GATEWAY_STATE.idFromName("cherry-private-account-v1")).fetch(r);
}};
