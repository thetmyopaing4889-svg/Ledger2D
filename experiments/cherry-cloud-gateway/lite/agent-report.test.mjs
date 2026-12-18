import test from "node:test";
import assert from "node:assert/strict";
import {validReportAction,validateReportResult,verifiedAgent} from "./agent-report.mjs";
import {readFollowup,followupConflict} from "./read-followup.mjs";
import {readGuidance} from "./read-outcome.mjs";

const a={agentId:"7",start:"2026-12-01",end:"2026-12-01",view:"REPORT"};
const base={scope:"agent_report",status:"ok",action:a,observedAt:123};
const period={...base,draws:2,completed:1,pending:1,stake:"200000",commission:"30000",
 completedStake:"100000",completedCommission:"15000",payout:"160000",userReceives:"75000",userPays:"0"};
const net={...base,action:{...a,view:"COMMISSION"},rows:1,confirmed:1,orphans:0,conflicts:0,gross:"15000",rebate:"5000",net:"10000"};
const step={result:{scope:"directory_identity",kind:"agent",status:"ok",matchCount:1,matches:[{id:"7",name:"က"}]}};

test("agent report strictly binds one identified agent, view, range and optional session",()=>{
 assert.ok(validReportAction({...a,start:"2024-02-29",end:"2024-03-30",session:"MORNING"}));
 for(const patch of [{agentId:"-1"},{agentId:"07"},{agentId:7},{agentId:"9223372036854775808"},{customerId:"2"},
  {view:"all"},{start:"2026-02-29"},{start:"2026-12-02"},{end:"2027-01-01"},{session:"BOTH"}])
  assert.equal(validReportAction({...a,...patch}),false);
 assert.ok(verifiedAgent([step],a));
 for(const last of [{scope:"directory_identity",status:"unavailable"},{...step.result,matchCount:2},
  {scope:"agent_report",status:"unavailable"}])
  assert.ok(!verifiedAgent([step,{action:last.scope==="agent_report"?a:{kind:"agent"},result:last}],a));
 for(const r of [period,net]){
  for(const k of Object.keys(r)){const copy={...r};delete copy[k];assert.equal(validateReportResult(copy,r.action),null,k)}
  for(const patch of [{end:"2026-12-02"},{agentId:"9"},{session:"EVENING"},{view:"OTHER"}])
   assert.equal(validateReportResult({...r,action:{...r.action,...patch}},r.action),null);
  assert.equal(validateReportResult({...r,name:"private"},r.action),null);
 }
});

test("agent report verifies completed-only signed directions and exact integers",()=>{
 const pending={...period,draws:1,completed:0,stake:"100000",commission:"15000",completedStake:"0",completedCommission:"0",payout:null,userReceives:null,userPays:null};
 const empty={...pending,draws:0,pending:0,stake:"0",commission:"0"};
 const zero={...period,payout:"0",userReceives:"0",userPays:"85000"};
 const big={...period,payout:"9007199254740993",userReceives:"9007199254655993"};
 for(const r of [period,pending,empty,zero,big,{scope:"agent_report",status:"unavailable"}])assert.equal(validateReportResult(r,a),r);
 for(const patch of [{completed:0},{pending:0},{commission:"14000"},{completedCommission:"30000"},
  {userReceives:"90000"},{userPays:"75000"},{payout:"0160000"},{userPays:0},{pending:2,draws:3}])
  assert.equal(validateReportResult({...period,...patch},a),null);
 assert.equal(validateReportResult({...pending,payout:"0"},a),null);
 assert.equal(validateReportResult({...empty,stake:"1"},a),null);
});

test("agent commission review distinguishes stale rows, unconfirmed rebate, full rebate, confirmed zero and empty",()=>{
 const check=r=>validateReportResult(r,net.action);
 for(const [patch,tag] of [
  [{},"all_confirmed"],[{confirmed:0,rebate:null,net:"15000"},"no_confirmation"],
  [{rows:2},"some_confirmed"],[{rebate:"0",net:"15000"},"rebate_zero"],
  [{rebate:"15000",net:"0"},"net_zero"],[{conflicts:1,net:null},"reconcile"],
  [{orphans:1,gross:"0",conflicts:1,net:null},"reconcile"],
  [{rows:0,confirmed:0,gross:"0",net:null,rebate:null},"no_commission_rows"]]){
  const r={...net,...patch};
  assert.equal(check(r),r);
  assert.ok(readGuidance([{result:r}]).includes(tag));
 }
 for(const patch of [{net:null},{net:"15000"},{rebate:null},{confirmed:0,rebate:"0",net:"15000"},
  {conflicts:1},{conflicts:2,net:null},{orphans:1},{stake:"1"},{confirmed:2},{gross:"0",net:"-5000"}])
  assert.equal(check({...net,...patch}),null);
});

test("v17 report constraints keep user view, agent, previous week and date corrections apart from customer statements",()=>{
 const f=(...turns)=>readFollowup(turns.map(content=>({role:"user",content})),turns.map(()=>"2026-12-18"),true);
 const check=(q,action=a)=>followupConflict(q,"agent_report",action,[step]);
 assert.equal(f("ဒိုင်စာရင်းရှင်းတမ်းမှာ ပြထားတဲ့ ကော်မရှင်က အသားတင်လား"),null);
 const report="၂၀၂၆-၁၂-၀၁ ဒိုင် “က” ရဲ့ အစီရင်ခံစာ ပြပါ";
 assert.equal(check(f(report)),null);
 assert.equal(check(f(report,"ညနေပွဲပဲ"),{...a,session:"EVENING"}),null);
 assert.equal(check(f("ပြီးခဲ့တဲ့အပတ် ဒိုင် #၇ အသားတင်ကော်မရှင်"),{...net.action,start:"2026-12-07",end:"2026-12-11"}),null);
 for(const q of [f(report,"ညနေပွဲပဲ"),f(report,"ဒိုင် #၈"),f(report,"ဒုတိယလူပါ"),f("ဒိုင်အားလုံး အစီရင်ခံစာ"),f(report+" ထိုးသား #၂"),
  f("၂၀၂၆-၁၂-၀၁ ဒိုင် #၇ ရဲ့ အသားတင်ကော်မရှင်"),f(report+" ဘယ်လိုကြည့်ရမလဲ"),null])assert.equal(check(q),"agent_report_unclear");
 assert.equal(check(f(report),net.action),"agent_report_unclear");
});
