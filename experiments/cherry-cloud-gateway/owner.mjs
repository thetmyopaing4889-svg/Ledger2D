// Static owner-only control UI: no embedded credentials, external dependencies,
// local/session storage, cookies, analytics, or inference calls.
const html = '<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Cherry AI • Device pairing</title><style>body{max-width:42rem;margin:2rem auto;padding:1rem;font:16px system-ui;color:#222}input,select,button{font:inherit;padding:.65rem;max-width:100%;box-sizing:border-box}input,select{width:100%;margin:.4rem 0 1rem}button{margin:.4rem .4rem .4rem 0}.confirm-panel{border:1px solid #c8a0ad;border-radius:12px;padding:1rem;margin:.75rem 0;background:#fff7fa}pre{white-space:pre-wrap;overflow-wrap:anywhere;background:#f3f3f3;padding:1rem}label{display:block}h1{color:#9d123b}#devices button{display:block;overflow-wrap:anywhere;text-align:left}</style></head><body><h1>Cherry AI • Device pairing</h1><p>Private development gateway. Synthetic test messages only. No ledger or customer data.</p><label>Owner admin secret (your existing generated secret)<input id="secret" type="password" autocomplete="off" spellcheck="false" autocapitalize="off"></label><label>Test provider<select id="mode"><option value="auto">Automatic (Cloudflare primary, Groq optional fallback)</option><option value="cloudflare">Cloudflare only</option><option value="groq">Groq only (diagnostic)</option></select></label><button id="pair">Create one-time pairing code</button><button id="list">List paired devices</button><button id="diag">Check Groq connection (no inference)</button><button id="usage">View Cloudflare quota</button><button id="groqUsage">View Groq quota</button><button id="fallbackStatus">View fallback test result</button>__C1D_CONTROLS__<p id="status" role="status"></p><pre id="code" hidden></pre><button id="copy" hidden>Copy pairing code</button><div id="devices"></div><p>Pairing expires in five minutes. A new code replaces an unused code. Clear/re-pair only after revoking the old test device. For Groq mode, enable Groq consent in the Android probe.</p><script src="/owner.js"></script></body></html>';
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
async function run(fn){if(busy)return;busy=true;el("pair").disabled=true;el("list").disabled=true;el("diag").disabled=true;el("usage").disabled=true;el("groqUsage").disabled=true;el("fallbackStatus").disabled=true;if(el("c1d"))el("c1d").disabled=true;
 try{status.textContent="Working…";await fn();}catch(e){status.textContent=e.message;}finally{busy=false;el("pair").disabled=false;el("list").disabled=false;el("diag").disabled=false;el("usage").disabled=false;el("groqUsage").disabled=false;el("fallbackStatus").disabled=false;if(el("c1d"))el("c1d").disabled=false;}}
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

const c1d=el("c1d"),c1dConfirm=el("c1d-confirm"),c1dResume=el("c1d-resume"),c1dPlan=el("c1d-plan"),c1dStart=el("c1d-start"),c1dCancel=el("c1d-cancel"),c1dStop=el("c1d-stop"),c1dResults=el("c1d-results"),c1dCopy=el("c1d-copy");
let c1dAbort=null,c1dReport="",c1dNext=0;
function readC1dCursor(){const raw=c1dResume.value;const n=Number(raw);return /^(0|[1-9][0-9]?)$/.test(raw)&&Number.isSafeInteger(n)&&n>=0&&n<30?n:null;}
function updateC1dPlan(){const n=readC1dCursor();c1dStart.disabled=n===null;c1dPlan.textContent=n===null?"Enter a whole number 0–29.":(30-n)+" attempts from trial "+(n+1)+"/30. "+(n?"Earlier recorded trials, including confirmed length-limited answers, are skipped using your saved report.":"Fresh full pilot.");c1dStart.textContent=n===null?"Confirm and start":"Confirm and start "+(30-n)+" attempts";}

