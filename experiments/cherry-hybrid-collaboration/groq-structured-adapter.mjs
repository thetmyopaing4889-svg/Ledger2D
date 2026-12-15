// Offline/server-injected non-stream Groq strict-schema adapter.
// Caller supplies the existing server-owned Bearer authorization and Groq rate functions.
// No deployment, retry, fallback or automatic lease release is performed here.
import {ProtocolError,classifyHttp} from '../cherry-cloud-gateway/protocol.mjs';
import {buildGroqStructuredTaskPayload,readGroqStructuredResponse} from '../cherry-cloud-gateway/c1f/structured-task.mjs';
const check=(ok,code='invalid_request')=>{if(!ok)throw new ProtocolError(code);};
const fail=code=>{throw new ProtocolError(code);};
export async function openGroqStructuredTask({authorization,payload,request,fetcher=(url,init)=>globalThis.fetch(url,init),
 signal,wait,onGroqRate,rateHeaders,maxBytes=65536}={}){
 check(typeof authorization==='string'&&authorization.startsWith('Bearer ')&&authorization.length>16&&
  authorization.length<=4096&&!/[\r\n]/.test(authorization),'unauthorized');
 check(typeof fetcher==='function'&&typeof wait==='function'&&typeof onGroqRate==='function'&&
  typeof rateHeaders==='function','invalid_request');
 check(!signal?.aborted,'canceled');
 const expected=buildGroqStructuredTaskPayload(request);
 check(JSON.stringify(payload)===JSON.stringify(expected),'invalid_request');
 const pending=Promise.resolve().then(()=>fetcher('https://api.groq.com/openai/v1/chat/completions',{
  method:'POST',redirect:'manual',signal,headers:{Authorization:authorization,'Content-Type':'application/json'},
  body:JSON.stringify(payload)
 }));
 pending.then(r=>{if(signal?.aborted)void r.body?.cancel().catch(()=>{});},()=>{});
 let response;
 try{response=await wait(pending);}
 catch(e){
  if(signal?.aborted)fail('canceled');
  if(e instanceof ProtocolError)throw e;
  fail('upstream_transport_unknown');
 }
 check(response&&Number.isInteger(response.status)&&response.headers,'invalid_response');
 if(response.status>=300&&response.status<400){void response.body?.cancel?.().catch?.(()=>{});fail('upstream_redirect_blocked');}
 let rate;
 try{rate=rateHeaders(response.headers,response.status);}
 catch{void response.body?.cancel?.().catch?.(()=>{});fail('upstream_transport_unknown');}
 if(rate&&Object.keys(rate).length){
  try{await onGroqRate(rate);}
  catch{void response.body?.cancel?.().catch?.(()=>{});fail('upstream_transport_unknown');}
 }
 if(!response.ok){void response.body?.cancel?.().catch?.(()=>{});fail(classifyHttp(response.status));}
 // The supplied wait callback must bound fetch and every response-body read to
 // the caller's existing task/lease deadline. Timeout leaves remote state unknown.
 return readGroqStructuredResponse(response,request,{maxBytes,signal,wait});
}
