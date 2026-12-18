import test from "node:test";
import assert from "node:assert/strict";
import {readFollowup,followupAdvice,followupConflict} from "./read-followup.mjs";

const base='၂၀၂၆-၁၂-၁၈ ဒိုင် “မိုး” နဲ့ ထိုးသား “လှ” ရဲ့ မနက်ပွဲ ရှင်းတမ်း ပြပါ';
const messages=(...qs)=>qs.flatMap((content,i)=>[...(i?[{role:"assistant",content:'2025-01-01 ဒိုင် “အခြား” မနက်ပွဲ'}]:[]),{role:"user",content}]);
const follow=(...qs)=>readFollowup(messages(...qs));
const date="2026-12-18";
const action={agentId:"3",customerId:"9",start:date,end:date,session:"EVENING"};
const verified=(kind,id,name)=>({result:{scope:"directory_identity",status:"ok",kind,matchCount:1,matches:[{id,name}]}});
const pair=[verified("agent","3","မိုး"),verified("customer","9","လှ")];
const check=(f,a=action,steps=pair)=>followupConflict(f,"customer_statement",a,steps);

test("affirmative session replacement keeps user date and labelled identity, never assistant guesses",()=>{
 for(const q of ["အဲ မဟုတ်ဘူး ညနေပွဲကို ပြောတာ","မနက်မဟုတ်ဘူး၊ ညနေ","ဒါဆို ညနေပွဲတွေပဲ ပြပါ။","ညနေချည်းကော"]){
  for(const source of [base,"ဒိုင် မိုးနဲ့ ထိုးသား လှရဲ့ ၂၀၂၆-၁၂-၁၈ မနက်ပွဲစာရင်း စစ်ပေးပါ"]){
   const f=follow(source,q);
   assert.equal(f.session,"EVENING");
   assert.deepEqual(f.range,{start:date,end:date});
   assert.equal(check(f),null);
   assert.equal(check(f,{...action,session:"MORNING"}),"read_draw_unclear");
   assert.equal(check(f,{...action,end:"2026-12-19"}),"read_draw_unclear");
   assert.equal(check(f,{...action,session:undefined}),"read_draw_unclear");
   assert.equal(check(f,{...action,agentId:"2"}),"read_identity_unclear");
   assert.equal(check(f,action,[]),"read_identity_unclear");
   assert.doesNotMatch(followupAdvice(f),/မိုး|လှ|အခြား|2025/);
  }
 }
});

test("day-only change retains corrected session and exact identities, both sessions clears the selector",()=>{
 const q=[base,"ညနေပွဲ","၁၉ ရက်နေ့"];
 assert.equal(check(follow(...q),{...action,start:"2026-12-19",end:"2026-12-19"}),null);
 const f=follow(...q,"နှစ်ကြိမ်လုံး");
 assert.equal(f.session,"BOTH");
 assert.equal(check(f,{...action,start:"2026-12-19",end:"2026-12-19"}),"read_draw_unclear");
 assert.equal(check(f,{agentId:"3",customerId:"9",start:"2026-12-19",end:"2026-12-19"}),null);
 const feb=follow("၂၀၂၄ ခုနှစ် ဖေဖော်ဝါရီ တစ်လလုံး ဒိုင် #3 ထိုးသား #9 ရှင်းတမ်း","မနက်ပွဲ");
 assert.deepEqual(feb.range,{start:"2024-02-01",end:"2024-02-29"});
 assert.equal(follow(base,"၂၀၂၆-၀၂-၂၉ ညနေပွဲ").range,null);
 const cross=follow("ဒိုင် #3 2026-12-29 ကနေ 2027-01-03 အထိ စာရင်း","၂ ရက်နေ့ ညနေ");
 assert.equal(cross.range,null);
});

test("a new labelled person replaces one field without carrying a previous verification",()=>{
 const f=follow(base,"ညနေ","ထိုးသား “အေး” ပါ");
 assert.equal(f.customer.name,"အေး");
 assert.equal(f.agent.name,"မိုး");
 assert.equal(f.session,"EVENING");
 assert.equal(check(f),"read_identity_unclear");
 assert.equal(check(f,{...action,customerId:"8"},[pair[0],verified("customer","8","အေး")]),null);
 assert.equal(check(f,{...action,customerId:"8"},[pair[0],verified("customer","8","အေး"),verified("customer","5","အေး")]),"read_identity_unclear");
 assert.equal(followupConflict(f,"directory_identity",{kind:"customer",name:"အေး",agentId:"3"}),"read_identity_unclear");
 assert.equal(followupConflict(f,"directory_identity",{kind:"customer",name:"အေး"}),null);
 assert.equal(check(follow(base,"ညနေ","ဒိုင် #၄"),{...action,agentId:"4"},[verified("agent","4","က"),pair[1]]),null);
});

