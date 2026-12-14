import assert from "node:assert/strict";

const base=(process.env.CHERRY_GATEWAY_URL??"http://127.0.0.1:8787").replace(/\/$/,"");
const admin=process.env.CHERRY_TEST_ADMIN_SECRET??"";
assert.match(admin,/^[0-9a-f]{64}$/,"test-only admin secret must be 32 bytes in hex");

async function post(path,body,token){
  return fetch(base+path,{method:"POST",headers:{
    "Content-Type":"application/json",
    ...(token?{Authorization:"Bearer "+token}:{})
  },body:JSON.stringify(body)});
}
const bad=await post("/v1/pairing",{secondaryAllowed:true},"0".repeat(64));
assert.equal(bad.status,401,"wrong owner credential must be rejected");

const ownerPage=await fetch(base+"/owner");
assert.equal(ownerPage.status,200,"owner page remains available on the private dev endpoint");
const ownerHtml=await ownerPage.text();
assert.equal(ownerHtml.includes("Review six-cell matched quality test"),false,"six-cell control stays hidden while its feature flag is off");
assert.equal(ownerHtml.includes("Run C1d synthetic pilot"),false,"legacy 30-cell control is never the default");
const legacyStudy=await post("/v1/c1d-eval",{suite:"synthetic-paired-pilot-v1"},admin);
assert.equal(legacyStudy.status,503,"legacy 30-cell runner remains disabled");
const qualityStudy=await post("/v1/c1d-quality-eval",{
  suite:"synthetic-quality-long-v2",confirmation:"CONFIRM_SIX_MATCHED_QUALITY_TRIALS"
},admin);
assert.equal(qualityStudy.status,503,"six-cell runner remains disabled until separate owner-approved activation");

const created=await post("/v1/pairing",{secondaryAllowed:true},admin);
assert.equal(created.status,200,"owner can create one-time pairing");
const pairBody=await created.json();
assert.match(pairBody.pairing,/^[0-9a-f]{64}$/,"pairing token is high entropy hex");

const enrolled=await post("/v1/enroll",{pairing:pairBody.pairing});
assert.equal(enrolled.status,200,"one-time pairing enrolls a device");
const device=await enrolled.json();
assert.match(device.deviceId,/^[0-9a-f]{64}$/);
assert.match(device.credential,/^[0-9a-f]{64}$/);

const replay=await post("/v1/enroll",{pairing:pairBody.pairing});
assert.equal(replay.status,401,"pairing token cannot be reused");

const autoEnabled=process.env.CHERRY_TEST_AUTO_ENABLED==="true";
async function v2(body){
 return fetch(base+"/v1/chat",{method:"POST",headers:{"Content-Type":"application/json",
  Authorization:"Bearer "+device.credential,"X-Cherry-Device":device.deviceId},body:JSON.stringify({
  request:body,consent:{version:1,cloudflare:true,groq:false,scope:"synthetic-development-only"}
 })});
}
const autoRequest={version:2,requestId:"runtime_auto_000001",taskId:"runtime_auto_task_01",
 messages:[{role:"user",content:"synthetic local test"}]};
const invalidAuto=await v2({...autoRequest,maxTokens:512});
assert.equal(invalidAuto.status,autoEnabled?400:503,"Auto is enabled only in the candidate and rejects client caps");
const revoked=await post("/v1/revoke",{deviceId:device.deviceId},admin);
assert.equal(revoked.status,200,"owner can revoke enrolled device");
assert.deepEqual(await revoked.json(),{revoked:true});

const chat=await fetch(base+"/v1/chat",{method:"POST",headers:{
  "Content-Type":"application/json",
  Authorization:"Bearer "+device.credential,
  "X-Cherry-Device":device.deviceId
},body:JSON.stringify({
  request:{version:1,requestId:"runtime_test_000001",taskId:"runtime_task_00001",
    messages:[{role:"user",content:"synthetic local runtime test"}],maxTokens:64,effort:"simple"},
  consent:{version:1,cloudflare:true,groq:false,scope:"synthetic-development-only"}
})});
assert.equal(chat.status,401,"revoked device cannot reach provider dispatch");
const revokedAuto=await v2(autoRequest);
assert.equal(revokedAuto.status,autoEnabled?401:503,"revoked device cannot use Auto");
console.log("Workers local runtime + SQLite DO smoke: assertions passed; no AI provider request made.");
