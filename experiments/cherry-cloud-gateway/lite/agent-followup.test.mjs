import test from "node:test";
import assert from "node:assert/strict";
import {readFollowup,followupConflict,followupAdvice,comparisonEvidence} from "./read-followup.mjs";
import {currentMatches} from "./read-outcome.mjs";
import {validateReportResult} from "./agent-report.mjs";

const start="2024-02-29",day="2024-03-01";
const first="မနေ့က ဒိုင် ကိုအောင်ရဲ့ စာရင်းပြပါဦး။",net="အသားတင်ကော်မရှင်ကော။";
const evening="ညနေပွဲချည်းဆိုရင်ကော။",compare="ဒါဆို ကိုမောင်နဲ့ နှိုင်းယှဉ်ပြပါဦး။";
const turns=[first,net,evening,compare];
const messages=qs=>qs.flatMap((content,i)=>[...(i?[{role:"assistant",content:"ဒိုင် #၆ ငွေ 888888 မနက်ပွဲ"}]:[]),{role:"user",content}]);
const follow=(...qs)=>readFollowup(messages(qs),qs.map(q=>q.includes("မနေ့က")?day:null),true);
const identity=(id,name,kind="agent")=>({result:{scope:"directory_identity",status:"ok",kind,matchCount:1,matches:[{id,name}]}});
const one=identity("7","ကိုအောင်"),two=identity("8","ကိုမောင်"),both=[one,two];
const action={agentId:"7",start,end:start,session:"EVENING",view:"COMMISSION"};
const blocked="agent_report_unclear";
const check=(f,patch={},steps=both)=>followupConflict(f,"agent_report",{...action,...patch},steps);

test("adjacent user edits switch view and agent independently and keep the phone date",()=>{
 const f=follow(first,net,evening);
 assert.equal(check(f,{},[one]),null);
 assert.equal(check(f,{view:"REPORT"}),blocked);
 assert.equal(check(f,{agentId:"8"}),blocked);
 assert.equal(check(follow(first,net,evening,"အစီရင်ခံစာ ပြန်ပြပါ"),{view:"REPORT"}),null);
 for(const q of ["ဒိုင် ကိုမောင် ကို ပြောင်းကြည့်ပေး","ဒိုင် “ကိုမောင်” ကို ပြောင်းကြည့်ပေးပါ","ဒိုင် #၈ ကို ပြောင်းကြည့်ပေး"]){
  const changed=follow(...turns,q);
  assert.equal(check(changed,{agentId:"8"},[two]),null);
  assert.equal(check(changed),blocked);
  assert.equal(changed.peer,undefined);
 }
 const customer=follow(first,net,evening,"ထိုးသား “လှ” ရဲ့ ရှင်းတမ်းပြပါ");
 assert.equal(customer.statement,true);
 assert.equal(check(customer),blocked);
 const statement={agentId:"7",customerId:"9",start,end:start,session:"EVENING"};
 const people=[one,identity("9","လှ","customer")];
 assert.equal(followupConflict(customer,"customer_statement",statement,people),null);
 assert.ok(followupConflict(customer,"customer_statement",{...statement,agentId:"8"},people));
 assert.equal(check(follow(first,net,evening,"ထိုးသား “လှ” ရဲ့ ရှင်းတမ်းပြပါ",net)),blocked);
 assert.equal(readFollowup(messages(turns),[day,null,null,null],false)?.view??null,null);
});

test("a comparison requires two fresh distinct matches, same scope, no substitute reads",()=>{
 for(const q of [compare,"ဒိုင် “ကိုမောင်” နဲ့ နှိုင်းယှဉ်ပေးပါ","ဒိုင် #၈ နဲ့ နှိုင်းယှဉ်ပါ"]){
  const f=follow(first,net,evening,q);
  assert.ok(f.peer);
  for(const agentId of ["7","8"]){
   assert.equal(check(f,{agentId}),null);
   for(const proof of [[],[one],[two]])assert.equal(check(f,{agentId},proof),blocked);
  }
  for(const patch of [{agentId:"6"},{session:undefined},{session:"MORNING"},{start:day},{end:day},{view:"REPORT"}])
   assert.equal(check(f,patch),blocked);
  for(const scope of ["customer_statement","session_summary","agents","both","draw_result","entry_mutation"])
   assert.ok(followupConflict(f,scope,{},both));
  for(const name of ["အခြား","ကိုမောင်ဦး","မောင်"])
   assert.ok(followupConflict(f,"directory_identity",{kind:"agent",name},both));
  assert.equal(followupConflict(f,"compound_read",{steps:[one,two].map(s=>({tool:"read_directory_identity",
   args:{kind:"agent",id:s.result.matches[0].id}}))},both),null);
  assert.doesNotMatch(followupAdvice(f),/ကိုအောင်|ကိုမောင်|888888/);
 }
 for(const q of ["ဒိုင် #၇ နဲ့ နှိုင်းယှဉ်ပါ","ကိုအောင်နဲ့ နှိုင်းယှဉ်ပြပါ"])
  assert.equal(check(follow(first,net,evening,q)),blocked);
 const f=follow(...turns,"ဒိုင် ကိုမောင် #၈ ပါ");
 assert.equal(check(f),null);
 assert.equal(check(f,{},[one,identity("8","တခြား")]),blocked);
 for(const q of ["ဒိုင် #၈ ပါ","#၈","ဒုတိယလူပါ","ဒိုင် တခြား #၈ ပါ",compare])
  assert.equal(check(follow(...turns,q)),blocked);
});

