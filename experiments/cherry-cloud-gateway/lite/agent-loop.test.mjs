import test from "node:test";
import assert from "node:assert/strict";
import {registry,catalogue,parseAction,canAdd,sealAgentGrant,openAgentGrant,remainingHistory,validateAgentResult} from "./agent-loop.mjs";
const secret="b".repeat(64),digest="test-bound-digest";
const continuity={active:"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",historyBytes:1800};
const entry=(id,scope,name,action)=>({scope,action,call:{id,type:"function",function:{name,arguments:JSON.stringify(action)}}});
const first=entry("first","agents","read_directory_count",{scope:"agents"});
const pending=entry("second","customers","read_directory_count",{scope:"customers"});
const state=()=>({digest,startedAt:Date.now(),provider:"groq",switched:false,steps:[{...first,result:{scope:"agents",status:"ok",agents:123}}],pending});
test("registry lists only implemented approved tools and gates archive access",()=>{
 assert.equal(registry().length,8);
 assert.equal(registry(false).length,7);
 assert.ok(!catalogue(false).some(t=>t.name==="search_chat_history"));
 assert.equal(parseAction("write_ledger",{}),null);
 assert.equal(parseAction("list_cherry_tools",{arbitrary:true}),null);
 assert.equal(parseAction("read_directory_count",{scope:"all"}),null);
 assert.deepEqual(parseAction("read_working_context",{}),{scope:"working_context"});
});
test("v7 grant encrypts prior data, binds digest, secret, pending action and preserves provider state",async()=>{
 const saved=state();
 const grant=await sealAgentGrant(secret,saved);
 const cipher=Buffer.from(grant.split(".")[1],"base64url");
 assert.ok(!cipher.toString().includes('"agents":123'));
 const restored=await openAgentGrant(secret,grant,digest,continuity);
 assert.deepEqual(restored.steps,saved.steps);assert.deepEqual(restored.pending,pending);
 assert.equal(restored.provider,"groq");
 assert.equal(await openAgentGrant("a".repeat(64),grant,digest,continuity),null);
 assert.equal(await openAgentGrant(secret,grant,"other",continuity),null);
 assert.equal(await openAgentGrant(secret,grant.slice(0,-6)+"!!!!!!",digest,continuity),null);
});
test("v7 rejects expired state, duplicate steps and malformed previous receipts",async()=>{
 await assert.rejects(()=>sealAgentGrant(secret,{...state(),startedAt:Date.now()-601000}));
 await assert.rejects(()=>sealAgentGrant(secret,{...state(),pending:first}));
 const malformed=state();malformed.steps[0].result.agents=-1;
 assert.equal(await openAgentGrant(secret,await sealAgentGrant(secret,malformed),digest,continuity),null);
 assert.equal(canAdd([first],entry("different","agents","read_directory_count",{scope:"agents"})),false);
});
test("v7 history allowance is shared; invalid action/result cannot masquerade as other scope",()=>{
 const h=entry("hist","history","search_chat_history",{query:"prior"});
 const result={scope:"history",status:"ok",hits:[]};
 const prior=[{...h,result}];
 assert.equal(remainingHistory(continuity,prior),1800-Buffer.byteLength(JSON.stringify(result)));
 assert.equal(validateAgentResult({scope:"customers",status:"ok",customers:1},first,continuity,[]),null);
 assert.equal(validateAgentResult(result,h,{...continuity,historyBytes:1},[]),null);
});
