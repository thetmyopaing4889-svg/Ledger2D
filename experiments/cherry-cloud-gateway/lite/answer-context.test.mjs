import test from "node:test";
import assert from "node:assert/strict";
import {contextPlan} from "./context.mjs";
import {answerContext} from "./answer-context.mjs";
import {createSearch} from "./search.mjs";
import {chunks,index} from "./knowledge.generated.mjs";

const search=createSearch(chunks,index);
function inspect(turns,requirements){
 const messages=turns.map((content,i)=>({role:i%2?"assistant":"user",content}));
 const {query}=contextPlan(messages);
 assert.ok(query);
 const hits=search({query});
 const result=answerContext(query,hits);
 for(const [doc,...lines] of requirements)for(const n of lines){
  assert.ok(result.evidence.some(h=>h.doc===doc&&h.lines[0]<=n&&n<=h.lines[1]),query+" → "+doc+" "+n);
 }
 assert.ok(result.evidence.every(h=>hits.includes(h)&&chunks.includes(h)));
 assert.ok(result.evidence.length<=4&&result.evidence.reduce((s,h)=>s+h.text.length,0)<=3600);
 assert.deepEqual(search({query}),hits);
 return result;
}

test("single form vs Direct batch, retry and clearing drafts require separate evidence",()=>{
 const quick=inspect(["အမြန်စာရင်းသွင်းမှာ အတည်ပြုပြီးရင် ထပ်နှိပ်ရမလား"],
  [["quick-entry",10],["workflow-entry-import",22]]);
 assert.match(quick.guidance,/ask which form is visible/);
 inspect(["Input Box မှာ စာစောင်အားလုံး ဖျက်ရင်ကော"],[["workflow-entry-import",20]]);
});

test("Home result button, view, input and saved winner are distinct",()=>{
 for(const q of ["ထီပေါက်စဉ် ဘယ်နားမှာ ကြည့်ရတာလဲ","ပေါက်ဂဏန်းကို ထည့်ဖို့ ဘယ်ကနေ ဝင်ရမလဲ"]){
  const {guidance}=inspect([q],[["workflow-live-result-calendar",25,26,37]]);
  assert.match(guidance,/ရလဒ် opens the page titled ထီပေါက်စဉ်/);
  assert.match(guidance,/ပေါက်ဂဏန်းထည့်ရန်.*ထီပေါက်စဉ်ကြည့်ရန်/);
 }
});

test("customer filters, hidden fields and a partially successful export",()=>{
 const {guidance}=inspect(["ထိုးသားအစီရင်ခံစာနဲ့ JPEG ထဲက ထိုးငွေ ဘာလို့လွဲနေတာလဲ"],
  [["app-workflows",65],["workflow-profile-export",29]]);
 assert.match(guidance,/morning choice applies only to the single-draw/);
 inspect(["ထိုးသားအစီရင်ခံစာ","OK","အဲဒီမှာ ကော်မရှင်ပါလား"],[["statement-dashboard",12]]);
 inspect(["ထိုးသားရဲ့ ရှင်းတမ်းကို ပုံထုတ်တယ်","OK","အဲဒါ ပုံရပြီ၊ ပြန်ပေးငွေ မသိမ်းရသေးဘူးတဲ့"],
  [["workflow-profile-export",30,31]]);
});

test("saved commission versus stale net, entry limits and clock boundaries",()=>{
 const {guidance}=inspect(["ဒိုင်ရဲ့ အစီရင်ခံစာက ကော်မရှင်ကို Home က အသားတင်လို ယူလို့ရသလား"],
  [["statement-dashboard",14],["financial-core",19],["workflow-home-navigation",27]]);
 assert.match(guidance,/အသားတင်ရငွေ/);
 inspect(["အမြန်စာရင်းမှာ ထိုးသားရဲ့ ကန့်သတ်ချက်ထက် မကျော်ဘူး ဒိုင်ကန့်သတ်ချက်လည်း စစ်ရသလား"],
  [["quick-entry",9],["financial-core",10,14]]);
 inspect(["မနက်ပွဲ စာရင်းသွင်းချိန် ၁၂:၀၀ နဲ့ ၁၂:၀၁ က ဘာကွာလဲ"],[["database-context",45,46]]);
 inspect(["ညနေ ၄ ခွဲမှာ ဘယ်ပွဲကို ရွေးပေးလဲ၊ ဒိုင်နှုန်းပြင်ရင်ကော"],[["database-context",45,47,52]]);
});

test("only first-pass filler is trimmed, fallback searches and exact excerpts survive",()=>{
 const q="Viber Import မှာ Preview အတည်ပြုပြီးတာနဲ့ စာရင်းဝင်သွားပြီလား";
 const {evidence}=inspect([q],[["quick-entry",11],["workflow-entry-import",42]]);
 assert.ok(!evidence.some(h=>h.doc==="analysis-research"));
 const exact=search({query:q,document:"analysis-research",line:24});
 assert.ok(exact.length);
 const mixed=[...exact.slice(0,1),...search({query:q,document:"quick-entry",line:10})];
 assert.deepEqual(answerContext(q,mixed).evidence,mixed);
 assert.deepEqual(answerContext("unknown",mixed).evidence,mixed);
 assert.equal(answerContext("unknown",mixed).guidance,"");
 assert.equal(answerContext("Quick Entry",[]).guidance,"");
});
