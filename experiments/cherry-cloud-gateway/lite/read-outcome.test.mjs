import test from "node:test";
import assert from "node:assert/strict";
import {currentMatches,readGuidance} from "./read-outcome.mjs";
import {verifiedPair} from "./customer-statement.mjs";

const match=(kind,id,name)=>({action:{kind,id},result:{scope:"directory_identity",kind,status:"ok",matchCount:1,matches:[{id,name}]}});
const agent=match("agent","7","private A"),customer=match("customer","12","private C");
const pair=[agent,customer],action={agentId:"7",customerId:"12"};
const permits=steps=>verifiedPair(currentMatches(steps),action);

test("failed compound reads expire only attempted roles, a later successful read can revalidate",()=>{
 const failed={action:{steps:[{tool:"read_directory_identity",args:{kind:"customer"}},{tool:"read_working_context",args:{}}]},
  result:{scope:"compound_read",status:"unavailable"}};
 const steps=[...pair,failed];
 assert.equal(permits(steps),false);
 assert.deepEqual(currentMatches(steps),[ {result:agent.result} ]);
 assert.equal(permits([...steps,customer]),true);
 const gone={action,result:{scope:"customer_statement",status:"unavailable"}};
 assert.equal(permits([...pair,gone,customer]),false);
 assert.equal(permits([...pair,gone,...pair]),true);
 assert.equal(permits([]),false);
});

test("a blocked step never ran, a later ID observation replaces the previous name",()=>{
 const rename=match("customer","12","private D");
 const mixed={action:{steps:[{tool:"read_working_context",args:{}},{tool:"read_session_summary",args:{kind:"customer"}}]},
  result:{scope:"compound_read",status:"ok",steps:[
   {id:"ctx",status:"unavailable",result:{scope:"working_context",status:"unavailable"}},
   {id:"private_step",status:"blocked"}]}};
 const steps=[...pair,mixed,rename];
 assert.equal(permits(steps),true);
 assert.deepEqual(currentMatches(steps).map(x=>x.result.matches[0].name),["private A","private D"]);
 assert.doesNotMatch(readGuidance(steps),/private/);
});

test("empty entries, unsaved, saved 00 and conflicting draw data each have separate guidance",()=>{
 const rows=[
  {scope:"session_summary",kind:"customer",matchCount:1,summary:{entryCount:0,payout:"0"}},
  {scope:"draw_result",savedDigit:null,conflict:false},
  {scope:"draw_result",savedDigit:"00",conflict:false},
  {scope:"draw_result",savedDigit:"00",conflict:true}
 ];
 const text=readGuidance(rows.map(r=>({result:{...r,status:"ok"}})));
 assert.match(text,/session_summary=no_entries; 2 draw_result=no_saved_winner; 3 draw_result=winner_saved; 4 draw_result=conflict/);
 assert.doesNotMatch(text,/payout_zero/);
 assert.equal(readGuidance([{scope:"knowledge"},{result:{scope:"history",status:"unavailable"}}]),"");
});
