# Cherry · Burmese follow-up regression set

2026-12-18 · [Progress](CHERRY_AI_PROGRESS.md) · [Workflow evidence](CHERRY_WORKFLOW_EVIDENCE_26.md)

ထပ်တိုးမေးခွန်း ၁၆ ခုနဲ့ မှားပြီးရှာမိနိုင်တဲ့ နမူနာ ၈ ခုကို Preview 27 code တင်ပြီးမှ ရေးခဲ့တယ်။ ပထမအကြိမ် စစ်တဲ့အခါ ထိုးသားအစီရင်ခံစာမှာ ဒိုင်ပြောင်းရင် ထိုးသားရွေးချယ်မှု ပြန်ပြောင်းတဲ့အချက် ကျန်ခဲ့တယ်။ Backup အကြောင်းပြောပြီး သီချင်းဆိုခိုင်းတာကိုလည်း အရင်အကြောင်းအရာနဲ့ မှားပြီး ဆက်စပ်မိတယ်။ ထပ်ပြင်ပြီးရင် ဒီမေးခွန်းတွေကို ယခင်အမှား ပြန်မဖြစ်ဖို့ စစ်ရာမှာ သုံးနိုင်တယ်။ AI တကယ်ပြန်ဖြေတဲ့ စကားကို ဒီစမ်းသပ်မှုက မတိုင်းတာဘူး။

## Interpretation

Run the same block on [Preview 27](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/7f0d1fe88614f2f406e75bcdc39ad0ebac612b71) and the latest candidate. The first test on 27 reached 15 of 16 targets and passed 7 of 8 controls. Question 16 surfaced the general reporting path but omitted the customer selector reset at app-workflows L65. Control 8 incorrectly inherited Backup. After correction, local replay reached 16/16 and 8/8. Only the first run on 27 used unseen prompts. The final checks are regression results.

A positive rank is the position of a retrieved excerpt covering the designated line. Zero means absent. Each follow-up follows one synthetic user turn and a neutral assistant reply. A control expects a particular directory scope or no automatic scope. Only control 2 expects a navigation query. This does not exercise later model choices, provider output, installed app behavior or real account data.

## Reproduce from repository root

