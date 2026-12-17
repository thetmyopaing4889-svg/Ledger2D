import test from "node:test";
import assert from "node:assert/strict";
import {validStatementAction,validateStatementResult,verifiedPair} from "./customer-statement.mjs";
import {catalogue} from "./agent-loop.mjs";

const a={agentId:"1",customerId:"2",start:"2024-02-29",end:"2024-03-30",session:"MORNING"};
const empty={scope:"customer_statement",status:"ok",action:a,observedAt:1,draws:0,completed:0,pending:0,
 stake:"0",completedStake:"0",winningStake:null,payout:null,customerWinLoss:null};

test("statement requires an explicit bounded calendar period and positive decimal IDs",()=>{
 assert.ok(validStatementAction(a));
 for(const patch of [{start:"2024-02-28"},{start:"2024-03-31"},{end:"2024-03-32"},{start:"0000-01-01"},
  {customerId:"-1"},{agentId:"9223372036854775808"},{customerId:2},{customerId:"02"},{session:null},{session:"ALL"},{name:"x"}])
  assert.ok(!validStatementAction({...a,...patch}));
 const args=[true,true,true,true,true,true];
 assert.ok(!catalogue(...args).find(t=>t.name==="read_customer_statement"));
 assert.equal(catalogue(...args,true).find(t=>t.name==="read_customer_statement").access,"native_read");
});

test("statement totals preserve missing, confirmed zero, partial and exact large integers",()=>{
 const verify=r=>validateStatementResult(r,a);
 assert.equal(verify(empty),empty);
 const unavailable={scope:empty.scope,status:"unavailable"};
 assert.equal(verify(unavailable),unavailable);
 assert.equal(verify({...unavailable,stake:"0"}),null);
 const pending={...empty,draws:1,pending:1,stake:"500"};
 assert.equal(verify(pending),pending);
 assert.equal(verify({...pending,payout:"0"}),null);
 const zero={...empty,draws:1,completed:1,stake:"500",completedStake:"500",winningStake:"0",payout:"0",customerWinLoss:"-500"};
 assert.equal(verify(zero),zero);
 const big={...zero,winningStake:"1",payout:"9007199254740993",customerWinLoss:"9007199254740493"};
 assert.equal(verify(big),big);
 for(const patch of [{draws:32,completed:32},{customerWinLoss:"-499"},{payout:"000"},{observedAt:0},
  {stake:"501"},{winningStake:"501"},{payout:"1",customerWinLoss:"-499"},{action:{...a,start:"2024-03-01"}}])
  assert.equal(verify({...zero,...patch}),null);
});

test("compound evidence only admits independently matched IDs",()=>{
 const record=(kind,id)=>({scope:"directory_identity",kind,status:"ok",matchCount:1,matches:[{id}]});
 const agent=record("agent","1"),customer=record("customer","2");
 const steps=[{result:{scope:"compound_read",status:"ok",steps:[{status:"ok",result:agent},{status:"ok",result:customer}]}}];
 assert.ok(verifiedPair(steps,a));
 assert.ok(!verifiedPair(steps,{...a,agentId:"3"}));
 customer.matchCount=2;
 assert.ok(!verifiedPair(steps,a));
});
