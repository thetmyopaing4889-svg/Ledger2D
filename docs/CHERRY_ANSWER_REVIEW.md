# Cherry · Offline answer review

[Progress](CHERRY_AI_PROGRESS.md) · [Preview 28 baseline](CHERRY_RETRIEVAL_CHECK_28.md) · [Workflow guide](CHERRY_APP_WORKFLOWS_MM.md)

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
