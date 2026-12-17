# Cherry AI workflow study and answer sources

2026-12-17 · [Source snapshot](https://github.com/thetmyopaing4889-svg/Ledger2D/tree/2bfb224497dc3424086f362cda3d100260bd7d69) · [Progress and next action](CHERRY_AI_PROGRESS.md)

**First source walkthrough completed on 2026-12-17.** Read the [Burmese workflow guide](CHERRY_APP_WORKFLOWS_MM.md) for the 20 areas and the [32-query retrieval check](CHERRY_RETRIEVAL_CHECK_26.md) for the baseline and reproduction script. This developer documentation does not automatically enter the runtime index.

## How an answer is produced

- The [Android client](../app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt) negotiates available features. The [Gateway](../experiments/cherry-cloud-gateway/lite/chat.mjs) assembles the question, conversation, enabled notes, shared instructions and relevant evidence. The model generates the wording and may request additional supported lookups. No general GitHub or source-file reader is registered in the [tool list](../experiments/cherry-cloud-gateway/lite/agent-loop.mjs).
- The [knowledge builder](../experiments/cherry-cloud-gateway/lite/build-knowledge.mjs) packages versioned Build 2205 study documents. Rechecked 53 file pins and 637 excerpt hashes against the generated text. This count includes inventories and review notes. It does not measure coverage or accuracy. New code, handover entries and this study do not automatically enter that index.
- [Topic selection](../experiments/cherry-cloud-gateway/lite/context.mjs) can prepare an initial query. [Search](../experiments/cherry-cloud-gateway/lite/search.mjs) ranks words and Myanmar text fragments, with document and line hints. One search can return up to four excerpts within 3,600 JavaScript string units. An additional tool lookup can supply different evidence.
- For current phone records the model needs a negotiated native tool and its verified result. A natural-language answer or prior conversation alone cannot establish a current total or a successful write. The active Dev Worker checked on this date supported up to v3. The v15 candidate in Preview 26 includes the customer statement. Its presence on the branch does not activate that capability on Dev.

## Reproducible retrieval observations

Run from `experiments/cherry-cloud-gateway/lite` on the snapshot above with generated knowledge available. This probes initial retrieval and an explicit source lookup, without a model call or device data.

```sh
node --input-type=module <<'NODE'
import {contextPlan} from "./context.mjs"
import {createSearch} from "./search.mjs"
import {chunks,index} from "./knowledge.generated.mjs"
const search=createSearch(chunks,index)
const refs=hits=>hits.map(h=>[h.doc,h.lines])
for (const content of ["ဒိုင်စာရင်းရှင်းတမ်းမှာ ပြထားတဲ့ ကော်မရှင်က အသားတင်လား","အသားတင်ကော်မရှင်ကို ဘယ်နားမှာ ကြည့်ရမလဲ","ငါ့ App ထဲမှာ ဒိုင်ဘယ်နှယောက်ရှိလဲ"]) {
 const plan=contextPlan([{role:"user",content}])
 console.log(content,plan,plan.query?refs(search({query:plan.query})):[])
}
console.log(refs(search({query:"commission",document:"statement-dashboard",line:14})))
NODE
```

1. The report question prefetched four [statement excerpts](cherry-knowledge-2205/statement-dashboard.md) ending at line 13 or earlier. The explicit line 14 search returned lines 14–16 with the crucial saved-versus-net warning.
2. The net commission navigation question generated no automatic query. The model can still request a search. Test Burmese paraphrases, required evidence and the actual answer separately.
3. The count question selected the agents scope. A scope identifies a possible read, never the count itself.

## Study checklist

These are 20 study areas grouped by user task and underlying services. The linked source paths were checked at the snapshot. A listed task is an investigation prompt. For each one, document the actual opening route, visible choices, data and business rules, result or failure state, tests and unresolved questions in the progress log. Keep owner-reported practice separate from source inference. Smart Import stays deferred.

| Area | What to trace | Starting files |
| --- | --- | --- |
| App စဖွင့်ချိန်နဲ့ build မျိုးကွဲများ | Which build starts, where does setup stop, and when is the main app ready? | [LedgerApplication.kt](../app/src/main/java/com/myanmar/ledger2d/LedgerApplication.kt) · [LedgerNav.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt) |
| Room ဒေတာနဲ့ အမှတ်အသားများ | Which recorded IDs define a historical entry after a transfer or rename? | [LedgerDatabase.kt](../app/src/main/java/com/myanmar/ledger2d/core/database/LedgerDatabase.kt) · [Entities.kt](../app/src/main/java/com/myanmar/ledger2d/core/database/Entities.kt) |
| Home၊ ရက်နဲ့ အကြိမ်ရွေးချယ်မှု | Compare selected date and session with the device clock, closed days and rollover. | [DrawSchedule.kt](../app/src/main/java/com/myanmar/ledger2d/core/domain/DrawSchedule.kt) · [WorkingContext.kt](../app/src/main/java/com/myanmar/ledger2d/core/design/WorkingContext.kt) |
| ဒိုင်နဲ့ ထိုးသား အချက်အလက် | Trace name collisions, edits and customer transfers. Separate display name from identity. | [LedgerViewModel.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt) · [ProfilePhotoTransaction.kt](../app/src/main/java/com/myanmar/ledger2d/core/profile/ProfilePhotoTransaction.kt) |
| Quick Entry နဲ့ စာကြောင်းဖတ်စနစ် | Follow a typed line through parsing, preview, rejection, confirmation and receipt. | [BetEntryControls.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/BetEntryControls.kt) · [BetEngine.kt](../app/src/main/java/com/myanmar/ledger2d/core/domain/BetEngine.kt) |
| Viber / Messenger မှ စာသွင်းခြင်း | Deferred. Preserve manual selection. A chat title alone cannot identify the target customer. | [CherryImportAction.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/CherryImportAction.kt) · [DirectImportPlatform.kt](../app/src/debug/java/com/myanmar/cherrydirectcapture/DirectImportPlatform.kt) |
| Limit၊ ပိတ်ဂဏန်းနဲ့ ပြင်ဆင်မှု | Check entry edits near limits and how prior amounts, exclusions and blocked digits affect validation. | [SessionScopedLimitValidator.kt](../app/src/main/java/com/myanmar/ledger2d/core/domain/SessionScopedLimitValidator.kt) · [DirectEntryBatchWriter.kt](../app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt) |
| ကော်မရှင်၊ နှုန်းထားနဲ့ Risk စာမျက်နှာ | Separate saved entry commission, confirmed rebate, net and stale rebate states. See progress step 11. | [Repositories.kt](../app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt) · [Daos.kt](../app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt) |
| အစီရင်ခံစာ၊ ဘောက်ချာနဲ့ စာရင်းရှင်းတမ်း | Separate on-screen totals, saved results, pending draws, direction of amounts due and export. See steps 08–11. | [DashboardScreens.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/DashboardScreens.kt) · [AgentStatement.kt](../app/src/main/java/com/myanmar/ledger2d/core/domain/AgentStatement.kt) |
| LIVE၊ SET နဲ့ နောက်ခံအလုပ် | Distinguish what is on screen, cached values and a saved operational winner. | [LiveSchedulePolicy.kt](../app/src/main/java/com/myanmar/ledger2d/feature/live/LiveSchedulePolicy.kt) · [SetMorningUiDisplayPolicy.kt](../app/src/main/java/com/myanmar/ledger2d/feature/live/SetMorningUiDisplayPolicy.kt) |
| အတိတ်ရလဒ်ဖြည့်ခြင်းနဲ့ ပိတ်ရက် | Trace initial history import versus subsequent missing-result repair and closed days. | [HistoryUpdateRecovery.kt](../app/src/main/java/com/myanmar/ledger2d/core/repository/HistoryUpdateRecovery.kt) · [CherryNativeRead.kt](../app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryNativeRead.kt) |
| 2D Analysis နဲ့ အနှစ်ချုပ် | Check the selected draw and which earlier results each analysis is allowed to use. | [Historical2DTimelineScreen.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/Historical2DTimelineScreen.kt) · [TwoDAnalysisEngine.kt](../app/src/main/java/com/myanmar/ledger2d/core/domain/TwoDAnalysisEngine.kt) |
| Research ရဲ့ မေးခွန်းနဲ့ အထောက်အထား | Identify the comparison group, unavailable evidence and what the displayed finding supports. | [Historical2DTimelineScreen.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/Historical2DTimelineScreen.kt) · [TwoDResearchLabScreen.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/TwoDResearchLabScreen.kt) |
| မူစာအုပ်နဲ့ အောင်ချက် | Trace a saved rule and its evidence to the result used to evaluate it. | [CherryLibrarySuccessBridge.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/CherryLibrarySuccessBridge.kt) · [CherrySuccessEngine.kt](../app/src/main/java/com/myanmar/ledger2d/core/domain/CherrySuccessEngine.kt) |
| Better Data နဲ့ Discovery | Check how the chosen date, history quality and recorded evaluation time change results. | [CherryVerifiedHistory.kt](../app/src/main/java/com/myanmar/ledger2d/core/domain/CherryVerifiedHistory.kt) · [CherryBetterDataScreen.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/CherryBetterDataScreen.kt) |
| Settings၊ အရန်သိမ်းခြင်းနဲ့ ပြန်ယူခြင်း | Follow backup validation, restore confirmation, failure recovery and restart. Use disposable fixtures. | [CherryBackupSettings.kt](../app/src/main/java/com/myanmar/ledger2d/feature/main/CherryBackupSettings.kt) · [CherryBackupManager.kt](../app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupManager.kt) |
| Cloudflare Gateway နဲ့ မော်ဒယ်ရွေးချယ်မှု | Compare the negotiated Dev version with the branch candidate and trace one provider request. | [cherry-ai-current-governing-decisions.md](../docs/cherry-ai-current-governing-decisions.md) · [CherryAiClient.kt](../app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt) |
| Cherry ရဲ့ စကားဝိုင်း၊ မှတ်ဉာဏ်နဲ့ စကားပြောပုံ | Trace active context, enabled notes and bounded history retrieval. See steps 02–07. | [CherryChatArchive.kt](../app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryChatArchive.kt) · [CherryContextBudget.kt](../app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryContextBudget.kt) |
| AI က လုပ်ဆောင်ချက်ရွေးခြင်းနဲ့ သိမ်းခွင့် | Separate registered capabilities, evidence, previews, local confirmation and durable receipts. | [agent-loop.mjs](../experiments/cherry-cloud-gateway/lite/agent-loop.mjs) · [CherryAiClient.kt](../app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt) |
| လက်ရှိ AI စာမျက်နှာနဲ့ အတည်ပြုထားတဲ့ UI အစီအစဉ် | Check the visible composer, history controls, diagnostics and recovery against the current UI. | [CherryAiScreen.kt](../app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt) · [CherryArchiveDialogs.kt](../app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryArchiveDialogs.kt) |