```sh
node experiments/cherry-cloud-gateway/lite/build-knowledge.mjs
cd experiments/cherry-cloud-gateway/lite
node --input-type=module <<'NODE'
import {contextPlan} from './context.mjs'
import {createSearch} from './search.mjs'
import {chunks,index} from './knowledge.generated.mjs'
const search=createSearch(chunks,index)
const prompts=[["workflow-home-navigation",27,"အသားတင်ရငွေမှာ မျဉ်းတိုလေးပဲ ပေါ်လို့ ငွေမရတော့ဘူးလား ချယ်ရီ"],
["financial-core",19,"ထိုးကြေးကိုလျှော့လိုက်ရင် ပေးထားတဲ့ ကော်မရှင်ပြန်အမ်းငွေ ပြန်စစ်ရဦးမှာလား"],
["statement-dashboard",14,"ဒိုင်ဘက်က အစီရင်ခံစာပါ","အဲ့ထဲက ကော်မရှင်ကို တွက်တဲ့အခါ ဘာယူတာလဲ"],
["database-context",45,"ပိတ်ရက်ပြီးမှ အမြန်စာရင်းဖွင့်မယ်","ဒါဆို မနက်ပွဲကို ရွေးပြီးသား ဖြစ်နေမလား"],
["database-context",46,"မနက်ပွဲလို့ ပေါ်ပေမဲ့ မွန်းတည့်ပြီဆို နောက်ကျပြီလား"],
["database-context",47,"ပေါက်ကြေးနှုန်း ပြောင်းမလို့","အဲဒါ ညပိုင်းမှလုပ်ရင် ဘယ်အကြိမ်ကို သတ်မှတ်ပေးလဲ"],
["workflow-home-navigation",13,"Home က အပတ်စဉ်ရလဒ်ကို နောက်ပြန်ရွှေ့ပြီး ကြည့်လို့ရလား"],
["workflow-settings-recovery",7,"ဆက်တင်မှာ ဒိုင်ရွေးပြီးပြီ","အဲဒီမှာ ထိုးသားလဲလိုက်ချင်ရင်ကော"],
["workflow-entry-import",20,"Input Box ထဲမှာ မူကြမ်းတွေများနေတယ်","ဒါကို ရှင်းရင် စာရင်းဟောင်းပါ ပျောက်မလား"],
["workflow-profile-export",31,"ထိုးသားရဲ့ JPEG ဆိုပြီး ပြထားတယ်","အဲ့ဒါ ဓာတ်ပုံရတာနဲ့ ပြန်ပေးငွေ အတည်ပြုပြီးသားလား"],
["workflow-analysis-research-better-data",15,"Research ထဲကနေ တခြား tab သွားပြီး ပြန်လာရင် ဆက်လုပ်လို့ရလား"],
["history-recovery",12,"အတိတ်ရလဒ်တွေကို အရင်က ဖြည့်ခဲ့တယ်","နောက်တစ်ခါ နှိပ်ရင် ပြည့်နေတဲ့ဟာပါ ထပ်ရေးမှာလား"],
["backup-restore",18,"အရန်ဖိုင်နဲ့ စာရင်းပြန်ယူလိုက်ရင် ဖုန်းထဲကအဟောင်းတွေနဲ့ ရောသွားမလား"],
["statement-dashboard",8,"ထိုးသားရှင်းတမ်းမှာ တစ်ပွဲက ထွက်ဂဏန်းမရသေးဘူး။ အရှုံးထဲ ထည့်တွက်သလား"],
["workflow-entry-import",22,"အမြန်စာရင်းသွင်းပြီး ယခင်အတည်ပြုချက် ရလဒ်ကို ပြန်ရယူရန် ဆိုတာ ဘာလဲ"],
["app-workflows",65,"ထိုးသားအစီရင်ခံစာမှာ ဒိုင်ရွေးတာ ပြောင်းရင် ထိုးသားကို ထပ်ရွေးဖို့လိုလား"]]
const controls=[[null,"ဒါဆို ငါတို့ မိသားစုနာမည်တွေ မှတ်မိသေးလား","Backup ဘယ်လိုယူလဲ"],
[null,"ငါ့ဒိုင်စာရင်း ဘယ်နေရာမှာလဲ"],
[null,"လက်ရှိ ထိုးသားအရေအတွက် မရှာပေးနဲ့"],
[null,"ဒီနေ့ ဒိုင်ဆီက ရငွေ စုစုပေါင်း ဘယ်လောက်ရှိလဲ"],
["customers","ငါ့ App မှာ ထိုးသား ဘယ်နှစ်ယောက်ရှိလဲ"],
["agents","လက်ရှိ ဒိုင် ဘယ်နယောက် ရှိလဲကွာ"],
["both","အခု ထိုးသားနဲ့ ဒိုင် အရေအတွက် ဘယ်နှယောက်လဲ"],
[null,"ဒါဆို သီချင်းလေးဆိုပြပါလား","အရန်ဖိုင်က ဘာလဲ"]]
function ask(q,follow){
 const user=content=>({role:'user',content})
 return contextPlan(follow?[user(q),{role:'assistant',content:'ဟုတ်ကဲ့။'},user(follow)]:[user(q)])
}
const results=prompts.map(([doc,line,q,follow],i)=>{
 const {query,scope}=ask(q,follow)
 const hits=query?search({query}):[]
 const match=h=>h.doc===doc&&h.lines[0]<=line&&line<=h.lines[1]
 if(!search({query:q,document:doc,line}).some(match))throw Error(doc)
 return {id:i+1,scope,rank:hits.findIndex(match)+1,refs:hits.map(h=>h.doc+'@'+h.lines.join('-'))}
})
const checks=controls.map(([expect,q,prior],i)=>{
 const {query,scope}=prior?ask(prior,q):ask(q)
 return {id:i+1,scope,query,ok:expect===scope&&(i===1?!!query:!query)}
})
console.log(JSON.stringify({results,checks}))
NODE
```
