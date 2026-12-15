import {buildPayload,MODELS,ProtocolError,validateRequest,classifyHttp} from '../protocol.mjs';
import {SYNTHETIC_TASK_PROMPT,SYNTHETIC_KNOWLEDGE_PROMPT} from './task-fixtures.mjs';
const check=(ok,code='invalid_request')=>{if(!ok)throw new ProtocolError(code);};
const exact=(v,keys)=>v!==null&&typeof v==='object'&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const FIXTURES=Object.freeze({
 arithmetic:Object.freeze({prompt:SYNTHETIC_TASK_PROMPT,keys:Object.freeze(['actualTotal','reportedTotal','difference']),
  facts:Object.freeze({actualTotal:200,reportedTotal:210,difference:10}),
  schema:Object.freeze({type:'object',properties:Object.freeze({
   actualTotal:Object.freeze({type:'integer'}),reportedTotal:Object.freeze({type:'integer'}),difference:Object.freeze({type:'integer'})
  }),required:Object.freeze(['actualTotal','reportedTotal','difference']),additionalProperties:false})}),
 pendingZero:Object.freeze({prompt:SYNTHETIC_KNOWLEDGE_PROMPT,keys:Object.freeze(['aStatus','bValue']),
  facts:Object.freeze({aStatus:'pending',bValue:0}),
  schema:Object.freeze({type:'object',properties:Object.freeze({
   aStatus:Object.freeze({type:'string',enum:Object.freeze(['pending'])}),bValue:Object.freeze({type:'integer',enum:Object.freeze([0])})
  }),required:Object.freeze(['aStatus','bValue']),additionalProperties:false})})
});
export function structuredTaskFixture(requestInput){
 const r=validateRequest(requestInput);
 if(r.messages.length!==1||r.messages[0].role!=='user')return null;
 for(const [id,f] of Object.entries(FIXTURES))if(r.messages[0].content===f.prompt)return id;
 return null;
}
export function structuredTaskSchema(requestInput){
 const fixture=structuredTaskFixture(requestInput);check(fixture!==null,'unsupported_fixture');
 return structuredClone(FIXTURES[fixture].schema);
}
export function buildGroqStructuredTaskPayload(requestInput){
 const r=validateRequest(requestInput),fixture=structuredTaskFixture(r);check(fixture!==null,'unsupported_fixture');
 const payload=buildPayload('groq',r);
 payload.stream=false;
 delete payload.stream_options;
 payload.messages[0].content+='\nFor this task result, output only the JSON object matching the required schema. Do not include Markdown, prose, explanations, reasoning traces, or extra fields. Use only the supplied synthetic records.';
 payload.response_format={type:'json_schema',json_schema:{name:'cherry_task_result_v1',strict:true,schema:structuredClone(FIXTURES[fixture].schema)}};
 return payload;
}
export function buildStructuredTaskPayloads(requestInput){
 const r=validateRequest(requestInput);
 return {cloudflare:buildPayload('cloudflare',r),groq:buildGroqStructuredTaskPayload(r)};
}
function assertNoDuplicateKeys(source){
 let i=0,duplicate=false;
 const ws=()=>{while(i<source.length&&/\s/.test(source[i]))i++;};
 const string=()=>{
  const start=i++;let escaped=false;
  while(i<source.length){const c=source[i++];if(escaped){escaped=false;continue;}if(c==='\\'){escaped=true;continue;}if(c==='"')return JSON.parse(source.slice(start,i));}
  throw new ProtocolError('invalid_json');
 };
 const value=depth=>{
  check(depth<=32,'invalid_json');ws();const c=source[i];
  if(c==='{'){
   i++;ws();const keys=new Set();if(source[i]==='}'){i++;return;}
   while(i<source.length){ws();check(source[i]==='"','invalid_json');const key=string();if(keys.has(key))duplicate=true;keys.add(key);
    ws();check(source[i++ ]===':','invalid_json');value(depth+1);ws();
    if(source[i]==='}'){i++;return;}check(source[i++ ]===',','invalid_json');
   }throw new ProtocolError('invalid_json');
  }
  if(c==='['){i++;ws();if(source[i]===']'){i++;return;}while(i<source.length){value(depth+1);ws();if(source[i]===']'){i++;return;}check(source[i++ ]===',','invalid_json');}throw new ProtocolError('invalid_json');}
  if(c==='"'){string();return;}
  const start=i;while(i<source.length&&!/[\s,\]}]/.test(source[i]))i++;
  check(i>start,'invalid_json');
 };
 value(0);ws();check(i===source.length&&!duplicate,'invalid_json');
}
function validateFacts(fixture,content){
 let value;try{assertNoDuplicateKeys(content);value=JSON.parse(content);}catch(e){throw e instanceof ProtocolError?e:new ProtocolError('invalid_json');}
 const spec=FIXTURES[fixture];check(exact(value,spec.keys),'invalid_result');
 if(fixture==='arithmetic')check(spec.keys.every(k=>Number.isSafeInteger(value[k])),'invalid_result');
 else check(value.aStatus==='pending'&&value.bValue===0,'invalid_result');
 check(spec.keys.every(k=>Object.is(value[k],spec.facts[k])),'ground_truth_mismatch');
 return structuredClone(value);
}
export function normalizeGroqStructuredCompletion(response,requestInput){
 const r=validateRequest(requestInput),fixture=structuredTaskFixture(r);check(fixture!==null,'unsupported_fixture');
 check(response&&typeof response==='object'&&!Array.isArray(response),'invalid_response');
 check(response.object==='chat.completion'&&response.model===MODELS.groq,'provider_mismatch');
 check(typeof response.id==='string'&&response.id.length>=1&&response.id.length<=256,'invalid_response');
 check(Array.isArray(response.choices)&&response.choices.length===1,'invalid_response');
 const choice=response.choices[0];
 check(choice&&choice.index===0&&choice.finish_reason==='stop','incomplete_result');
 const message=choice.message;
 check(message&&message.role==='assistant'&&typeof message.content==='string'&&message.content.length>0,'invalid_response');
 check(message.refusal==null&&message.tool_calls==null&&message.function_call==null,'model_refusal');
 const usage=response.usage;
 check(usage&&Number.isSafeInteger(usage.prompt_tokens)&&usage.prompt_tokens>=0&&usage.prompt_tokens<=10000000&&
  Number.isSafeInteger(usage.completion_tokens)&&usage.completion_tokens>=0&&usage.completion_tokens<=10000000,'invalid_usage');
 if(usage.total_tokens!==undefined)check(Number.isSafeInteger(usage.total_tokens)&&usage.total_tokens===usage.prompt_tokens+usage.completion_tokens,'invalid_usage');
 const facts=validateFacts(fixture,message.content);
 return Object.freeze({event:Object.freeze({version:1,requestId:r.requestId,taskId:r.taskId,provider:'groq',model:MODELS.groq,
   type:'finish',status:'complete',reason:'stop'}),
  fixture,facts:Object.freeze(facts),usage:Object.freeze({inputTokens:usage.prompt_tokens,outputTokens:usage.completion_tokens}),
  provenance:Object.freeze({kind:'strict_json_schema_plus_synthetic_ground_truth',fixture,provider:'groq',responseId:response.id})});
}
export async function readGroqStructuredResponse(response,requestInput,{maxBytes=65536,signal,wait}={}){
 check(Number.isSafeInteger(maxBytes)&&maxBytes>=1024&&maxBytes<=262144,'invalid_request');
 check(response&&Number.isInteger(response.status)&&response.headers,'invalid_response');
 if(response.status>=300&&response.status<400){void response.body?.cancel?.().catch?.(()=>{});throw new ProtocolError('upstream_redirect_blocked');}
 if(!response.ok){void response.body?.cancel?.().catch?.(()=>{});throw new ProtocolError(classifyHttp(response.status));}
 const media=(response.headers.get('content-type')??'').split(';',1)[0].trim().toLowerCase();check(media==='application/json','unsupported_response');
 check(response.body&&typeof response.body.getReader==='function','missing_body');
 check(wait===undefined||typeof wait==='function','invalid_request');
 const reader=response.body.getReader(),decoder=new TextDecoder('utf-8',{fatal:true});let size=0,body='',complete=false;
 try{
  while(true){
   check(!signal?.aborted,'canceled');const read=reader.read();const x=wait?await wait(read):await read;if(x.done){complete=true;break;}
   size+=x.value.byteLength;check(size<=maxBytes,'response_too_large');body+=decoder.decode(x.value,{stream:true});
  }
  body+=decoder.decode();let parsed;try{parsed=JSON.parse(body);}catch{throw new ProtocolError('invalid_json');}
  return normalizeGroqStructuredCompletion(parsed,requestInput);
 }finally{
  if(!complete)void reader.cancel().catch(()=>{});
  try{reader.releaseLock();}catch{}
 }
}
