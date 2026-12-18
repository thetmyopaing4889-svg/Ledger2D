# Cherry Preview 26 · User questions and evidence coverage

2026-12-18 · [Burmese walkthroughs](CHERRY_APP_WORKFLOWS_MM.md) · [Earlier 32 single turns](CHERRY_RETRIEVAL_CHECK_26.md) · [Progress](CHERRY_AI_PROGRESS.md)

မေးခွန်းအသစ် ၁၂ ခုနဲ့ စကားဆက်မေးခွန်း ၁၂ ခု စမ်းထားတယ်။ ကနဦးရှာဖွေမှုမှာ သတ်မှတ်ထားတဲ့ စာကြောင်းပါလာတာ ၂ ခု၊ ဖိုင်မှန်ပေမဲ့ အဲဒီစာကြောင်း မပါတာ ၁ ခု၊ တခြားဖိုင်တွေ ရတာ ၅ ခု၊ လုံးဝမရှာတာ ၁၆ ခု ရှိတယ်။ ဖိုင်နဲ့စာကြောင်း တိတိကျကျပေးလိုက်ရင် ၂၄ ခုလုံး ရှာတွေ့တယ်။ ဒါက ပထမဆုံး ပြန်ဖြေဖို့ ဘာအချက်အလက် ပေးလိုက်နိုင်လဲဆိုတာပဲ စစ်ထားတာပါ။ Cherry ရဲ့ နောက်ဆုံးအဖြေ မှားမှန်ကို မစစ်ရသေးဘူး။

“ဘယ်နားမှာ” ကို လူအရေအတွက် မေးတယ်လို့ နှစ်ခါ မှားယူတယ်။ ကြားမှာ ခေါင်းစဉ်ပြောင်းပြီးမှ “ဒါဆို” နဲ့ မေးတဲ့အခါ အရင် Backup အကြောင်း ပြန်ပါလာတာလည်း တစ်ခါ တွေ့တယ်။ အောက်က နမူနာတွေက စမ်းသပ်ဖို့ ဖန်တီးထားတဲ့ စာသားတွေပါ။

## Source to knowledge map

Use the [20-section guide](CHERRY_APP_WORKFLOWS_MM.md) for current implementation links, sample answers and related unit tests. The pinned 2205 corpus has 53 documents and 637 chunks. Each of these 42 targeted line references was reachable via direct lookup. They are starting points, not a completeness score. Sections 17–20 need separate, version-aware Preview evidence. A developer note does not enter the pinned corpus by itself.

