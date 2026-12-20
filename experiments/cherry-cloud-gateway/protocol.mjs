// Gate B0: offline protocol core. No network, secrets, executable tools or HTTP entry point.
export const MODELS = Object.freeze({
  cloudflare: "@cf/google/gemma-4-26b-a4b-it",
  groq: "openai/gpt-oss-120b"
});
const SYSTEM = "You are Cherry AI. Answer naturally in Burmese or the user's language. Be concise unless detail is requested. Do not invent app data or claim actions were performed.";
const MAX_BYTES = 16000;
// Preserve all v1 short/simple/complex requests previously accepted.
// New effort levels are bounded, explicit quality preferences, not model-selected policy.
export const EFFORT_CAPS = Object.freeze({simple:2048,standard:2048,complex:4096,deep:8192});
export const EFFORT_ORDER = Object.freeze(["simple","standard","complex","deep"]);
export class ProtocolError extends Error {
  constructor(code) { super(code); this.name = "ProtocolError"; this.code = code; }
}
function requireCondition(ok, code = "invalid_request") {
  if (!ok) throw new ProtocolError(code);
}
const exact = (value, keys) => value !== null && typeof value === "object" &&
  !Array.isArray(value) && Object.keys(value).every(k => keys.includes(k));
const utf8size = text => new TextEncoder().encode(text).length;

export function validateRequest(input) {
  requireCondition(exact(input, ["version","requestId","taskId","messages","maxTokens","effort"]));
  requireCondition(input.version === 1);
  for (const id of [input.requestId,input.taskId])
    requireCondition(typeof id === "string" && /^[A-Za-z0-9_-]{16,80}$/.test(id));
  requireCondition(typeof input.effort==="string" && Object.hasOwn(EFFORT_CAPS,input.effort));
  requireCondition(Number.isInteger(input.maxTokens) && input.maxTokens >= 64 && input.maxTokens <= EFFORT_CAPS[input.effort]);
  requireCondition(Array.isArray(input.messages) && input.messages.length >= 1 &&
    input.messages.length <= 19 && input.messages.length % 2 === 1);
  const messages = input.messages.map((m,i) => {
    requireCondition(exact(m,["role","content"]) && m.role === (i%2 ? "assistant" : "user"));
    requireCondition(typeof m.content === "string" && m.content.trim().length > 0 && utf8size(m.content) <= 8000);
    return {role:m.role, content:m.content};
  });
  requireCondition(utf8size(JSON.stringify(messages)) <= MAX_BYTES);
  return {version:1,requestId:input.requestId,taskId:input.taskId,
    messages,maxTokens:input.maxTokens,effort:input.effort};
}

export function buildPayload(provider, input) {
  const r = validateRequest(input);
  requireCondition(Object.hasOwn(MODELS,provider));
  const common = {
    messages:[{role:"system",content:SYSTEM},...r.messages],
    stream:true,max_completion_tokens:r.maxTokens,temperature:0.4
  };
  // No caller-controlled model, URL, system prompt, arbitrary tools or paid tier.
  if (provider === "cloudflare") return {...common,store:false,
    chat_template_kwargs:{enable_thinking:r.effort==="complex"||r.effort==="deep"}};
  return {...common,model:MODELS.groq,reasoning_effort:r.effort==="deep"?"high":r.effort==="complex"?"medium":"low",include_reasoning:false,stream_options:{include_usage:true}};
}

// Only classified upstream failures BEFORE visible output/side effects are eligible.
export function canFallback({provider,targetProvider,code,visible=false,toolStarted=false,canceled=false,
  secondaryAllowed=false,primaryAllowed=false}) {
  const target=targetProvider??(provider==="cloudflare"?"groq":null);
  const directionAllowed=(provider==="cloudflare"&&target==="groq"&&secondaryAllowed===true)||
    (provider==="groq"&&target==="cloudflare"&&primaryAllowed===true);
  return directionAllowed && !visible && !toolStarted && !canceled &&
    ["quota_exhausted","upstream_capacity","upstream_unavailable","upstream_timeout"].includes(code);
}
export function classifyHttp(status) {
  if (status===401 || status===403) return "upstream_auth";
  if (status===429) return "rate_limited"; // ambiguous: not automatically quota exhaustion
  if (status===408 || status===504) return "upstream_timeout";
  if (status>=500 && status<=599) return "upstream_unavailable";
  return "upstream_rejected";
}

