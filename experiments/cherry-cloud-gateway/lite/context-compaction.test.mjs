import test from "node:test";
import assert from "node:assert/strict";
import {compactContext} from "./context-compaction.mjs";
const hit={doc:"test",lines:[1,2],review:"reviewed",text:"exact-source ".repeat(140)};
const pair=(id,name,result)=>[{role:"assistant",content:null,tool_calls:[{id,type:"function",function:{name,arguments:"{}"}}]},
 {role:"tool",tool_call_id:id,content:JSON.stringify(result)}];
const docs=(id,evidence)=>pair(id,"search_cherry",{build:2205,evidence});
const old=(id,hits)=>pair(id,"search_chat_history",{scope:"history",status:"ok",hits});
test("deduplicate only byte-identical reviewed passages, preserve first text and review metadata",()=>{
 const initial={evidence:[hit]};
 const altered={...hit,review:"provenance-only"},changed={...hit,text:hit.text+" correction"};
 const history=[...docs("a",[hit,altered,changed]),...docs("b",[altered,changed]),...pair("native","read_dashboard_detail",{scope:"dashboard_detail",status:"ok",rows:[hit]})];
 const snapshot=JSON.stringify(history);
 const c=compactContext(initial,history);
 assert.equal(c.repeated,3);assert.ok(c.savedBytes>3000);assert.equal(JSON.stringify(history),snapshot);
 const a=JSON.parse(c.history[1].content).evidence,b=JSON.parse(c.history[3].content).evidence;
 assert.deepEqual(a[0],{doc:hit.doc,lines:hit.lines,review:hit.review,sameTextAs:{source:"initial",index:0}});
 assert.deepEqual(a[1],altered);assert.deepEqual(a[2],changed);
 assert.deepEqual(b[0].sameTextAs,{source:"tool",toolCallId:"a",index:1});
 assert.deepEqual(b[1].sameTextAs,{source:"tool",toolCallId:"a",index:2});
 assert.deepEqual(c.history[5],history[5]);
 assert.ok(c.guidance.includes("native ledger results are unchanged"));
});
test("archived user and assistant excerpts, conflicts and source IDs remain distinct",()=>{
 const excerpt={chatId:"a",index:0,role:"user",text:"owner note ".repeat(60)};
 const diff=[{...excerpt,role:"assistant"},{...excerpt,chatId:"b"},{...excerpt,text:excerpt.text+"!"}];
 const history=[...old("a",[excerpt]),...old("b",[excerpt,...diff])];
 const c=compactContext(null,history);
 assert.equal(c.repeated,1);
 const found=JSON.parse(c.history[3].content).hits;
 assert.deepEqual(found[0].sameTextAs,{source:"tool",toolCallId:"a",index:0});
 assert.deepEqual(found.slice(1),diff);
 assert.deepEqual(JSON.parse(c.history[1].content).hits,[excerpt]);
});
test("no compaction if references and guidance cost more than original",()=>{
 const history=docs("a",[{...hit,text:"x"}]);
 const c=compactContext({evidence:[{...hit,text:"x"}]},history);
 assert.equal(c.repeated,0);assert.equal(c.savedBytes,0);assert.equal(c.history,history);
});
