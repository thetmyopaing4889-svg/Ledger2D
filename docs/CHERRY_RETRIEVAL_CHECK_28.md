# Cherry · Preview 28 offline evidence check

2026-12-18 · [Candidate](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/db62d311df898e4c344b9188eeff221d73e988bb) · [Progress](CHERRY_AI_PROGRESS.md) · [Source walkthroughs](CHERRY_APP_WORKFLOWS_MM.md)

မေးခွန်း ၇၂ ခုကို Gemma နဲ့ GPT-OSS လမ်းကြောင်းနှစ်ခု၊ v3 နဲ့ v15 နှစ်မျိုးစလုံးမှာ စမ်းထားတယ်။ အကြိမ် ၂၈၈ လုံးမှာ မေးခွန်းနဲ့ဆိုင်တဲ့ သတ်မှတ်စာကြောင်းက Model ဆီ ပို့မယ့် အချက်အလက်ထဲ ပါလာတယ်။ Model အစစ်ကို မခေါ်ရသေးတာကြောင့် အဖြေမှန်တယ်လို့ မဆိုနိုင်သေးဘူး။ မေးခွန်းတစ်ခုအတွက် ပေးရတဲ့ အချက်အလက် ပျမ်းမျှပမာဏလည်း တိုးလာတယ်။

## What changed

| Question set | Before this work | Preview 27 | Preview 28 |
| --- | ---: | ---: | ---: |
| [32 single turns](CHERRY_RETRIEVAL_CHECK_26.md) | 9 | 32 | 32 |
| [12 single turns + 12 follow-ups](CHERRY_WORKFLOW_EVIDENCE_26.md) | 2 | 24 | 24 |
| [16 further questions](CHERRY_RETRIEVAL_FOLLOWUPS_27.md) | 2 | 15 | 16 |

One point means that a particular preselected line was in the initial evidence. The [starting planner](https://github.com/thetmyopaing4889-svg/Ledger2D/tree/dade6fee57b552935db9eb996678b9bceae5ebb7) and the candidate used the same 53 pinned documents and 637 chunks. The last 16 prompts were written after Preview 27, then replayed on the earlier planner. Only the first run on Preview 27 was independent of tuning. The 10 original and 8 additional controls passed on Preview 28. They are separate from the 72 evidence questions.

## Request-level verification

The four combinations of protocol and provider preference each gave the same distribution. The target appeared first 45 times, second 18 times, third 8 times and fourth once. Each request reached the selected mock provider once. No automatic native read occurred for these 72 help prompts. Each excerpt matched the existing corpus by document, range and text. The unchanged shared instructions and model-led follow-up tools still govern the answer.

Across these 72 help questions, the average serialized knowledge object grew from **1,550 to 4,101 UTF-8 bytes**. Mean excerpt text increased from 1,323 to 3,390 JavaScript string units. The earlier planner skipped many lookups. Both averages include zeros for those questions. The candidate peaked at 3,600 excerpt units and 4,799 bytes including metadata and JSON encoding. This measures the evidence object alone. There is no provider token, latency, answer verification or billing observation here.

### What the next review should check

- **Grounding.** Read the entire answer against the source and all relevant conditions. A selected line does not guarantee that supporting details were also included. Some extra excerpts can be off-topic. In particular, the Viber preview question also received an Analysis excerpt.
- **Package and UI.** Ask which form appears in the installed variant. The 2205 corpus cannot by itself establish that Preview 26–28 uses the single-entry form. Do not assume direct batch entry or automatic receipt recovery on the preview. Verify the Home button ရလဒ် separately from the page title ထီပေါက်စဉ်. Review source and corpus versioning before adding branch-specific guidance.
- **Finance.** A stale net cannot be invented as zero. Distinguish Home gross, confirmed rebate and the saved agent report field. A customer report omits commission. Confirm the selected person again after changing agents. For a saved image with a failed rebate commit, review the operation before retrying.
- **Time.** Test noon, 12:01 and 16:30 as distinct contexts. Do not derive edit authority or effective rates from a displayed default.
- **Context.** Test new Burmese spellings, unrelated personal questions, corrections after multiple turns, and ambiguous references. An adjacent topic hint is deliberately limited. It is not long-term memory. A permission or a real device result must never come from a hint.
- **Size.** Measure whether a smaller set of relevant passages preserves the evidence required for multi-part answers before changing the existing budget. Keep both routes and the full instruction. Evaluate fresh questions separately from these fixtures.

## Reproduction

Run from the repository root on the feature branch with the Preview 28 code and this note. This reads only the JSON arrays in the three frozen Markdown scripts. The stub returns a fixed acknowledgement. No credentials, network inference, phone state or deployment are required. For each protocol and preference the first rank bucket counts missing targets, followed by ranks 1–4. The two size values are rounded mean and maximum.

```sh
cd experiments/cherry-cloud-gateway/lite
node build-knowledge.mjs
node --input-type=module <<'NODE'
import fs from 'node:fs'
import assert from 'node:assert/strict'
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
  const hits=JSON.parse(json).evidence
  for(const h of hits)assert.ok(chunks.some(c=>c.doc===h.doc&&c.text===h.text&&c.lines.join()===h.lines.join()))
  const size=hits.reduce((sum,h)=>sum+h.text.length,0)
  assert.ok(hits.length<=4&&size<=3600)
  const pos=hits.findIndex(h=>h.doc===doc&&h.lines[0]<=line&&line<=h.lines[1])+1
  assert.ok(pos>0,doc+" "+line)
  rank[pos]++;chars.push(size);bytes.push(Buffer.byteLength(json))
 }
 const stats=a=>[Math.round(a.reduce((x,y)=>x+y,0)/a.length),Math.max(...a)]
 console.log({version,preference,rank,chars:stats(chars),bytes:stats(bytes)})
}
NODE
```