export function classifyCloudflareError(error) {
  const raw = error?.code ?? error?.cause?.code ?? error?.error?.code;
  const code = typeof raw === "number" || (typeof raw === "string" && /^\d+$/.test(raw)) ? Number(raw) : NaN;
  // Documented Workers AI codes: 3036 daily allocation, 3040 capacity,
  // 3007 timeout, 3008 aborted.
  if (code === 3036) return "quota_exhausted";
  if (code === 3040) return "upstream_capacity";
  if (code === 3007) return "upstream_timeout";
  if (code === 3008) return "canceled";
  const status = error?.status ?? error?.response?.status;
  if (Number.isInteger(status)) return classifyHttp(status);
  return null;
}

// Strict incremental SSE decoder. It accepts UTF-8 byte chunks, CRLF even when
// split across reads, comments and multi-line data; never displays malformed JSON.
export async function* ssePayloads(chunks) {
  const decoder=new TextDecoder("utf-8",{fatal:true});
  let buffer="", lines=[], eventSize=0, total=0;
  function line(value) {
    if (value==="") {
      const payload=lines.length?lines.join("\n"):null;
      lines=[];eventSize=0;return payload;
    }
    if (value.startsWith("data:")) {
      const data=value.slice(5).replace(/^ /,"");
      eventSize+=data.length;
      requireCondition(eventSize<=65536,"invalid_stream");
      lines.push(data);
    }
    return null;
  }
  function* drain(eof=false) {
    for (;;) {
      const i=buffer.search(/[\r\n]/);
      if (i<0) break;
      if (!eof && buffer[i]==="\r" && i===buffer.length-1) break;
      const width=buffer[i]==="\r" && buffer[i+1]==="\n"?2:1;
      const value=buffer.slice(0,i);
      buffer=buffer.slice(i+width);
      const data=line(value);
      if(data!==null) yield data;
    }
    requireCondition(buffer.length<=65536,"invalid_stream");
  }
  try {
    for await (const chunk of chunks) {
      requireCondition(chunk instanceof Uint8Array,"invalid_stream");
      total+=chunk.byteLength;
      requireCondition(total<=2*1024*1024,"stream_limit");
      buffer+=decoder.decode(chunk,{stream:true});
      yield* drain();
    }
    buffer+=decoder.decode();
    yield* drain(true);
    // A final unframed event is truncated, never treated as complete.
    requireCondition(!buffer.length && !lines.length,"interrupted_stream");
  } catch(e) {
    throw e instanceof ProtocolError?e:new ProtocolError("invalid_stream");
  }
}

