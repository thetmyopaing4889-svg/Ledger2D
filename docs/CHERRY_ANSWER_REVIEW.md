# Cherry · Offline answer review

[Progress](CHERRY_AI_PROGRESS.md) · [Preview 28 baseline](CHERRY_RETRIEVAL_CHECK_28.md) · [Workflow guide](CHERRY_APP_WORKFLOWS_MM.md)

[မြန်မာလို မေးခွန်းနဲ့ အဖြေစစ်နည်း](CHERRY_ANSWER_REVIEW_MM.md) · [Tested source](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/1057b58110c0d016eec899ed1b88041bffaacd61)

## Source record

The conditional UI constraints in answer-context.mjs refer to the [reviewed branch snapshot](https://github.com/thetmyopaing4889-svg/Ledger2D/tree/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67). The client protocol does not prove the installed UI variant. These facts sit outside the immutable 2205 JSON. Recheck these branches before carrying them to a different variant.

| Question | Source | Required distinction |
| --- | --- | --- |
| Quick Entry | [build.gradle.kts L73–83](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/build.gradle.kts#L73-L83) · [ImportPermissionPolicy.kt L28–32](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/ImportPermissionPolicy.kt#L28-L32) · [Screens.kt L1263–1318](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1263-L1318) | Single-entry .cherryailite form vs Direct Quick Entry. Ask which form is visible when the answer depends on it. |
| Results | [Screens.kt L694–702](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L694-L702) · [Screens.kt L1883–1887](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1883-L1887) | Home button, destination title and two actions have four different labels. |
| Commission | [HomeCommissionCard.kt L120–151](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/HomeCommissionCard.kt#L120-L151) · [HomeCommissionCard.kt L193–211](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/HomeCommissionCard.kt#L193-L211) · [NetCommissionLedger.kt L26–36](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/core/domain/NetCommissionLedger.kt#L26-L36) | Swipe only if necessary, then tap. A stale positive rebate can invalidate the net. |
| Customer periods | [CustomerReviewScreens.kt L103–145](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerReviewScreens.kt#L103-L145) · [CustomerSettlementJpegScreen.kt L87–94](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt#L87-L94) · [CustomerSettlementJpegScreen.kt L148–160](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt#L148-L160) · [CustomerSettlementJpegScreen.kt L266–278](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt#L266-L278) | Follow the submitted session. Both multi-session defaults include morning and evening. |
| Time | [DrawSchedule.kt L14–49](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/core/domain/DrawSchedule.kt#L14-L49) · [DrawRatePolicy.kt L13–26](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/core/domain/DrawRatePolicy.kt#L13-L26) | Default selection, cutoff and rate session answer different questions. |

## Local request coverage

The first-pass filter keeps the first hit, passages from targeted documents and the entire fallback when fewer than two hits come from targeted documents. Explicit model tool results bypass this filter. Pinned excerpts and the shared system instruction remain unchanged. Added UI notes are conditional on the relevant topic and retrieved source. They are included in the knowledge-byte diagnostic. Typed reads and native confirmation still determine live data and actions.

On the three development sets the mean serialized knowledge input fell from 4,101 to 3,279 bytes, including the new UI guidance. The maximum changed from 4,799 to 4,792 bytes. The chosen line was in the first position 41 times, second 23, third 7 and fourth once on each route. Preview 28 had 45 first positions. The tradeoff is visible even with all 72 lines still present. Numbers describe these prompts only. They do not measure token usage, service quotas, speed or final answers.

Run from the repository root. Uses a fixed local acknowledgement and no network provider. Additional multi-fact tests live in [answer-context.test.mjs](../experiments/cherry-cloud-gateway/lite/answer-context.test.mjs) and [chat.test.mjs](../experiments/cherry-cloud-gateway/lite/chat.test.mjs).

<details>
<summary>Reproduce 72 help prompts on two protocols and two provider preferences</summary>

```sh
cd experiments/cherry-cloud-gateway/lite
node build-knowledge.mjs
node --input-type=module <<'NODE'
import fs from 'node:fs'
import assert from 'node:assert/strict'
import {answerContext} from './answer-context.mjs'
import {contextPlan} from './context.mjs'
import {createLite} from './chat.mjs'
import {createSearch} from './search.mjs'
import {chunks,index} from './knowledge.generated.mjs'
function cases(file,name){
 const text=fs.readFileSync('../../../docs/'+file+'.md','utf8')
 return JSON.parse(text.split('const '+name+'=')[1].split('\nconst ')[0].split('\nfunction ')[0])
}
const list=[
 ...cases('CHERRY_RETRIEVAL_CHECK_26','cases').flatMap(([d,l,a,b])=>[[d,l,a],[d,l,b]]),
 ...cases('CHERRY_WORKFLOW_EVIDENCE_26','pairs').flatMap(([d,l,q,a,b])=>[[d,l,q],[d,l,a,b]]),
 ...cases('CHERRY_RETRIEVAL_FOLLOWUPS_27','prompts')
]
assert.equal(list.length,72)
const secret='a'.repeat(64), env={CHERRY_LITE_ENABLED:'true',FREE_ACCOUNTS_CONFIRMED:'true',
 DEV_GATEWAY_ENABLED:'true',CHERRY_APP_SECRET:secret,CHERRY_NATIVE_GRANT_SECRET:'b'.repeat(64)}
const search=createSearch(chunks,index)
const frame=(delta,finish_reason=null)=>'data: '+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+'\n\n'
const stream=frame({content:'OK'})+frame({},'stop')+'data: [DONE]\n\n'
const continuity={active:'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',previous:null,memory:[],limit:6000}
for(const version of [3,15])for(const preference of ['gemma','groq']){
 const rank=[0,0,0,0,0], chars=[], bytes=[]
 for(const [i,[doc,line,first,next]] of list.entries()){
  const calls=[]
  const handler=createLite({env,search,open:async(provider,p)=>{
   calls.push({provider,p})
   return new Response(stream).body
  }})
  const turns=next?[first,i>=56?'ဟုတ်ကဲ့။':'ဆက်မေးပါ။',next]:[first]
  const messages=turns.map((content,k)=>({role:k%2?'assistant':'user',content}))
  const body={version,requestId:crypto.randomUUID(),messages,preference,deep:false,continuity}
  const res=await handler(new Request('https://dev.example/v1/lite/chat',{method:'POST',
   headers:{Authorization:'Bearer '+secret,'Content-Type':'application/json'},body:JSON.stringify(body)}))
  assert.equal(res.status,200)
  const events=(await res.text()).trim().split('\n\n').map(s=>JSON.parse(s.slice(6)))
  assert.equal(events.at(-1).status,'complete')
  assert.ok(!events.some(e=>e.type==='native_read'))
  assert.equal(calls.length,1)
  assert.equal(calls[0].provider,preference==='gemma'?'cloudflare':'groq')
  const system=calls[0].p.messages[0].content
  const json=system.slice(system.lastIndexOf('{"build":2205,"evidence":'))
  const {query}=contextPlan(messages)
  const {guidance,evidence}=answerContext(query,search({query}))
  assert.ok(system.includes(guidance))
  const hits=JSON.parse(json).evidence
  assert.deepEqual(hits,evidence)
  if(version===15){
   const attempt=events.find(e=>e.type==='route'&&e.phase==='attempt')
   assert.equal(attempt.componentBytes.knowledge,Buffer.byteLength(guidance+json))
  }
  for(const h of hits)assert.ok(chunks.some(c=>c.doc===h.doc&&c.text===h.text&&c.lines.join()===h.lines.join()))
  const size=hits.reduce((sum,h)=>sum+h.text.length,0)
  assert.ok(hits.length<=4&&size<=3600)
  const pos=hits.findIndex(h=>h.doc===doc&&h.lines[0]<=line&&line<=h.lines[1])+1
  assert.ok(pos>0,doc+" "+line)
  rank[pos]++;chars.push(size);bytes.push(Buffer.byteLength(guidance+json))
 }
 const stats=a=>[Math.round(a.reduce((x,y)=>x+y,0)/a.length),Math.max(...a)]
 console.log({version,preference,rank,chars:stats(chars),bytes:stats(bytes)})
}
NODE

```

</details>

## Additional checks after committing the candidate

The [review sheet](CHERRY_ANSWER_REVIEW_MM.md) contains authored examples for comparison, not observed replies. Grade factual support, correct scope, ability to acknowledge uncertainty, permission boundaries and natural Burmese separately. Do not require a word-for-word match. Any fabricated amount, false success or wrong person is a failed answer even if it reads well.

1. A fresh set of twelve questions written after the candidate was committed exercised combined criteria. All selected facts and UI cues were present on the first run. This deliberately small set tests known behaviors. Eighteen controls separately checked scope and whether initial search occurred.
2. The six financial states in the Burmese sheet build on the recorded-agent fixture from [step 09](CHERRY_AI_PROGRESS.md). Each preference completed all six simulated v15 requests. Each request re-resolved the previous agent and customer. The last payload contained exactly the scoped result even though the current parent differed. The model calls and device results were scripted. This verifies transport and validation, not model tool selection, wording, or a real ledger.
3. In future separately authorized evaluation, record the first actual response before corrective prompting. Check both providers on new paraphrases and changed scope. Reject unsupported numbers, invented navigation, broadening one person's scope or treating a preview as an execution receipt. Evaluate with disposable data only.

Additional source checks cover the [Home result choices](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1948-L1959), [Screens.kt L1618–1623](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1618-L1623), [CustomerSettlementJpegScreen.kt L403–411](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt#L403-L411), [SessionScopedLimitValidator.kt L6–26](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/core/domain/SessionScopedLimitValidator.kt#L6-L26), [Daos.kt L84–94](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt#L84-L94), [AgentLedgerReportResults.kt L251–257](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/main/AgentLedgerReportResults.kt#L251-L257), [CustomerStatement.kt L8–12](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/core/domain/CustomerStatement.kt#L8-L12), [CustomerStatement.kt L68–78](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/core/domain/CustomerStatement.kt#L68-L78), [HistoryUpdateRecovery.kt L271–316](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/core/repository/HistoryUpdateRecovery.kt#L271-L316) and [CherryAiScreen.kt L329–343](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt#L329-L343).

<details>
<summary>Reproduce new help prompts and the earlier controls</summary>

```sh
cd experiments/cherry-cloud-gateway/lite
node build-knowledge.mjs
node --input-type=module <<'NODE'
import assert from 'node:assert/strict'
import {createSearch} from './search.mjs'
import {chunks,index} from './knowledge.generated.mjs'
import {contextPlan} from './context.mjs'
import {answerContext} from './answer-context.mjs'
const search=createSearch(chunks,index)
const cases=[[["အမြန်စာရင်း ဖွင့်ထားတာ တစ်စောင်ပဲ ရေးလို့ရတယ်၊ ဘာလို့ပါလဲ"],
[["quick-entry",10]],"single-entry form"],
[["အမြန်စာရင်းသွင်းနေတယ်","အဲဒီမှာ ယခင်အတည်ပြုချက်ကို ပြန်ရယူဖို့ ပေါ်နေတယ်။ ထပ်သိမ်းလိုက်ရမလား"],
[["workflow-entry-import",22],["quick-entry",10]],"Direct Quick Entry"],
[["ထီပေါက်စဉ်ထဲက ပြီးခဲ့တဲ့အပတ်ကို ပြန်ကြည့်ချင်တယ်"],
[["workflow-live-result-calendar",26]],"ရလဒ် opens"],
[["ညနေပွဲ ပေါက်ဂဏန်းထည့်ဖို့ ဘယ်ကိုနှိပ်ရတာလဲ"],
[["workflow-live-result-calendar",25]],"ပေါက်ဂဏန်းထည့်ရန်"],
[["ထိုးသားအစီရင်ခံစာနဲ့ စာရင်းရှင်းတမ်းထုတ်တာ ကာလအတူတူပဲလား"],
[["app-workflows",65],["workflow-profile-export",29]],"both sessions"],
[["ထိုးသား JPEG ထုတ်ပြီးသွားပြီ","ဒါဆို ပြန်ပေးငွေကော တစ်ခါတည်း အတည်ဖြစ်သလား"],
[["workflow-profile-export",30,31]],"WEEK"],
[["အသားတင်ရငွေမှာ ပြန်စစ်ဆိုတာတွေ့တယ်။ ပမာဏအမှန် ဘယ်လိုသိနိုင်မလဲ"],
[["financial-core",19],["workflow-home-navigation",27]],"အသားတင်ရငွေ"],
[["ဒိုင်အစီရင်ခံစာမှာပါတဲ့ ကော်မရှင်နဲ့ အသားတင်ရငွေက အတူတူပဲလား"],
[["statement-dashboard",14],["financial-core",19]],""],
[["မနက်ပွဲက ၁၂ နာရီတိတိမှာ ပြနေတုန်း၊ စာသွင်းလို့ ရဦးမှာလား"],
[["database-context",45,46]],""],
[["ညနေပွဲ ပိတ်ချိန်ကျော်ရင် ဒိုင်နှုန်းထား ပြောင်းတာက ဘယ်အချိန်ကစလဲ"],
[["database-context",47,52]],""],
[["အမြန်စာရင်း သွင်းမရလို့။ ထိုးသား Limit နဲ့ ဒိုင် Limit ကို ခွဲပြပါဦး"],
[["quick-entry",9],["financial-core",14]],""],
[["အတိတ်ရလဒ်များ အရင်က တစ်ကြိမ် ဖြည့်ပြီးပြီ","နောက်ထပ်နှိပ်လိုက်ရင် အရင်ဂဏန်းတွေ ပြောင်းမှာလား"],
[["history-recovery",12,13]],""]]
for(const [i,[turns,targets,note]] of cases.entries()){
 const [q,b]=turns
 const messages=(b?[q,"ဟုတ်ကဲ့။",b]:[q]).map((content,k)=>({role:k%2?"assistant":"user",content}))
 const {query}=contextPlan(messages)
 const {evidence,guidance}=query?answerContext(query,search({query})):{evidence:[],guidance:''}
 const missing=targets.flatMap(([doc,...lines])=>lines.filter(n=>!evidence.some(h=>h.doc===doc&&h.lines[0]<=n&&n<=h.lines[1])).map(n=>doc+'@'+n))
 if(!guidance.includes(note))missing.push('UI')
 assert.deepEqual(missing,[],String(i+1))
}
console.log(cases.length,"fresh prompts with all designated facts")
const controls=[[null,"မင်္ဂလာပါ ချယ်ရီ"],
[null,"ငါမှတ်ထားခိုင်းတဲ့ မိသားစုအကြောင်း မှတ်မိလား"],
[null,"ငါ့ App ထဲမှာ ဒိုင်ကော်မရှင် ဘယ်နားမှာ ကြည့်ရမလဲ"],
[null,"ငါ့ App မှာ ထိုးသားစာရင်း ဘယ်နားမှာ ရှာရမလဲ"],
["agents","လက်ရှိ ဒိုင်ဘယ်နှယောက်ရှိလဲ"],
["customers","ငါ့ App ထဲမှာ ထိုးသား ဘယ်နှယောက်ရှိလဲ"],
["both","အခု ဒိုင်နဲ့ ထိုးသား ဘယ်နှယောက်ရှိလဲ"],
[null,"ဒီနေ့ ထိုးသားတွေရဲ့ စုစုပေါင်း ထိုးကြေး ဘယ်လောက်လဲ"],
[null,"အဲဒါ ဘာလဲ","နေကောင်းလား","Quick Entry"],
[null,"ဒါဆို အဲဒါ ဘာလဲ","Backup သိမ်းချင်တယ်","ရပါတယ်။","မနက်စာ ဘာစားရမလဲ","မုန့်ဟင်းခါး"],
[null,"ဒါဆို ငါတို့ မိသားစုနာမည်တွေ မှတ်မိသေးလား","Backup ဘယ်လိုယူလဲ"],
[null,"ငါ့ဒိုင်စာရင်း ဘယ်နေရာမှာလဲ"],
[null,"လက်ရှိ ထိုးသားအရေအတွက် မရှာပေးနဲ့"],
[null,"ဒီနေ့ ဒိုင်ဆီက ရငွေ စုစုပေါင်း ဘယ်လောက်ရှိလဲ"],
["customers","ငါ့ App မှာ ထိုးသား ဘယ်နှစ်ယောက်ရှိလဲ"],
["agents","လက်ရှိ ဒိုင် ဘယ်နယောက် ရှိလဲကွာ"],
["both","အခု ထိုးသားနဲ့ ဒိုင် အရေအတွက် ဘယ်နှယောက်လဲ"],
[null,"ဒါဆို သီချင်းလေးဆိုပြပါလား","အရန်ဖိုင်က ဘာလဲ"]]
for(const [i,[expected,q,...history]] of controls.entries()){
 if(history.length%2)history.push('OK')
 const {query,scope}=contextPlan([...history,q].map((content,k)=>({role:k%2?'assistant':'user',content})))
 assert.equal(scope,expected)
 assert.equal(!!query,[2,3,11].includes(i))
}
console.log(controls.length,"controls verified")
NODE
```

</details>

<details>
<summary>Reproduce both v15 statement handoff sequences</summary>

```sh
cd experiments/cherry-cloud-gateway/lite
node build-knowledge.mjs
node --input-type=module <<'NODE'
import assert from 'node:assert/strict'
import {createLite} from './chat.mjs'
import {createSearch} from './search.mjs'
import {chunks,index} from './knowledge.generated.mjs'
const secret='a'.repeat(64), env={CHERRY_LITE_ENABLED:'true',FREE_ACCOUNTS_CONFIRMED:'true',
 DEV_GATEWAY_ENABLED:'true',CHERRY_APP_SECRET:secret,CHERRY_NATIVE_GRANT_SECRET:'b'.repeat(64)}
const search=createSearch(chunks,index)
const frame=(delta,finish_reason=null)=>'data: '+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+'\n\n'
const stream=frame({content:'OK'})+frame({},'stop')+'data: [DONE]\n\n'
const continuity={active:'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',previous:null,memory:[],limit:6000}

import {cherryInstruction} from './context.mjs'
const call=(id,name,args)=>frame({tool_calls:[{index:0,id,type:'function',function:{name,arguments:JSON.stringify(args)}}]})+frame({},'tool_calls')+'data: [DONE]\n\n'
const base={agentId:'7',customerId:'12',start:'2026-12-01',end:'2026-12-31'}
const one={...base,start:base.end,session:'MORNING'}
const empty={...base,start:'2026-12-02',end:'2026-12-02'}
const matrix=[
 ['ဒီဇင်ဘာ ၂၀၂၆ တစ်လလုံးအတွက် ဒိုင် က နဲ့ ထိုးသား ခ ရဲ့ ရှင်းတမ်းပြပါ။',base,[3,2,'750','350','150','12250','11900']],
 ['မနက်ပွဲချည်းကော။',{...base,session:'MORNING'},[2,2,'350','350','150','12250','11900']],
 ['ဒါဆို ညနေပွဲတွေပဲ ပြပါ။',{...base,session:'EVENING'},[1,0,'400','0',null,null,null]],
 ['၃၁ ရက်မနက် တစ်ပွဲကိုပဲ ကြည့်ပေးပါ။',one,[1,1,'200','200','0','0','-200']],
 ['၂ ရက်နေ့ မနက်ရော ညနေပါ ပြပေးပါ။',empty,[0,0,'0','0',null,null,null]],
 ['ဒီဇင်ဘာ တစ်လလုံး ပြန်စစ်ပေးပါ။',base,null]
]
for(const preference of ['gemma','groq']){
 const messages=[]
 for(const [q,action,values] of matrix){
  messages.push({role:'user',content:q})
  const body={version:15,requestId:crypto.randomUUID(),preference,deep:false,continuity,messages}
  const script=[call('a','read_directory_identity',{kind:'agent',name:'က'}),
   call('b','read_directory_identity',{kind:'customer',name:'ခ'}),
   call('c','read_customer_statement',action),stream]
  const calls=[]
  const ask=createLite({env,search,open:async(provider,p)=>{
   assert.equal(provider,preference==='gemma'?'cloudflare':'groq')
   calls.push(p)
   return new Response(script.shift()).body
  }})
  async function send(extra={}){
   const res=await ask(new Request('https://dev.example/v1/lite/chat',{method:'POST',
    headers:{Authorization:'Bearer '+secret,'Content-Type':'application/json'},body:JSON.stringify({...body,...extra})}))
   assert.equal(res.status,200)
   return (await res.text()).trim().split('\n\n').map(s=>JSON.parse(s.slice(6))).at(-1)
  }
  const a=await send()
  assert.equal(a.scope,'directory_identity')
  const b=await send({grant:a.grant,nativeResult:{scope:a.scope,status:'ok',kind:'agent',observedAt:101,matchCount:1,matches:[{id:'7',name:'က'}]}})
  assert.equal(b.scope,'directory_identity')
  const c=await send({grant:b.grant,nativeResult:{scope:b.scope,status:'ok',kind:'customer',observedAt:102,matchCount:1,matches:[{id:'12',name:'ခ',agentId:'2',agentName:'ဂ'}]}})
  assert.equal(c.scope,'customer_statement')
  assert.deepEqual(c.action,action)
  const [draws,completed,stake,completedStake,winningStake,payout,customerWinLoss]=values??[]
  const result=values?{scope:c.scope,status:'ok',action,observedAt:103,draws,completed,pending:draws-completed,stake,completedStake,winningStake,payout,customerWinLoss}:{scope:c.scope,status:'unavailable'}
  const last=await send({grant:c.grant,nativeResult:result})
  assert.equal(last.status,'complete')
  assert.equal(calls.length,4)
  assert.ok(calls.every(p=>p.messages[0].content.startsWith(cherryInstruction)))
  assert.deepEqual(JSON.parse(calls.at(-1).messages.at(-1).content),result)
  messages.push({role:'assistant',content:'OK'})
 }
 console.log(preference,matrix.length,'verified handoffs')
}
NODE
```

</details>