test("no carry across a negative, digression, missing anchor or ambiguous date",()=>{
 for(const q of ["ဒိုင် ကိုမောင် မဟုတ်ဘူး","ကိုမောင်နဲ့ မနှိုင်းယှဉ်နဲ့","မကြည့်တော့ဘူး","နေကောင်းလား","ဘယ်လိုသုံးရမလဲ","ဒိုင်အားလုံးပြပါ","ကော်မရှင်ကော"])
  assert.equal(check(follow(first,q,net,evening,compare)),blocked,q);
 for(const q of ["မနေ့က ဒိုင် ကိုအောင်ရဲ့ စာရင်းမပြပါနဲ့","ဒိုင် ကိုအောင်ရဲ့ စာရင်းပြပါ","မနေ့က ဒိုင် ကိုအောင်ရဲ့ အစီရင်ခံစာ မကြည့်တော့ဘူး","မနေ့က ဒိုင်အားလုံးရဲ့ စာရင်းပြပါ","မနေ့က ဒိုင် ကိုအောင်ရဲ့ စာရင်း ဘယ်မှာကြည့်ရလဲ"])
  assert.equal(check(follow(q,net,evening,compare)),blocked,q);
 assert.equal(check(follow(net,evening,compare)),blocked);
 assert.equal(check(readFollowup(messages(turns),[null,null,null,null],true)),blocked);
 assert.equal(check(follow(...turns,"2024-03-03")),blocked);
 assert.equal(check(follow(...turns,"2024-03-03"),{start:"2024-03-03",end:"2024-03-03"}),null);
});

const receipt=(agentId,values={},view="COMMISSION")=>{
 const a={...action,agentId,view};
 const details=view==="COMMISSION"?{rows:1,confirmed:1,gross:"10",rebate:"0",net:"10",conflicts:0,orphans:0}:
  {draws:1,completed:1,pending:0,stake:"10",commission:"2",completedStake:"10",completedCommission:"2",payout:"0",userPays:"8",userReceives:"0"};
 const result=validateReportResult({scope:"agent_report",action:a,status:"ok",observedAt:100,...details,...values},a);
 assert.ok(result);
 return {result,action:a};
};
const evidence=(steps,f=follow(...turns))=>comparisonEvidence(f,steps,currentMatches(steps));

test("validated pairs preserve user order, exact integers, equality and opposite due directions",()=>{
 const large="9223372036854775807";
 const s=evidence([...both,receipt("8",{gross:large,net:large}),receipt("7")]);
 assert.match(s,/tool 4 then tool 3/);
 assert.match(s,/gross=-9223372036854775797, rebate=0, net=-9223372036854775797/);
 assert.doesNotMatch(s,/ကိုအောင်|ကိုမောင်|888888|9223372036854775807/);
 const f=follow(...turns,"အစီရင်ခံစာ ပြပါ");
 const r=receipt("7",{payout:"11",userReceives:"3",userPays:"0"},"REPORT");
 assert.match(evidence([...both,r,receipt("8",{},"REPORT")],f),/stake=0, commission=0, payout=11, userReceives=3, userPays=-8/);
 const pending=receipt("8",{completed:0,pending:1,completedStake:"0",completedCommission:"0",payout:null,userPays:null,userReceives:null},"REPORT");
 assert.match(evidence([...both,r,pending],f),/Incomplete coverage/);
});

test("incomplete, stale or unavailable receipts cannot supply a difference",()=>{
 const left=receipt("7"),right=receipt("8");
 for(const patch of [{rows:2},{confirmed:0,rebate:null},{conflicts:1,net:null},{rows:0,confirmed:0,gross:"0",rebate:null,net:null},
  {rows:2,confirmed:2,orphans:1}])
  assert.match(evidence([...both,left,receipt("8",patch)]),/Incomplete coverage/);
 const unavailable={action:right.action,result:{scope:"agent_report",status:"unavailable"}};
 const ambiguous={result:{...two.result,matchCount:2,matches:[...two.result.matches,{id:"9",name:"ကိုမောင်"}]}};
 for(const steps of [[...both,left],[...both,left,unavailable],[...both,left,right,ambiguous],[...both,left,receipt("8",{},"REPORT")],[one,left,right]])
  assert.match(evidence(steps),/No verified pair/);
});

test("attached possessives retain the complete name, joint requests and rechecked evidence stay separate",()=>{
 const f=follow("မနေ့က ဒိုင် ကိုအောင်ရဲ့စာရင်းပြပါ",net,evening,compare);
 assert.equal(check(f),null);
 assert.equal(check(follow("မနေ့က ဒိုင် ကိုအောင်နဲ့ ကိုမောင်ရဲ့ စာရင်းပြပါ",net,evening)),blocked);
 assert.equal(check(follow(first,net,evening,"ဒိုင် ခ ကို ပြောင်းကြည့်ပေး"),{agentId:"9"},[identity("9","ခ")]),null);
 const ambiguous={result:{...two.result,matchCount:2,matches:[...two.result.matches,{id:"9",name:"ကိုမောင်"}]}};
 assert.match(evidence([...both,receipt("7"),ambiguous,...both,receipt("8")]),/No verified pair/);
});