function acceptC1dLine(line){
 if(!line)return;
 let item;try{item=JSON.parse(line);}catch{status.textContent="Invalid C1d result stream.";return;}
 c1dReport+=JSON.stringify(item)+"\\n";
 c1dResults.textContent=c1dReport;
 if(item.type==="progress")status.textContent="C1d trial "+(Number.isInteger(item.ordinal)?item.ordinal+1:"?")+"/30 — "+item.provider+" / "+item.caseId+" / "+item.condition;
 else if(item.type==="trial"){if(item.recorded===true&&item.ordinal===c1dNext)c1dNext++;status.textContent="C1d "+item.provider+" "+item.caseId+" / "+item.condition+": "+item.status+(item.code?" ("+item.code+")":"")+(item.timeoutPhase?" ["+item.timeoutPhase+"]":"");}
 else if(item.type==="start")status.textContent="C1d started: "+(item.plannedTrials??item.totalTrials)+" synthetic provider attempts.";
 else if(item.type==="complete")status.textContent="C1d batch finished: "+item.summary.recordedTrials+"/"+item.summary.plannedTrials+" recorded; "+item.summary.completedTrials+" complete, "+item.summary.lengthLimitedTrials+" length-limited. Copy report.";
 else if(item.type==="error")status.textContent="C1d stopped safely: "+item.code+". Copy partial report. Next resume value: "+c1dNext+" (count consecutive recorded trials, not just complete answers).";
}
if(c1d){
 status.textContent="Owner controls ready. No model calls have been made.";
 c1d.onclick=()=>{
  if(busy||c1dAbort)return;
  c1dConfirm.hidden=false;updateC1dPlan();
  status.textContent="Review the selected synthetic pilot, then choose Confirm and start. No provider calls have been made by opening this panel.";
 };
}
if(c1dResume)c1dResume.oninput=updateC1dPlan;
if(c1dCancel)c1dCancel.onclick=()=>{
 if(busy||c1dAbort)return;
 c1dConfirm.hidden=true;
 status.textContent="C1d cancelled. No provider calls were made.";
};
if(c1dStart)c1dStart.onclick=async()=>{
 if(busy||c1dAbort||c1dConfirm.hidden)return;
 const resumeFrom=readC1dCursor();
 if(resumeFrom===null){updateC1dPlan();return;}
 const key=secret.value;
 if(!key){status.textContent="Enter your owner admin secret first.";return;}
 if(!/^[\x21-\x7e]{16,256}$/.test(key)){status.textContent="Owner secret format is invalid.";return;}
 secret.value="";
 c1dConfirm.hidden=true;
 busy=true;for(const id of ["pair","list","diag","usage","groqUsage","fallbackStatus"])el(id).disabled=true;
 c1dAbort=new AbortController();c1d.disabled=true;c1dStart.disabled=true;c1dCancel.disabled=true;c1dStop.hidden=false;c1dResults.hidden=false;c1dCopy.hidden=true;c1dNext=resumeFrom;if(resumeFrom===0)c1dReport="";
 c1dResults.textContent=c1dReport||"Starting C1d synthetic pilot…";
 status.textContent="Starting "+(30-resumeFrom)+" attempts…";
 try{
  const r=await fetch("/v1/c1d-eval",{method:"POST",credentials:"omit",cache:"no-store",redirect:"error",signal:c1dAbort.signal,
   headers:{"Content-Type":"application/json",Authorization:"Bearer "+key},
   body:JSON.stringify({suite:"synthetic-paired-pilot-v1",resumeFrom})});
  if(!r.ok){let code="request_rejected";try{code=(await r.json()).error??code;}catch{}throw new Error("C1d request rejected: "+code);}
  if(!r.body)throw new Error("C1d result stream unavailable.");
  const reader=r.body.getReader(),decoder=new TextDecoder();let buffer="";
  while(true){
   const part=await reader.read();if(part.done)break;
   buffer+=decoder.decode(part.value,{stream:true});
   const lines=buffer.split("\\n");buffer=lines.pop();
   for(const line of lines)acceptC1dLine(line);
  }
  buffer+=decoder.decode();if(buffer.trim())acceptC1dLine(buffer);
  c1dCopy.hidden=!c1dReport;
 }catch(e){
  if(e.name==="AbortError")status.textContent="C1d stopped by owner. Completed trial results remain on this page.";
  else status.textContent=e.message;
 }finally{
  c1dAbort=null;busy=false;for(const id of ["pair","list","diag","usage","groqUsage","fallbackStatus"])el(id).disabled=false;c1d.disabled=false;c1dStart.disabled=false;c1dCancel.disabled=false;c1dConfirm.hidden=true;c1dStop.hidden=true;c1dCopy.hidden=!c1dReport;
 }
};
if(c1dStop)c1dStop.onclick=()=>c1dAbort?.abort();
if(c1dCopy)c1dCopy.onclick=async()=>{try{await navigator.clipboard.writeText(c1dReport);status.textContent="C1d report copied.";}catch{status.textContent="Clipboard unavailable; select the report text manually."; }};
window.addEventListener("pagehide",()=>{secret.value="";clearCode();devices.replaceChildren();c1dAbort?.abort();c1dReport="";if(c1dResults)c1dResults.textContent="";});

`;
const headers={"Cache-Control":"no-store","X-Content-Type-Options":"nosniff","Referrer-Policy":"no-referrer","X-Frame-Options":"DENY","Content-Security-Policy":"default-src 'none'; script-src 'self'; connect-src 'self'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'"};
export function ownerPage(request,{c1dEnabled=false}={}){
 const url=new URL(request.url);
 if(request.method!=="GET")return null;
 if(url.pathname==="/owner")return new Response(html.replace("__C1D_CONTROLS__",c1dEnabled?"<div id=\"c1d-controls\"><button id=\"c1d\" type=\"button\">Run C1d synthetic pilot (30 attempts)</button><section id=\"c1d-confirm\" class=\"confirm-panel\" hidden role=\"group\" aria-label=\"Confirm synthetic pilot\"><p>Fixed suite: 5 cases, 3 conditions, 2 providers. No private or ledger data is sent. Quota is used only after confirmation.</p><label>Earlier consecutive recorded trials (complete or confirmed length-limited; 0 = fresh)<input id=\"c1d-resume\" type=\"number\" min=\"0\" max=\"29\" step=\"1\" value=\"0\" inputmode=\"numeric\"></label><p id=\"c1d-plan\" role=\"status\"></p><button id=\"c1d-start\" type=\"button\">Confirm and start 30 attempts</button><button id=\"c1d-cancel\" type=\"button\">Cancel</button></section><button id=\"c1d-stop\" type=\"button\" hidden>Stop C1d</button><button id=\"c1d-copy\" type=\"button\" hidden>Copy C1d report</button><pre id=\"c1d-results\" hidden></pre></div>":""),{headers:{...headers,"Content-Type":"text/html; charset=utf-8"}});
 if(url.pathname==="/owner.js")return new Response(script,{headers:{...headers,"Content-Type":"application/javascript; charset=utf-8"}});
 return null;
}