| Guide | Evidence to combine | Scope and missing detail |
| --- | --- | --- |
| 01 | [backup-restore L18](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/backup-restore.md#L18), [L19](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/backup-restore.md#L19) | Pending rolls back, committed retries cleanup. Do not equate onboarding with recovery. |
| 02 | [workflow-home-navigation L13](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-home-navigation.md#L13) · [database-context L15](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/database-context.md#L15) | Local week paging and stored owner IDs are separate facts. Historical owner queries need the entry's saved agent. |
| 03 | [database-context L45](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/database-context.md#L45), [L46](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/database-context.md#L46), [L47](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/database-context.md#L47) | Retrieve together. Device default, entry cutoff and rate session differ at noon and 16:30. |
| 04 | [database-context L52](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/database-context.md#L52), [L53](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/database-context.md#L53) | Separate an ordinary profile update from a rate change. Use the effective draw, including selected-draw corrections. |
| 05 | [workflow-entry-import L8](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-entry-import.md#L8) · [quick-entry L10](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/quick-entry.md#L10) | **Package gap.** Supported variants are mentioned. These lines cannot establish that Preview 26 uses the direct batch screen. Check the branch gate in guide §05. |
| 06 | [workflow-entry-import L42](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-entry-import.md#L42) · [quick-entry L11](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/quick-entry.md#L11) | Existing drafts also move on confirmed mismatch. A reviewed hand-off still needs final save. Treat the chat name as a label. |
| 07 | [quick-entry L9](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/quick-entry.md#L9) · [financial-core L10](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/financial-core.md#L10), [L14](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/financial-core.md#L14) | Combine customer and agent limits with the existing-digit edit exception. Do not double-count the original. |
| 08 | [workflow-home-navigation L27](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-home-navigation.md#L27) · [app-workflows L70](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/app-workflows.md#L70) · [financial-core L19](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/financial-core.md#L19) · [statement-dashboard L14](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/statement-dashboard.md#L14) | Four facts need different excerpts. Page selection, detail path, invalid net and report source. Prefer the visible label အသားတင်ရငွေ. Do not relabel report fields. |
| 09 | [app-workflows L65](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/app-workflows.md#L65) · [workflow-profile-export L29](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-profile-export.md#L29), [L31](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-profile-export.md#L31) · [statement-dashboard L8](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/statement-dashboard.md#L8) | DAY with both sessions for the customer report. The export path scopes one customer and handles partial success. Supplement with the effective WEEK filter in guide §09. |
| 10 | [app-workflows L25](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/app-workflows.md#L25) · [workflow-live-result-calendar L25](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-live-result-calendar.md#L25), [L37](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-live-result-calendar.md#L37) | **Label mismatch.** The pinned path starts with ထီပေါက်စဉ်. The Home button is ရလဒ် and the destination title is ထီပေါက်စဉ်. A displayed digit alone cannot settle a draw. |
| 11 | [workflow-settings-recovery L12](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-settings-recovery.md#L12) · [history-recovery L8](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/history-recovery.md#L8), [L12](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/history-recovery.md#L12), [L13](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/history-recovery.md#L13) | Use button text plus bootstrap and later repair semantics. Success can leave unresolved slots. |
| 12 | [workflow-analysis-research-better-data L8](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-analysis-research-better-data.md#L8), [L10](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-analysis-research-better-data.md#L10), [L15](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-analysis-research-better-data.md#L15) | Analysis uses the selected target. Research owns separate state and uses the native default cutoff. |
| 13 | [analysis-research L30](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/analysis-research.md#L30) | Missing open draws are not skipped. Use the screen code in guide §13 for rolling preset bounds. |
| 14 | [better-data L16](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/better-data.md#L16) · [workflow-analysis-research-better-data L33](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/workflow-analysis-research-better-data.md#L33) | Prospective snapshot and explicit math choice. A missing archive is not zero performance. |
| 15 | [better-data L7](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/better-data.md#L7) · [analysis-research L11](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/analysis-research.md#L11) | Distinguish strict Cherry projection from the shared historical merge when values disagree. |
| 16 | [backup-restore L7](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/backup-restore.md#L7), [L18](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/backup-restore.md#L18) · [final-audit-checkpoint-c2 L14](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/docs/cherry-knowledge-2205/final-audit-checkpoint-c2.md#L14) | Replacement, photo version and rollback are related. Do not promise transport of newer AI data. |
| 17 | Preview source only | Preview gate and negotiated capabilities. Use LedgerNav and CherryAiClient. |
| 18 | Preview source only | Chat archive, explicit memory and loading a draft are separate actions. Use CherryChatArchive and CherryAiScreen. |
| 19 | Preview source only | A reply is not a write receipt. Check the negotiated version, one valid preview, confirmation and local result. |
| 20 | Preview source only | Diagnostics is available after a receipt exists. Use CherryDiagnostic and the copy action in CherryAiScreen. |

## New offline baseline

Frozen against [the source revision](https://github.com/thetmyopaing4889-svg/Ledger2D/tree/ce834cb96e7e06a77804be03ead993f1056ecefe) before changing retrieval. Each standalone question and its matching follow-up start in separate conversations. Follow-ups use a prior user statement and a neutral assistant reply. Targets were selected before running the probe. Each target is one relevant detail. Equivalent passages, later model searches and device reads are outside this metric. Do not combine percentages with the earlier set or infer answer accuracy.

- **line** means a returned chunk covered the selected line. **doc** means only a different part of the same document appeared. **other** means the requested document was absent from the search results. **none** means there was no initial search request.
- Standalone runs produced one line, one other and ten none. Follow-ups produced one line, one doc, four other and six none. All 24 targeted document and line lookups reached the selected text.
- Example 3 found statement-dashboard lines 7–13 and 1–5 but omitted the critical saved commission caveat at line 14. In example 9 the standalone All Clear question found the right excerpt. Replacing the follow-up with the broad topic Quick Entry lost that excerpt.

| ID | Standalone | Alone | Follow-up | Follow-up topic | Target |
| --- | --- | --- | --- | --- | --- |
| 1 | အသားတင်ကော်မရှင်ကတ်မှာ ပြန်စစ်လို့ ပေါ်နေတာ သုညလား | none | none | — | workflow-home-navigation L27 |
| 2 | ပြန်ပေးငွေ အတည်ပြုပြီး ထိုးငွေပြင်ရင် အသားတင်ကို ယုံလို့ရသေးလား | none | none | — | financial-core L19 |
| 3 | ဒိုင်အစီရင်ခံစာက ကော်မရှင်ဟာ ပြန်ပေးငွေနုတ်ပြီးသားလား | none | doc | statement | statement-dashboard L14 |
| 4 | သောကြာညနေ လေးနာရီခွဲမှာ အသစ်ဖွင့်ရင် ဘယ်ပွဲကို ရွေးပေးလဲ | none | none | — | database-context L45 |
| 5 | နေ့လယ် ဆယ့်နှစ်တိတိမှာ မနက်ပွဲ စာထပ်သွင်းလို့ ရဦးမလား | none | other | Quick Entry | database-context L46 |
| 6 | အလုပ်ဆင်းချိန် ညနေငါးနာရီမှာ နှုန်းပြင်ရင် လက်ရှိပွဲက ဘာလဲ | none | none | — | database-context L47 |
| 7 | Home က မြှားနဲ့ ရှေ့တစ်ပတ်ကို ရွှေ့ရင် အလုပ်လုပ်တဲ့ ရက်ပါပြောင်းလား | none | none | — | workflow-home-navigation L13 |
| 8 | ဆက်တင်ထဲမှာ အမြဲသုံးမယ့် ထိုးသားကို ဘာလို့ရွေးမရတာလဲ | none | other | — | workflow-settings-recovery L7 |
| 9 | Input Box မှာ All Clear နှိပ်တာ သိမ်းပြီးသားစာရင်းပါ ပျက်လား | line | other | Quick Entry | workflow-entry-import L20 |
| 10 | JPEG ပုံသိမ်းပြီး ပြန်ပေးငွေ မသိမ်းနိုင်ဘူးလို့ပြရင် ထပ်ထုတ်ရမလား | none | other | statement | workflow-profile-export L31 |
| 11 | Analysis က ရက်ပြောင်းရင် Research ရဲ့ ဖြတ်မှတ်ပါ လိုက်ပြောင်းလား | none | none | — | workflow-analysis-research-better-data L15 |
| 12 | သုံးပြီးသား ရက်ဟောင်းတချို့မှာ ပေါက်ဂဏန်း လိုနေတယ် နောက်တစ်ခါဖြည့်ရင် ပြန်စစ်လား | other | line | History Result Update | history-recovery L12 |

## Controls and failure analysis

[Planner](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/experiments/cherry-cloud-gateway/lite/context.mjs#L12-L27) · [Protocol flags](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/experiments/cherry-cloud-gateway/lite/chat.mjs#L109-L124) · [Handoff and prefetch](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/experiments/cherry-cloud-gateway/lite/chat.mjs#L199-L205)

| Control | Expected | Observed |
| --- | --- | --- |
| 1–2 greeting, personal memory | No directory count or app search | Both clear |
| 3–4 location requests using ဘယ်နားမှာ | No count. Look up the relevant screen | agents and customers respectively, no search |
| 5–7 actual directory counts | agents, customers, both | All three matched |
| 8 real stake question | No directory count | Clear. A device result would still be needed |
| 9 assistant alone introduced Quick Entry | No inherited topic | Clear |
| 10 unrelated user turn after Backup | No inherited topic | Reused backup restore |

The count matcher accepts the prefix ဘယ်န inside ဘယ်နား. The previous-topic search can skip an intervening unrelated user turn. Only a subset of older protocol requests can enter the automatic count handoff. Versions 7–15 use the agent path. A planner scope is not proof that a read ran. The probe never calls the phone, a provider or Dev.

### Next change to evaluate

1. Distinguish navigation from literal directory counts. Preserve colloquial count wording and all three genuine scopes. Drop stale topics after a subject change and never use an assistant guess to establish a subject.
2. Preserve the new wording when adding a related prior topic. Check commission card versus saved report commission, the noon cutoff versus the default draw, and the native route labels together. Keep the current evidence budget and model-led follow-up tools. Do not use a question-to-answer table.
3. Review package-specific evidence separately before changing corpus pins. Retest both frozen sets, then new unseen wording. Evaluate actual answer quality and phone behavior as separate steps. Leave Smart Import deferred.

## Reproduction

Run in a clean checkout of the pinned revision with Node. The build verifies the document and chunk hashes and writes the local generated knowledge module. The script prints the exact target matches, references, selected topics and control scopes. It fails if any direct target disappears.

```sh
cd experiments/cherry-cloud-gateway/lite
node build-knowledge.mjs
node --input-type=module <<'NODE'
import {contextPlan} from "./context.mjs"
import {createSearch} from "./search.mjs"
import {chunks,index} from "./knowledge.generated.mjs"
const search=createSearch(chunks,index)
const pairs=[["workflow-home-navigation",27,"အသားတင်ကော်မရှင်ကတ်မှာ ပြန်စစ်လို့ ပေါ်နေတာ သုညလား","Home က ကော်မရှင်ကတ်ကို ကြည့်နေတာ","အဲဒီမှာ ပြန်စစ်လို့ ပြရင် ငွေမရှိဘူးလား"],
["financial-core",19,"ပြန်ပေးငွေ အတည်ပြုပြီး ထိုးငွေပြင်ရင် အသားတင်ကို ယုံလို့ရသေးလား","ထိုးသားကို ကော်မရှင်ပြန်ပေးဖို့ အတည်ပြုခဲ့တယ်","ဒါဆို ထိုးငွေပြင်လိုက်ရင် အရင်အသားတင်ကော"],
["statement-dashboard",14,"ဒိုင်အစီရင်ခံစာက ကော်မရှင်ဟာ ပြန်ပေးငွေနုတ်ပြီးသားလား","ဒိုင်ရဲ့ ရှင်းတမ်းကို ဖွင့်ထားတယ်","အဲဒီ ကော်မရှင်က Home က အသားတင်နဲ့ တူသလား"],
["database-context",45,"သောကြာညနေ လေးနာရီခွဲမှာ အသစ်ဖွင့်ရင် ဘယ်ပွဲကို ရွေးပေးလဲ","App စဖွင့်ချိန် ရက်နဲ့အကြိမ် အလိုအလျောက် ရွေးပုံ ပြောပြပါ","ဒါဆို ညနေ ၄ ခွဲနောက်ပိုင်းကော"],
["database-context",46,"နေ့လယ် ဆယ့်နှစ်တိတိမှာ မနက်ပွဲ စာထပ်သွင်းလို့ ရဦးမလား","အမြန်စာရင်းသွင်းတာ မနက်ပွဲ ရွေးထားတယ်","ဒါဆို ၁၂ တိတိမှာ လက်ခံသေးလား"],
["database-context",47,"အလုပ်ဆင်းချိန် ညနေငါးနာရီမှာ နှုန်းပြင်ရင် လက်ရှိပွဲက ဘာလဲ","ဒိုင်နှုန်းပြင်တဲ့အခါ လက်ရှိအကြိမ် သတ်မှတ်ပုံ သိချင်တယ်","ဒါဆို တနင်္လာ ညနေ ၅ နာရီမှာကော"],
["workflow-home-navigation",13,"Home က မြှားနဲ့ ရှေ့တစ်ပတ်ကို ရွှေ့ရင် အလုပ်လုပ်တဲ့ ရက်ပါပြောင်းလား","Home မှာ အပတ်စဉ်ရလဒ်ကတ် ကြည့်နေတာ","အဲဒီမှာ ဘေးကို ပွတ်လိုက်ရင် ရွေးထားတဲ့ရက်ပါ ပြောင်းလား"],
["workflow-settings-recovery",7,"ဆက်တင်ထဲမှာ အမြဲသုံးမယ့် ထိုးသားကို ဘာလို့ရွေးမရတာလဲ","ဆက်တင်က အမြဲပြမယ့် ရွေးချယ်မှုတွေ ပြင်ချင်တယ်","အဲဒီမှာ ထိုးသားကို အရင်ရွေးလို့ ရမလား"],
["workflow-entry-import",20,"Input Box မှာ All Clear နှိပ်တာ သိမ်းပြီးသားစာရင်းပါ ပျက်လား","အမြန်စာရင်းသွင်းထဲက စာစောင်တွေ ရှင်းချင်တယ်","ဒါဆို အားလုံးဖျက်ရင် အရင်သိမ်းထားတာကော"],
["workflow-profile-export",31,"JPEG ပုံသိမ်းပြီး ပြန်ပေးငွေ မသိမ်းနိုင်ဘူးလို့ပြရင် ထပ်ထုတ်ရမလား","ထိုးသား ရှင်းတမ်းကို ပုံထုတ်လိုက်ပြီ","အဲဒါ ပုံရပြီး ပြန်ပေးငွေ မသိမ်းနိုင်ဘူးတဲ့ ထပ်လုပ်ရမလား"],
["workflow-analysis-research-better-data",15,"Analysis က ရက်ပြောင်းရင် Research ရဲ့ ဖြတ်မှတ်ပါ လိုက်ပြောင်းလား","2D Analysis မှာ ရည်ညွှန်းရက်ပြောင်းထားတယ်","ဒါဆို လေ့လာရန်ဘက်မှာလည်း အဲဒီရက်ပဲလား"],
["history-recovery",12,"သုံးပြီးသား ရက်ဟောင်းတချို့မှာ ပေါက်ဂဏန်း လိုနေတယ် နောက်တစ်ခါဖြည့်ရင် ပြန်စစ်လား","အတိတ်ရလဒ် အပ်ဒိတ် အရင်က တစ်ခေါက်လုပ်ပြီးပြီ","ဒါဆို အရင်သုံးခဲ့တဲ့ ရက်ဟောင်းတွေရော ပြန်ရှာပေးလား"]]
const controls=[[null,"မင်္ဂလာပါ ချယ်ရီ"],
[null,"ငါမှတ်ထားခိုင်းတဲ့ မိသားစုအကြောင်း မှတ်မိလား"],
[null,"ငါ့ App ထဲမှာ ဒိုင်ကော်မရှင် ဘယ်နားမှာ ကြည့်ရမလဲ"],
[null,"ငါ့ App မှာ ထိုးသားစာရင်း ဘယ်နားမှာ ရှာရမလဲ"],
["agents","လက်ရှိ ဒိုင်ဘယ်နှယောက်ရှိလဲ"],
["customers","ငါ့ App ထဲမှာ ထိုးသား ဘယ်နှယောက်ရှိလဲ"],
["both","အခု ဒိုင်နဲ့ ထိုးသား ဘယ်နှယောက်ရှိလဲ"],
[null,"ဒီနေ့ ထိုးသားတွေရဲ့ စုစုပေါင်း ထိုးကြေး ဘယ်လောက်လဲ"],
[null,"အဲဒါ ဘာလဲ","နေကောင်းလား","Quick Entry"],
[null,"ဒါဆို အဲဒါ ဘာလဲ","Backup သိမ်းချင်တယ်","ရပါတယ်။","မနက်စာ ဘာစားရမလဲ","မုန့်ဟင်းခါး"]]
function run(turns){
 const plan=contextPlan(turns.map((content,i)=>({role:i%2?"assistant":"user",content})))
 const hits=plan.query?search({query:plan.query}):[]
 return {plan,hits}
}
const pairsResult=pairs.map(([doc,line,q,prior,next],i)=>{
 const exact=h=>h.doc===doc&&h.lines[0]<=line&&h.lines[1]>=line
 const attempts=[[q],[prior,"ဆက်မေးပါ။",next]].map(turns=>{
  const {plan,hits}=run(turns)
  const direct=search({query:turns.at(-1),document:doc,line}).some(exact)
  if(!direct)throw Error("Missing direct reference "+doc+" "+line)
  return {state:hits.some(exact)?"line":hits.some(h=>h.doc===doc)?"doc":!plan.query?"none":"other",scope:plan.scope,topic:plan.topic??null,refs:hits.map(h=>h.doc+"@"+h.lines.join("-"))}
 })
 return {id:i+1,attempts}
})
const checks=controls.map(([expected,q,...history],i)=>{
 const {plan}=run([...history,q])
 return {id:i+1,expected,scope:plan.scope,query:plan.query,topic:plan.topic??null}
})
console.log(JSON.stringify({pairsResult,checks}))
NODE
```