export async function* normalizeStream(provider, request, chunks, tools=null, reportCache=false) {
  let searching=false;
  const r=validateRequest(request);
  requireCondition(Object.hasOwn(MODELS,provider));
  const envelope={version:1,requestId:r.requestId,taskId:r.taskId,provider,model:MODELS[provider]};
  let done=false, finish=null, visible=false, outputChars=0, format=null, usage=null, cfSummary=false, cacheObservation=null, cacheConflict=false;
  yield {...envelope,type:"start"};
  try {
    for await (const data of ssePayloads(chunks)) {
      requireCondition(!done,"invalid_stream");
      if (data==="[DONE]") {done=true;continue;}
      let obj;
      try {obj=JSON.parse(data);} catch {throw new ProtocolError("invalid_stream");}
      requireCondition(obj && typeof obj==="object" && !Array.isArray(obj),"invalid_stream");
      requireCondition(!obj.error && obj.success!==false,"upstream_stream_error");
      requireCondition(!cfSummary,"invalid_stream");
      // The legacy binding format has no explicit finish reason; report unknown,
      // not success, until the actual model's terminal semantics are verified.
      if(tools)requireCondition(obj.tool_calls==null&&obj.function_call==null,"invalid_tool");
      let delta="";
      // Observed Gemma REST SSE: structured chunks and explicit finish reason,
      // then a single empty response + final usage summary, followed by [DONE].
      // This is metadata only; never append or accept a second answer format.
      if (provider==="cloudflare" && format==="openai" && typeof obj.response==="string") {
        requireCondition(finish!==null && obj.response==="" && exact(obj,["response","usage"]) &&
          obj.usage && Number.isSafeInteger(obj.usage.prompt_tokens) && obj.usage.prompt_tokens>=0 &&
          Number.isSafeInteger(obj.usage.completion_tokens) && obj.usage.completion_tokens>=0,"unsupported_stream");
        cfSummary=true;
      } else if (provider==="cloudflare" && typeof obj.response==="string") {
        requireCondition((r.effort==="simple"||r.effort==="standard") && !obj.tool_calls && !obj.reasoning_content &&
          (!format || format==="legacy"),"unsupported_stream");
        format="legacy";delta=obj.response;
      } else if (Array.isArray(obj.choices)) {
        requireCondition(!format || format==="openai","invalid_stream");format="openai";
        requireCondition(obj.choices.length<=1,"invalid_stream");
        const choice=obj.choices[0];
        if(choice) {
          requireCondition(choice.index===undefined || choice.index===0,"invalid_stream");
          const part=choice.delta??{};
          requireCondition(part && typeof part==="object" && !Array.isArray(part),"invalid_stream");
          requireCondition(!part.function_call,"tools_not_enabled");
          if(part.tool_calls!=null&&!(tools&&Array.isArray(part.tool_calls)&&!part.tool_calls.length)){
            requireCondition(tools&&!visible&&!finish,"tools_not_enabled");
            tools.add(part.tool_calls);
            searching=true;
          }
          // Only explicit assistant content, never reasoning/reasoning_content.
          requireCondition(part.content==null || typeof part.content==="string","unsupported_stream");
          delta=part.content??"";
          requireCondition((!finish&&!searching)||!delta,"invalid_stream");
          if(choice.finish_reason!=null) {
            requireCondition(!finish && typeof choice.finish_reason==="string","invalid_stream");
            finish=choice.finish_reason;
          }
        }
      } else {throw new ProtocolError("unsupported_stream");}
      const u=obj.usage??obj.x_groq?.usage;
      if(u && Number.isSafeInteger(u.prompt_tokens) && u.prompt_tokens>=0 &&
          Number.isSafeInteger(u.completion_tokens) && u.completion_tokens>=0) {
        usage={status:"actual",inputTokens:u.prompt_tokens,outputTokens:u.completion_tokens};
        // Groq reports cache use as a subset of prompt_tokens; absent/invalid/conflicting
        // diagnostics stay unknown, not zero. No billing or rate-limit reconciliation.
        if(reportCache&&provider==="groq"){
          const c=u.prompt_tokens_details?.cached_tokens;
          if(Number.isSafeInteger(c)&&c>=0&&c<=u.prompt_tokens){
            const observation=JSON.stringify([u.prompt_tokens,u.completion_tokens,c]);
            if(cacheObservation!==null&&cacheObservation!==observation)cacheConflict=true;
            cacheObservation=observation;
            if(!cacheConflict)usage.cachedInputTokens=c;
          }else if(c!==undefined)cacheConflict=true;
        }
      }
      if(delta) {
        outputChars+=delta.length;
        requireCondition(outputChars<=32000,"stream_limit");
        visible=true;yield {...envelope,type:"text_delta",text:delta};
      }
    }
    requireCondition(done,"interrupted_stream");
    yield {...envelope,type:"usage",...(usage??{status:"unknown"})};
    if(searching){
      requireCondition(finish==="tool_calls"&&!visible,"invalid_tool");
      yield {...envelope,type:"finish",status:"search",reason:"tool_calls",...tools.finish()};
    } else if(format==="openai" && finish==="stop" && visible) {
      yield {...envelope,type:"finish",status:"complete",reason:"stop"};
    } else {
      yield {...envelope,type:"finish",status:"incomplete",
        reason:format==="legacy"?"unverified_terminal":finish==="length"?"length":"unverified_finish"};
    }
  } catch(e) {
    yield {...envelope,type:"error",code:e instanceof ProtocolError?e.code:"stream_error",partial:visible};
  }
}