test("negative-only, ambiguous, missing and reset contexts cannot invent the missing scope",()=>{
 for(const f of [follow(base,"မနက်မဟုတ်ဘူး"),follow(base,"မနက်နဲ့ ညနေကော"),follow("ညနေပွဲ"),
  follow(base,"ဒီနေ့ နေကောင်းလား","ညနေ"),follow("ဒိုင် #3 ထိုးသား #9 စာရင်း","ညနေ")]){
  assert.equal(check(f),"read_draw_unclear");
 }
 assert.equal(check(follow("2026-12-18 ထိုးသား “လှ” အတွက် စာရင်း","ညနေ")),"read_identity_unclear");
 assert.equal(follow(base,"ညနေပွဲ ဘယ်လို ရွေးရမလဲ"),null);
 assert.equal(follow("မနက်ပွဲ ပိတ်ချိန် ဘယ်လိုလဲ","ညနေကော"),null);
 assert.equal(follow(base,"မနက်ဖြန်"),null);
 assert.equal(follow(base,"စာရင်းမစစ်ပါနဲ့"),null);
});

test("single and compound reads are checked before accepting a proposed scope",()=>{
 const f=follow("2026-12-18 ထိုးသား #၉ မနက်ပွဲ ထိုးငွေ","ညနေပွဲ");
 const args={date,kind:"customer",id:"9",session:"EVENING"};
 assert.equal(followupConflict(f,"session_summary",args),null);
 assert.equal(followupConflict(f,"session_summary",{...args,id:"8"}),"read_identity_unclear");
 assert.equal(followupConflict(f,"draw_result",{date,session:"MORNING"}),"read_draw_unclear");
 const batch=session=>({steps:[{tool:"read_working_context",args:{}},{tool:"read_session_summary",args:{...args,session}}]});
 assert.equal(followupConflict(f,"compound_read",batch("MORNING")),"read_draw_unclear");
 assert.equal(followupConflict(f,"compound_read",batch("EVENING")),null);
 assert.equal(followupConflict(f,"compound_read",batch({ref:"a",field:"session"})),"read_draw_unclear");
 assert.equal(followupConflict(f,"entry_draft",{}),"read_context_only");
 assert.equal(followupConflict(null,"entry_draft",{}),null);
});

test("spoken corrections preserve meaning without converting other requests into follow-ups",()=>{
 for(const q of ["ညနေပွဲလေ","အဲ့ဒါ မနက် မဟုတ်ဘူး ညနေ","မနက်အစား ညနေပွဲ","မနက်ပွဲမဟုတ်ဘဲ ညနေပွဲကြည့်ချင်တာ","ရက်မပြောင်းဘူး၊ ညနေပွဲပဲ"]){
  assert.equal(check(follow(base,q)),null,q);
  assert.equal(check(follow(base,q),{...action,session:"MORNING"}),"read_draw_unclear");
 }
 for(const q of ["ညနေစာ စားကြမယ်","ညနေ မစစ်နဲ့","မနက်ဖြန်","ညနေ ၄ ခွဲဆိုရင်ကော"])assert.equal(follow(base,q),null);
 assert.equal(follow("အမြန်စာရင်း ဖွင့်ထားတယ်","ညနေပွဲကော"),null);
});

test("a postposition inside a person name must not select the shorter identity",()=>{
 const f=follow("ဒိုင် မောင်ကိုကိုနဲ့ ထိုးသား ကိုကိုရဲ့ ၂၀၂၆-၁၂-၁၈ ရှင်းတမ်း","ညနေကော");
 assert.equal(f.agent.name,"မောင်ကိုကို");
 assert.equal(f.customer.name,"ကိုကို");
 assert.equal(followupConflict(f,"directory_identity",{kind:"agent",name:"မောင်"}),"read_identity_unclear");
 assert.equal(followupConflict(f,"directory_identity",{kind:"agent",name:"မောင်ကိုကို"}),null);
});
