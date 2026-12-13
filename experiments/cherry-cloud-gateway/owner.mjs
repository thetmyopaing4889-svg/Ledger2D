// Static owner-only control UI: no embedded credentials, external dependencies,
// local/session storage, cookies, analytics, or inference calls.
const html = '<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Cherry AI • Device pairing</title><style>body{max-width:42rem;margin:2rem auto;padding:1rem;font:16px system-ui;color:#222}input,select,button{font:inherit;padding:.65rem;max-width:100%;box-sizing:border-box}input,select{width:100%;margin:.4rem 0 1rem}button{margin:.4rem .4rem .4rem 0}pre{white-space:pre-wrap;overflow-wrap:anywhere;background:#f3f3f3;padding:1rem}label{display:block}h1{color:#9d123b}#devices button{display:block;overflow-wrap:anywhere;text-align:left}</style></head><body><h1>Cherry AI • Device pairing</h1><p>Private development gateway. Synthetic test messages only. No ledger or customer data.</p><label>Owner admin secret (your existing generated secret)<input id="secret" type="password" autocomplete="off" spellcheck="false" autocapitalize="off"></label><label>Test provider<select id="mode"><option value="auto">Automatic (Cloudflare primary, Groq optional fallback)</option><option value="cloudflare">Cloudflare only</option><option value="groq">Groq only (diagnostic)</option></select></label><button id="pair">Create one-time pairing code</button><button id="list">List paired devices</button><button id="diag">Check Groq connection (no inference)</button><button id="usage">View Cloudflare quota</button><button id="groqUsage">View Groq quota</button><button id="fallbackStatus">View fallback test result</button><p id="status" role="status"></p><pre id="code" hidden></pre><button id="copy" hidden>Copy pairing code</button><div id="devices"></div><p>Pairing expires in five minutes. A new code replaces an unused code. Clear/re-pair only after revoking the old test device. For Groq mode, enable Groq consent in the Android probe.</p><script src="/owner.js"></script></body></html>';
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
async function run(fn){if(busy)return;busy=true;el("pair").disabled=true;el("list").disabled=true;el("diag").disabled=true;el("usage").disabled=true;el("groqUsage").disabled=true;el("fallbackStatus").disabled=true;
 try{status.textContent="Working…";await fn();}catch(e){status.textContent=e.message;}finally{busy=false;el("pair").disabled=false;el("list").disabled=false;el("diag").disabled=false;el("usage").disabled=false;el("groqUsage").disabled=false;el("fallbackStatus").disabled=false;}}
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
window.addEventListener("pagehide",()=>{secret.value="";clearCode();devices.replaceChildren();});
`;
const headers={"Cache-Control":"no-store","X-Content-Type-Options":"nosniff","Referrer-Policy":"no-referrer","X-Frame-Options":"DENY","Content-Security-Policy":"default-src 'none'; script-src 'self'; connect-src 'self'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'"};
export function ownerPage(request){
 const url=new URL(request.url);
 if(request.method!=="GET")return null;
 if(url.pathname==="/owner")return new Response(html,{headers:{...headers,"Content-Type":"text/html; charset=utf-8"}});
 if(url.pathname==="/owner.js")return new Response(script,{headers:{...headers,"Content-Type":"application/javascript; charset=utf-8"}});
 return null;
}
