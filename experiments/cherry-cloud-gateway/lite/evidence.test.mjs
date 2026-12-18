import test from "node:test";
import assert from "node:assert/strict";
import {contextPlan} from "./context.mjs";
import {createSearch} from "./search.mjs";
import {chunks,index} from "./knowledge.generated.mjs";

const search=createSearch(chunks,index);
const plan=(...turns)=>contextPlan(turns.map((content,i)=>({role:i%2?"assistant":"user",content})));
function evidence(turns,...targets){
 const {query}=plan(...turns);
 assert.ok(query&&query.length<=240,turns.at(-1));
 const hits=search({query});
 assert.ok(hits.length<=4&&hits.reduce((sum,h)=>sum+h.text.length,0)<=3600);
 for(const [doc,line] of targets){
  assert.ok(hits.some(h=>h.doc===doc&&h.lines[0]<=line&&line<=h.lines[1]),query+" → "+doc+" "+line);
 }
}

test("location, amounts, prohibited reads and whole directory counts are distinct",()=>{
 for(const q of ["ငါ့ App ထဲမှာ ဒိုင်ကော်မရှင် ဘယ်နားမှာ ကြည့်ရမလဲ",
  "ငါ့ App မှာ ထိုးသားစာရင်း ဘယ်နားမှာ ရှာရမလဲ","အခု ဒိုင် အရေအတွက် ဘယ်နေရာမှာ ပြလဲ",
  "ငါ့ထိုးသား ဘယ်နှယောက်ရှိလဲ မစစ်နဲ့","ဒီနေ့ ထိုးသား စုစုပေါင်း ထိုးကြေး ဘယ်လောက်ရှိလဲ",
  "ငါ့ဒိုင် account ဘယ်မှာလဲ","အခု ဒိုင် အောက်မှာ ထိုးသား ဘယ်နှယောက်ရှိလဲ"])
  assert.equal(plan(q).scope,null,q);
 assert.equal(plan("ငါ့ App ထဲမှာ ထိုးသားဘယ်နှစ်ယောက်ရှိလဲ").scope,"customers");
 assert.equal(plan("အခု ဒိုင်ဘယ်နယောက်ရှိလဲ").scope,"agents");
 assert.equal(plan("အခု ထိုးသား ဘယ်နှယောက်ရှိလဲ").scope,"customers");
 assert.equal(plan("လက်ရှိ ဒိုင်နဲ့ ထိုးသား အရေအတွက်").scope,"both");
 assert.equal(plan("Backup","OK","ဒါဆို လက်ရှိ ဒိုင် ဘယ်နှယောက်ရှိလဲ").scope,"agents");
 evidence(["ငါ့ထိုးသားစာရင်း ဘယ်နားမှာ ဖွင့်ရလဲ"],["management-navigation",12]);
});

test("only adjacent user context expands a reference without copying free text",()=>{
 const next="အဲဒီမှာ ပြန်စစ်ဆိုတာ ဘာကိုပြောတာလဲ";
 const p=plan("Home က ကော်မရှင်ကတ် SAMPLE-ID","Backup",next);
 assert.ok(p.query.includes(next));
 assert.doesNotMatch(p.query,/SAMPLE-ID|backup/i);
 for(const turns of [
  ["ဟယ်လို"],["နေကောင်းလား","Quick Entry","အဲဒါ ဘာလဲ"],
  ["Backup","OK","မနက်စာ ဘာစားမလဲ","OK","ဒါဆို အဲဒါကော"],
  ["Quick Entry","OK","အဲဒါထားလိုက်တော့"],["Backup","OK","ဒါဆို ငါ့နာမည် မှတ်မိလား"]]){
  assert.equal(plan(...turns).query,null);
 }
 const switched=plan("Backup","OK","ဒါဆို အမြန်စာရင်းကို ဘယ်လို ဖွင့်ရလဲ");
 assert.equal(switched.topic,"Quick Entry");
 assert.doesNotMatch(switched.query,/backup/i);
 assert.equal(plan("Quick Entry "+"က".repeat(500)).query.length,240);
});

test("commission details, saved statement fields and partial export each use their own evidence",()=>{
 evidence(["အသားတင်ရငွေကို ဘယ်နားမှာ ပြထားလဲ"],["workflow-home-navigation",27],["financial-core",19]);
 evidence(["ဒိုင်အစီရင်ခံစာ ကြည့်နေတာ","OK","အဲဒီ ကော်မရှင်မှာ ပြန်ပေးငွေ ပါပြီးလား"],["statement-dashboard",14],["financial-core",19]);
 evidence(["ထိုးသားရှင်းတမ်း ပုံထုတ်တယ်","OK","ဒါဆို ပြန်ပေးငွေ သိမ်းမရဘူးတဲ့"],["workflow-profile-export",31]);
});

test("keep working context, entry cutoff and effective rates separate",()=>{
 evidence(["အမြန်စာရင်းသွင်းမှာပါ","OK","ဒါဆို 12 နာရီ တိတိရော"],["database-context",45],["database-context",46]);
 evidence(["ဒိုင်နှုန်းထား ပြောင်းမယ်","OK","အဲဒါ ညနေ ငါးနာရီဆိုရင်ကော"],["database-context",47],["database-context",52]);
 evidence(["အတိတ်ကပွဲကို ရွေးပြီး ရလဒ်တွေ ယှဉ်ချင်တယ်"],["analysis-research",15]);
 evidence(["ရက်ဟောင်းတွေမှာ ပေါက်ဂဏန်း ပျောက်နေတယ်"],["history-recovery",12]);
});

test("UI navigation and draft controls preserve scope",()=>{
 evidence(["ဆက်တင်မှာ ထိုးသား ရွေးမယ်","OK","အဲဒါ ဒိုင်အရင်ရွေးရလား"],["workflow-settings-recovery",7]);
 evidence(["Home က အပတ်စဉ်ရလဒ်","OK","အဲဒီမှာ ပွတ်လိုက်ရင်ကော"],["workflow-home-navigation",13]);
 evidence(["Quick Entry","OK","ဒါဆို အားလုံးဖျက်လိုက်ရင်ကော"],["workflow-entry-import",20]);
 evidence(["2D Analysis ရက်ရွေးပြီး Research ကိုသွားရင်ကော"],["workflow-analysis-research-better-data",15]);
});

test("customer report selectors do not inherit the agent statement's commission field",()=>{
 evidence(["ထိုးသားအစီရင်ခံစာမှာ ဒိုင်ရွေးတာ ပြောင်းရင် ထိုးသားကို ထပ်ရွေးဖို့လိုလား"],["app-workflows",65]);
 evidence(["ထိုးသားရဲ့ အစီရင်ခံစာ","OK","အဲ့ထဲက ကော်မရှင်ကို ဘယ်မှာ ကြည့်လို့ရလဲ"],["statement-dashboard",12]);
});

test("a conversational transition alone cannot carry an earlier app topic",()=>{
 for(const q of ["ဒါဆို သီချင်းလေးဆိုပြပါလား","ဒါဆို ဟာသလေး ပြောပါဦး","ဒါဆို ကဗျာတစ်ပုဒ်ရေးပါ"]){
  assert.equal(plan("အရန်ဖိုင်က ဘာလဲ","OK",q).query,null);
 }
 evidence(["အရန်ဖိုင်","OK","ဒါဆို ပြန်သိမ်းရင်ကော"],["backup-restore",7]);
});
