import test from "node:test";
import assert from "node:assert/strict";
import {pageCoverage,pageGuidance} from "./page-coverage.mjs";
const a={view:"AGENT_ENTRY_HISTORY",agentId:"7",date:"2024-02-29",session:"MORNING"};
const page=(action,length,total,nextOffset)=>({result:{scope:"dashboard_detail",status:"ok",action,rows:Array(length).fill({}),entryCount:total,nextOffset}});
test("verified page coverage separates scopes and incomplete detail from whole-scope totals",()=>{
 const steps=[page(a,5,61,5),page({...a,offset:5,snapshot:"a".repeat(64)},5,61,10),page({...a,agentId:"8"},2,2,null),
  {result:{scope:"dashboard_detail",status:"unavailable",action:{...a,offset:10}}}];
 const reports=pageCoverage(steps);
 assert.deepEqual(reports.map(({read,total,remaining,more})=>[read,total,remaining,more]),[[10,61,51,true],[2,2,0,false]]);
 assert.ok(pageGuidance(steps).includes("remaining is zero"));
 assert.ok(!pageGuidance(steps).includes("a".repeat(64)));
 assert.equal(pageGuidance([]),"");
});
test("completion of later same-scope page changes coverage without double counting",()=>{
 const steps=[page(a,5,6,5),page({...a,offset:5,snapshot:"b".repeat(64)},1,6,null)];
 assert.deepEqual(pageCoverage(steps).map(({read,total,remaining,more})=>[read,total,remaining,more]),[[6,6,0,false]]);
});
