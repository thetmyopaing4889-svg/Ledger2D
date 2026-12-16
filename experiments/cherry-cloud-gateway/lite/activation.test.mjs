import test from "node:test";
import assert from "node:assert/strict";
import worker,{CherryGatewayState} from "../gateway.lite-dev.mjs";
import {activate,consumeActivation,ACTIVATION_PATH,ACTIVATION_INTERNAL} from "./activation.mjs";
const grant="a".repeat(64),credential="b".repeat(64),now=1797436800000;
const digest=async x=>Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(x))),b=>b.toString(16).padStart(2,"0")).join("");
const env=async(expires=now+600000)=>({
 DEV_GATEWAY_ENABLED:"true",FREE_ACCOUNTS_CONFIRMED:"true",CHERRY_LITE_ENABLED:"true",
 CHERRY_APP_SECRET:credential,CHERRY_ACTIVATION_GRANT:(await digest(grant))+":"+expires
});
const req=(g=grant,path=ACTIVATION_PATH)=>new Request("https://example.test"+path,{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({grant:g})});
const storage=()=>{const data=new Map();return {data,kv:{get:k=>data.get(k),put:(k,v)=>data.set(k,v)},transactionSync:fn=>fn()};};
test("only valid grant reaches isolated state; concurrent exchange yields credential at most once",async()=>{
 const e=await env(),s=storage();let forwarded=0;
 const forward=r=>{forwarded++;return consumeActivation(r,e,s,()=>now);};
 const invalid=await activate(req("c".repeat(64)),e,forward,()=>now);
 assert.equal(invalid.status,401);assert.equal(forwarded,0);assert.ok(!(await invalid.text()).includes(credential));
 const replies=await Promise.all([activate(req(),e,forward,()=>now),activate(req(),e,forward,()=>now)]);
 assert.deepEqual(replies.map(r=>r.status).sort(),[200,409]);
 for(const r of replies){assert.equal(r.headers.get("Cache-Control"),"no-store");
  const b=await r.json();if(r.status===200)assert.equal(b.credential,credential);else assert.deepEqual(b,{error:"activation_used"});}
 assert.equal(s.data.size,1);assert.ok(!JSON.stringify([...s.data]).includes(grant));assert.ok(!JSON.stringify([...s.data]).includes(credential));
});
test("missing or expired grant, disabled account, invalid body and storage failure fail closed",async()=>{
 const e=await env(),no=()=>{throw Error("must not reach state")};
 for(const flag of ["DEV_GATEWAY_ENABLED","FREE_ACCOUNTS_CONFIRMED","CHERRY_LITE_ENABLED"]){
  const r=await activate(req(),{...e,[flag]:"false"},no,()=>now);assert.equal(r.status,503);
 }
 assert.equal((await activate(req(),{...e,CHERRY_ACTIVATION_GRANT:""},no,()=>now)).status,503);
 assert.equal((await activate(req(),await env(now-1),no,()=>now)).status,410);
 assert.equal((await activate(req(),await env(now+86400001),no,()=>now)).status,503);
 assert.equal((await activate(req("a".repeat(1000)),e,no,()=>now)).status,400);
 const failure=await consumeActivation(req(grant,ACTIVATION_INTERNAL),e,{transactionSync(){throw Error("failed");}},()=>now);
 assert.equal(failure.status,503);assert.ok(!(await failure.text()).includes(credential));
});
test("state revalidates grant and expiration even after forwarding",async()=>{
 const e=await env(),s=storage();
 assert.equal((await consumeActivation(req("c".repeat(64),ACTIVATION_INTERNAL),e,s,()=>now)).status,401);
 assert.equal((await consumeActivation(req(grant,ACTIVATION_INTERNAL),e,s,()=>now+600001)).status,410);
 assert.equal(s.data.size,0);
});
test("outer gateway does not expose internal state path or change legacy auth",async()=>{
 const e=await env(Date.now()+600000);let forwards=0;
 e.GATEWAY_STATE={idFromName:()=>{forwards++;throw Error("must not touch previous account")}};
 assert.equal((await worker.fetch(req(grant,ACTIVATION_INTERNAL),e)).status,404);
 assert.equal((await worker.fetch(req("c".repeat(64)),e)).status,401);
 const unauthorized=await worker.fetch(new Request("https://example.test/v1/lite/status"),e);
 assert.equal(unauthorized.status,401);
 assert.equal(forwards,0);
});
