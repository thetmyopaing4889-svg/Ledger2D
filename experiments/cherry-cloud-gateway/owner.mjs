// Static owner-only control UI: no embedded credentials, external dependencies,
// local/session storage, cookies, analytics, or inference calls.
const html = '<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Cherry AI • Device pairing</title><style>body{max-width:42rem;margin:2rem auto;padding:1rem;font:16px system-ui;color:#222}input,select,button{font:inherit;padding:.65rem;max-width:100%;box-sizing:border-box}input,select{width:100%;margin:.4rem 0 1rem}button{margin:.4rem .4rem .4rem 0}.confirm-panel{border:1px solid #c8a0ad;border-radius:12px;padding:1rem;margin:.75rem 0;background:#fff7fa}pre{white-space:pre-wrap;overflow-wrap:anywhere;background:#f3f3f3;padding:1rem}label{display:block}h1{color:#9d123b} #devices button{display:block;overflow-wrap:anywhere;text-align:left}#c1d-quality-ack{width:auto;margin:.2rem .5rem .2rem 0;vertical-align:middle}</style></head><body><h1>Cherry AI • Device pairing</h1><p>Private development gateway. Synthetic test messages only. No ledger or customer data.</p><label>Owner admin secret (your existing generated secret)<input id="secret" type="password" autocomplete="off" spellcheck="false" autocapitalize="off"></label><label>Test provider<select id="mode"><option value="auto">Automatic (current dev diagnostic route)</option><option value="cloudflare">Cloudflare only</option><option value="groq">Groq only (diagnostic)</option></select></label><button id="pair">Create one-time pairing code</button><button id="list">List paired devices</button><button id="diag">Check Groq connection (no inference)</button><button id="usage">View Cloudflare quota</button><button id="groqUsage">View Groq quota</button><button id="fallbackStatus">View fallback test result</button>__C1D_CONTROLS__<p id="status" role="status"></p><pre id="code" hidden></pre><button id="copy" hidden>Copy pairing code</button><div id="devices"></div><p>Pairing expires in five minutes. A new code replaces an unused code. Clear/re-pair only after revoking the old test device. For Groq mode, enable Groq consent in the Android probe.</p><script src="/owner.js"></script></body></html>';
const script = `"use strict";
const el=id=>document.getElementById(id);
const status=el("status"),code=el("code"),copy=el("copy"),devices=el("devices"),secret=el("secret");
let expiry=0,timer;
function clearCode(){code.textContent="";code.hidden=true;copy.hidden=true;expiry=0;clearTimeout(timer);}
async function call(path,body){
 const key=secret.value;
 if(!key)throw new Error("Enter your owner admin secret.");
 if(!/^[\\x21-\\x7e]{16,256}$/.test(key))throw new Error("Use the exact generated secret (16–256 printable ASCII characters, no spaces). Check for accidental spaces.");
 secret.value="";
 const r=await fetch(path,{method:"POST",credentials:"omit",cache:"no-store",redirect:"error",headers:{"Content-Type":"application/json",Authorization:"Bearer "+key},body:JSON.stringify(body)});
 if(r.status===401)throw new Error("Owner secret did not match or is not configured correctly. Re-enter the exact Cloudflare OWNER_ADMIN_SECRET.");
 if(!r.ok)throw new Error("Request rejected (HTTP "+r.status+").");
 return r.json();
}
let busy=false;
async function run(fn){if(busy)return;busy=true;el("pair").disabled=true;el("list").disabled=true;el("diag").disabled=true;el("usage").disabled=true;el("groqUsage").disabled=true;el("fallbackStatus").disabled=true;if(el("c1d-quality"))el("c1d-quality").disabled=true;
 try{status.textContent="Working…";await fn();}catch(e){status.textContent=e.message;}finally{busy=false;el("pair").disabled=false;el("list").disabled=false;el("diag").disabled=false;el("usage").disabled=false;el("groqUsage").disabled=false;el("fallbackStatus").disabled=false;if(el("c1d-quality"))el("c1d-quality").disabled=false;}}
el("pair").onclick=()=>run(async()=>{
 clearCode();devices.replaceChildren();
 const mode=el("mode").value;
 const r=await call("/v1/pairing",{secondaryAllowed:mode!=="cloudflare",diagnosticProvider:mode});
 if(!/^[0-9a-f]{64}$/.test(r.pairing))throw new Error("Invalid pairing response.");
 code.textContent=r.pairing;code.hidden=false;copy.hidden=false;expiry=Date.now()+300000;
 timer=setTimeout(clearCode,300000);status.textContent="Copy into Android probe. One use, five minutes.";
});
copy.onclick=async()=>{if(Date.now()>=expiry){clearCode();return;}try{await navigator.clipboard.writeText(code.textContent);status.textContent="Copied. Paste into probe now.";}catch{status.textContent="Select and copy the code manually.";}};
el("usage").onclick=()=>run(async()=>{
 clearCode();devices.replaceChildren();const r=await call("/v1/cloudflare-usage",{});
 status.textContent="Cloudflare quota: "+(r.analyticsConfigured?"analytics configured":"analytics token not configured")+
  "; source "+r.source+"; account observed "+(r.observedNeurons===null?"unavailable":r.observedNeurons.toFixed(2))+
  "; conservative estimate "+r.routingEstimate+" / "+r.safetyLimit+"; free cap "+r.freeLimit+
  "; observed "+(r.observedAt===null?"not yet":new Date(r.observedAt).toISOString())+
  "; analytics read "+r.analyticsReadStatus+" at "+(r.analyticsReadAt===null?"not yet":new Date(r.analyticsReadAt).toISOString())+
  "; reset "+new Date(r.resetAt).toISOString();
});
el("groqUsage").onclick=()=>run(async()=>{
 clearCode();devices.replaceChildren();const r=await call("/v1/groq-usage",{});
 const fmt=x=>x?x.remaining+" / "+x.limit+" ("+(x.expired?"expired snapshot; not current":"last observed; not live")+"; observed "+new Date(x.observedAt).toISOString()+", reset "+new Date(x.resetAt).toISOString()+")":"no valid snapshot";
 const hs=r.headerStatus;
 const headerNote=hs?"; latest response headers: TPM "+hs.minuteTokens+", RPD "+hs.dayRequests+" at "+new Date(hs.observedAt).toISOString():"; latest response header status not recorded";
 status.textContent="Groq quota: local rolling 24h "+r.dayReservedTokens+" / "+r.daySafetyLimit+
 " tokens; local minute "+r.minuteReservedTokens+" / "+r.minuteSafetyLimit+
 "; provider minute token allowance "+fmt(r.providerMinuteTokens)+
 "; provider daily request allowance "+fmt(r.providerDayRequests)+
 "; retry after "+(r.retryAt?new Date(r.retryAt).toISOString():"none")+
 headerNote+"; account daily tokens not reported by headers.";
});
el("diag").onclick=()=>run(async()=>{
 clearCode();devices.replaceChildren();const r=await call("/v1/diagnose-groq",{});
 status.textContent="Groq diagnostic: "+r.status+(Number.isInteger(r.httpStatus)?" (HTTP "+r.httpStatus+")":"")+(r.redirectTarget?" / "+r.redirectTarget:"");
});
el("fallbackStatus").onclick=()=>run(async()=>{
 clearCode();devices.replaceChildren();const r=await call("/v1/fallback-test",{});
 status.textContent="Fallback diagnostic (simulated Cloudflare pre-dispatch failure): "+r.state+
 (r.at?"; at "+new Date(r.at).toISOString():"");
});
el("list").onclick=()=>run(async()=>{
 clearCode();devices.replaceChildren();const r=await call("/v1/devices",{});
 for(const d of r.devices){
  const b=document.createElement("button");b.type="button";b.textContent="Revoke "+d.diagnosticProvider+" device "+d.deviceId.slice(0,12)+"…";
  b.onclick=()=>run(async()=>{if(!confirm("Revoke this test device?"))return;await call("/v1/revoke",{deviceId:d.deviceId});b.remove();status.textContent="Revoked.";});devices.append(b);
  if(d.diagnosticProvider==="auto"&&d.secondaryAllowed){
   const arm=document.createElement("button");arm.type="button";arm.textContent="Arm one fallback test for "+d.deviceId.slice(0,12)+"…";
   arm.onclick=()=>run(async()=>{if(!confirm("Arm one synthetic fallback test? Cloudflare failure will be simulated; Groq will be real."))return;
    const result=await call("/v1/fallback-test",{deviceId:d.deviceId});
    status.textContent="Armed until "+new Date(result.expires).toISOString()+". In the paired Android probe enable Groq consent and send exactly: 1250 + 3750 = ? Answer only the number.";
   });devices.append(arm);
  }
 }
 status.textContent=r.devices.length+" paired device(s). Re-enter owner secret before revoking.";
});

const c1dQuality=el("c1d-quality"),qualityConfirm=el("c1d-quality-confirm"),qualityAck=el("c1d-quality-ack"),qualityStart=el("c1d-quality-start"),qualityCancel=el("c1d-quality-cancel"),qualityStop=el("c1d-quality-stop"),qualityResults=el("c1d-quality-results"),qualityCopy=el("c1d-quality-copy");
let qualityAbort=null,qualityReport="",qualityTerminal=false;
function recordClientInterruption(code){
 qualityReport+=JSON.stringify({type:"client_interruption",code,serverOutcome:"unknown"})+"\\n";
 qualityResults.textContent=qualityReport;
}
function updateQualityAck(){if(qualityStart)qualityStart.disabled=!qualityAck.checked;}
function acceptQualityLine(line){
 if(!line)return;
 let item;try{item=JSON.parse(line);}catch{throw new Error("Invalid six-cell result stream.");}
 if(!item||typeof item!=="object"||typeof item.type!=="string"||qualityTerminal)throw new Error("Invalid six-cell event sequence.");
 qualityReport+=JSON.stringify(item)+"\\n";
 qualityResults.textContent=qualityReport;
 if(item.type==="start")status.textContent="Six-cell study started: shared completion ceiling "+item.commonCap+" tokens; up to six attempts, no retry or fallback.";
 else if(item.type==="capacity_wait")status.textContent="Trial "+(item.ordinal+1)+"/6 — waiting for Groq free capacity ("+Math.ceil(item.waitMs/1000)+"s); no model call for this trial yet.";
 else if(item.type==="progress")status.textContent="Trial "+(Number.isInteger(item.ordinal)?item.ordinal+1:"?")+"/6 — "+item.provider+" / "+item.caseId+" / "+item.condition;
 else if(item.type==="trial")status.textContent=item.provider+" / "+item.condition+": "+item.status+(item.code?" ("+item.code+")":"")+(item.timeoutPhase?" ["+item.timeoutPhase+"]":"");
 else if(item.type==="complete"){qualityTerminal=true;status.textContent="Study finished: "+item.summary.completedTrials+"/6 complete; "+item.summary.lengthLimitedTrials+" length-limited. Copy the report for review.";}
 else if(item.type==="error"){qualityTerminal=true;status.textContent="Study stopped: "+item.code+". No automatic retry. Copy the partial report.";}
}
if(c1dQuality){
 status.textContent="Owner controls ready. No model calls have been made.";
 c1dQuality.onclick=()=>{
  if(busy||qualityAbort)return;
  qualityAck.checked=false;updateQualityAck();qualityConfirm.hidden=false;
  status.textContent="Review the six fixed trials and quota notice. Opening this panel makes no provider calls.";
 };
}
if(qualityAck)qualityAck.onchange=updateQualityAck;
if(qualityCancel)qualityCancel.onclick=()=>{
 if(busy||qualityAbort)return;
 qualityConfirm.hidden=true;qualityAck.checked=false;updateQualityAck();
 status.textContent="Six-cell study cancelled. No provider calls were made.";
};
if(qualityStart)qualityStart.onclick=async()=>{
 if(busy||qualityAbort||qualityConfirm.hidden)return;
 if(!qualityAck.checked){status.textContent="Acknowledge the possible use of up to six free quota attempts first.";return;}
 const key=secret.value;
 if(!key){status.textContent="Enter your owner admin secret first.";return;}
 if(!/^[\x21-\x7e]{16,256}$/.test(key)){status.textContent="Owner secret format is invalid.";return;}
 secret.value="";
 qualityConfirm.hidden=true;busy=true;
 for(const id of ["pair","list","diag","usage","groqUsage","fallbackStatus"])el(id).disabled=true;
 qualityAbort=new AbortController();c1dQuality.disabled=true;qualityStart.disabled=true;qualityCancel.disabled=true;
 qualityStop.hidden=false;qualityResults.hidden=false;qualityCopy.hidden=true;qualityReport="";qualityTerminal=false;
 qualityResults.textContent="Starting six-cell matched quality test…";
 status.textContent="Starting the fixed six-cell study…";
 let acceptedStream=false;
 try{
  const r=await fetch("/v1/c1d-quality-eval",{method:"POST",credentials:"omit",cache:"no-store",redirect:"error",signal:qualityAbort.signal,
   headers:{"Content-Type":"application/json",Authorization:"Bearer "+key},
   body:JSON.stringify({suite:"synthetic-quality-long-v2",confirmation:"CONFIRM_SIX_MATCHED_QUALITY_TRIALS"})});
  if(!r.ok){let code="request_rejected";try{code=(await r.json()).error??code;}catch{}throw new Error("Six-cell study request rejected: "+code);}
  if(!r.body)throw new Error("Six-cell result stream unavailable.");
  acceptedStream=true;
  const reader=r.body.getReader(),decoder=new TextDecoder();let buffer="";
  while(true){
   const part=await reader.read();if(part.done)break;
   buffer+=decoder.decode(part.value,{stream:true});
   const lines=buffer.split("\\n");buffer=lines.pop();
   for(const line of lines)acceptQualityLine(line);
  }
  buffer+=decoder.decode();if(buffer.trim())acceptQualityLine(buffer);
  if(!qualityTerminal){recordClientInterruption("missing_terminal");status.textContent="Study interrupted: final server result missing. Outcome unknown. Copy the partial report; do not restart.";} 
  qualityCopy.hidden=!qualityReport;
 }catch(e){
  if(acceptedStream&&!qualityTerminal){qualityAbort?.abort();recordClientInterruption(e.name==="AbortError"?"client_canceled":"stream_interrupted");status.textContent="Study interrupted: server outcome unknown. "+(e.name==="AbortError"?"Stopped by owner.":"Connection or result error.")+" Copy the partial report; do not restart.";}
  else if(e.name==="AbortError")status.textContent="Owner canceled the request; server outcome unverified.";
  else status.textContent=e.message;
 }finally{
  qualityAbort=null;busy=false;for(const id of ["pair","list","diag","usage","groqUsage","fallbackStatus"])el(id).disabled=false;
  c1dQuality.disabled=false;qualityStart.disabled=!qualityAck.checked;qualityCancel.disabled=false;qualityConfirm.hidden=true;qualityStop.hidden=true;qualityCopy.hidden=!qualityReport;
 }
};
if(qualityStop)qualityStop.onclick=()=>qualityAbort?.abort();
if(qualityCopy)qualityCopy.onclick=async()=>{try{await navigator.clipboard.writeText(qualityReport);if(!status.textContent.endsWith(" Report copied."))status.textContent+=" Report copied.";}catch{status.textContent+=" Clipboard unavailable; select the report text manually."; }};
window.addEventListener("pagehide",()=>{secret.value="";clearCode();devices.replaceChildren();qualityAbort?.abort();qualityReport="";if(qualityResults)qualityResults.textContent="";});

`;
const headers={"Cache-Control":"no-store","X-Content-Type-Options":"nosniff","Referrer-Policy":"no-referrer","X-Frame-Options":"DENY","Content-Security-Policy":"default-src 'none'; script-src 'self'; connect-src 'self'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'"};
export function ownerPage(request,{c1dQualityEnabled=false}={}){
 const url=new URL(request.url);
 if(request.method!=="GET")return null;
 if(url.pathname==="/owner")return new Response(html.replace("__C1D_CONTROLS__",c1dQualityEnabled?"<div id=\"c1d-quality-controls\"><button id=\"c1d-quality\" type=\"button\">Review six-cell matched quality test</button><section id=\"c1d-quality-confirm\" class=\"confirm-panel\" hidden role=\"group\" aria-label=\"Confirm six-cell matched quality test\"><p>Fixed synthetic case: long-01. Six matched trials: baseline, curated and automatic conditions × Cloudflare Workers AI and Groq. One shared quota-feasible completion ceiling is chosen before the first call.</p><p>Maximum six provider attempts. No automatic retry, fallback or extra model call. If preflight or a trial fails, the study stops safely. Free quota may be used. No customer or ledger data is sent.</p><label><input id=\"c1d-quality-ack\" type=\"checkbox\"> I understand and authorize up to six synthetic provider attempts using available free quota.</label><p id=\"c1d-quality-confirm-note\" role=\"status\">No provider calls have been made.</p><button id=\"c1d-quality-start\" type=\"button\" disabled>Confirm and start six trials</button><button id=\"c1d-quality-cancel\" type=\"button\">Cancel</button></section><button id=\"c1d-quality-stop\" type=\"button\" hidden>Stop study</button><button id=\"c1d-quality-copy\" type=\"button\" hidden>Copy study report</button><pre id=\"c1d-quality-results\" hidden></pre></div>":""),{headers:{...headers,"Content-Type":"text/html; charset=utf-8"}});
 if(url.pathname==="/owner.js")return new Response(script,{headers:{...headers,"Content-Type":"application/javascript; charset=utf-8"}});
 return null;
}
