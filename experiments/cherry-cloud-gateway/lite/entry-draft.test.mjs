import test from "node:test";
import assert from "node:assert/strict";
import {validEntryDraftAction,validateEntryDraftResult} from "./entry-draft.mjs";
const a={agentId:"1",customerId:"2",date:"2099-01-05",session:"MORNING",format:"MANUAL",raw:"00 1000"};
const {raw,...identity}=a;
const row={digit:"00",amount:"1000",isClosed:false,exceedsLimit:false};
const ready={scope:"entry_draft",status:"ok",...identity,state:"ready",rows:[row],total:"1000",issue:null};
test("draft action validates dates, positive IDs, raw size, no implicit backdate",()=>{
 assert.ok(validEntryDraftAction(a));
 for(const invalid of [{date:"2026-02-30"},{agentId:"0"},{customerId:"9223372036854775808"},{backdated:true},{raw:""},{raw:"က".repeat(401)},{raw:"00 1000\n".repeat(21)},{format:"UNKNOWN"},{raw:"xx\u0000"}]){
  assert.equal(!!validEntryDraftAction({...a,...invalid}),false);
 }
});
test("only exact native preview results are accepted and cannot imply persistence",()=>{
 assert.deepEqual(validateEntryDraftResult(ready,a),ready);
 const blocked={...ready,state:"blocked",rows:[{...row,isClosed:true}]};
 assert.deepEqual(validateEntryDraftResult(blocked,a),blocked);
 const rejected={...ready,state:"rejected",rows:[],total:null,issue:"စာရင်းကို ပြန်စစ်ပါ။"};
 assert.deepEqual(validateEntryDraftResult(rejected,a),rejected);
 for(const bad of [{...ready,customerId:"3"},{...ready,total:"999"},{...ready,saved:true},{...ready,state:"blocked"},{...ready,rows:[{...row,exceedsLimit:true}]},{...ready,rows:[row,row],total:"2000"},{...ready,rows:[{...row,amount:"9223372036854775808"}]},{...rejected,rows:[row]}]){
  assert.equal(validateEntryDraftResult(bad,a),null);
 }
 assert.deepEqual(validateEntryDraftResult({scope:"entry_draft",status:"unavailable"},a),{scope:"entry_draft",status:"unavailable"});
});
