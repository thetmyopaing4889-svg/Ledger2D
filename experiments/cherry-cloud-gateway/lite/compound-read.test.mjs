import test from "node:test";
import assert from "node:assert/strict";
import {validCompoundAction,validateCompoundResult,compoundReceipt} from "./compound-read.mjs";
const step=(id,tool,args)=>({id,tool,args});
const ref=(ref,field)=>({ref,field});
const result=(id,result)=>({id,status:result.status,result});
const blocked=id=>({id,status:"blocked"});
const wrap=steps=>({scope:"compound_read",status:"ok",steps});
const name="Fixture customer", person={id:"12",name,agentId:"2",agentName:"Fixture agent"};
const identity={scope:"directory_identity",status:"ok",kind:"customer",observedAt:1,matchCount:1,matches:[person]};
const ctx={scope:"working_context",status:"ok",date:"2026-12-15",session:"MORNING",observedAt:1};
const args=(session)=>({kind:"customer",id:ref("who","id"),date:ref("ctx","date"),session});
const summary=session=>({...identity,scope:"session_summary",date:ctx.date,session,summary:{entryCount:1,stake:"9223372036854775807",commission:"0",savedDigit:null,payout:null}});
const plan={steps:[step("ctx","read_working_context",{}),step("who","read_directory_identity",{kind:"customer",name}),
 step("am","read_session_summary",args(ref("ctx","session"))),step("pm","read_session_summary",args("EVENING")),
 step("sum","calculate",{operation:"sum",field:"stake",sources:["am","pm"]})]};
const calc={scope:"calculation",status:"ok",field:"stake",value:"18446744073709551614"};
const good=wrap([result("ctx",ctx),result("who",identity),result("am",summary("MORNING")),result("pm",summary("EVENING")),result("sum",calc)]);
test("ordered references and arbitrary precision same-field sum validate exactly",()=>{
 assert.ok(validCompoundAction(plan));assert.deepEqual(validateCompoundResult(good,plan),good);
 assert.deepEqual(compoundReceipt(good),{ok:5,unavailable:0,blocked:0});
 for(const bad of [
  {...good,privateValue:"no"},wrap([...good.steps.slice(0,4),result("sum",{...calc,value:"18446744073709551615"})]),
  wrap([good.steps[0],good.steps[1],result("am",{...summary("MORNING"),matches:[{...person,id:"13"}]}),...good.steps.slice(3)]),
  wrap([good.steps[0],good.steps[1],result("am",summary("EVENING")),...good.steps.slice(3)]),
  wrap([...good.steps.slice(0,4),blocked("sum")])
 ])assert.equal(validateCompoundResult(bad,plan),null);
});
test("reject duplicate IDs, forward refs, mixed fields, wrong kind, extra keys and write tools",()=>{
 for(const change of [
  p=>p.steps[1].id="ctx",p=>p.steps[0].args={date:ref("am","date")},p=>p.steps[2].args.kind="agent",
  p=>p.steps[2].args.id={ref:"who",field:"name"},p=>p.steps[2].args.id={ref:"who",field:"id",extra:1},
  p=>p.steps[2].args.sql="SELECT",p=>p.steps[2].tool="delete_entry",p=>p.steps[4].args.sources=["ctx","pm"],
  p=>p.steps[4].args.sources=["am","am"],p=>p.steps[4].args.operation="multiply",p=>p.steps[4].args.sources=["am","sum"]
 ]){const p=structuredClone(plan);change(p);assert.equal(validCompoundAction(p),false);}
});
test("ambiguous/missing/unavailable identity blocks dependents, independent zero remains real",()=>{
 const p={steps:[...plan.steps.slice(0,3),step("n","read_directory_count",{scope:"customers"})]};
 for(const r of [{...identity,matchCount:0,matches:[]},{...identity,matchCount:2,matches:[person,{...person,id:"13"}]},{scope:"directory_identity",status:"unavailable"}]){
  const done=wrap([result("ctx",ctx),result("who",r),blocked("am"),result("n",{scope:"customers",status:"ok",customers:0})]);
  assert.deepEqual(validateCompoundResult(done,p),done);
  assert.equal(validateCompoundResult(wrap([done.steps[0],done.steps[1],result("am",summary("MORNING")),done.steps[3]]),p),null);
 }
});
test("unknown payout blocks calculation rather than becoming zero",()=>{
 const p=structuredClone(plan);p.steps[4].args.field="payout";
 const done=wrap([...good.steps.slice(0,4),blocked("sum")]);
 assert.deepEqual(validateCompoundResult(done,p),done);
 assert.equal(validateCompoundResult(wrap([...done.steps.slice(0,4),result("sum",{...calc,field:"payout",value:"0"})]),p),null);
 assert.deepEqual(validateCompoundResult({scope:"compound_read",status:"unavailable"},p),{scope:"compound_read",status:"unavailable"});
});
test("working context references bind actual saved-draw date/session",()=>{
 const p={steps:[step("ctx","read_working_context",{}),step("draw","read_saved_draw",{date:ref("ctx","date"),session:ref("ctx","session")})]};
 const draw={...ctx,scope:"draw_result",savedDigit:"00",savedUpdatedAt:1,archiveRowPresent:false,archiveDigit:null,liveRowPresent:false,liveDigit:null,liveSourceAt:null,manualLock:false,closedDay:false,conflict:false};
 assert.deepEqual(validateCompoundResult(wrap([result("ctx",ctx),result("draw",draw)]),p),wrap([result("ctx",ctx),result("draw",draw)]));
 assert.equal(validateCompoundResult(wrap([result("ctx",ctx),result("draw",{...draw,session:"EVENING"})]),p),null);
});
