import test from "node:test";
import assert from "node:assert/strict";
import {validEntryBatchAction,validateEntryBatchResult} from "./entry-batch.mjs";
const a={agentId:"1",customerId:"2",date:"2099-01-05",session:"MORNING",drafts:[{format:"MANUAL",raw:"00 1000"},{format:"MANUAL",raw:"00 2000"}]};
const {drafts,...scope}=a;
const r={scope:"entry_batch",status:"ok",...scope,state:"ready",rows:[{digit:"00",amount:"3000",isClosed:false,exceedsLimit:false}],total:"3000",issue:null,draftTotals:["1000","2000"]};
test("batch action exact same identity, bounds, original raw",()=>{
 assert.ok(validEntryBatchAction(a));
 for(const bad of [{...a,agentId:"0"},{...a,drafts:[drafts[0]]},{...a,drafts:Array(7).fill(drafts[0])},{...a,drafts:[{...drafts[0],customerId:"3"},drafts[1]]},{...a,drafts:Array(3).fill({format:"MANUAL",raw:"a".repeat(1100)})},{...a,drafts:[{format:"MANUAL",raw:"a".repeat(1201)},drafts[1]]}])assert.equal(validEntryBatchAction(bad),false);
});
test("batch result validates aggregate, member totals, identity, state, no private receipt",()=>{
 assert.deepEqual(validateEntryBatchResult(r,a),r);
 for(const bad of [{...r,customerId:"3"},{...r,draftTotals:["1","2"]},{...r,draftTotals:["3000"]},{...r,total:"3001"},{...r,requestId:"x"},{...r,state:"blocked"}])assert.equal(validateEntryBatchResult(bad,a),null);
 const blocked={...r,state:"blocked",rows:[{...r.rows[0],exceedsLimit:true}]};
 assert.deepEqual(validateEntryBatchResult(blocked,a),blocked);
 const rejected={...r,state:"rejected",rows:[],total:null,issue:"invalid message",draftTotals:[]};
 assert.deepEqual(validateEntryBatchResult(rejected,a),rejected);
 assert.equal(validateEntryBatchResult({...rejected,draftTotals:["1"]},a),null);
 const unavailable={scope:"entry_batch",status:"unavailable"};
 assert.deepEqual(validateEntryBatchResult(unavailable,a),unavailable);
 assert.equal(validateEntryBatchResult({...unavailable,reason:"private"},a),null);
});
