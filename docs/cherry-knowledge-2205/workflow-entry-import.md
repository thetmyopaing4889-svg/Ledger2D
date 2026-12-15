# Quick Entry and Import workflow state reference — Build 2205

Status: D1 offline documentary audit of existing UI states and safety boundaries. Immutable baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255. No records entered, no capture started, no permission changes, no private chat access, no runtime tool implementation or new tests. Not an instruction set for placing wagers, enabling privileged access or automating capture. Native code is the sole authority for existing validation and persistence.

Sources: [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt) (DirectQuickEntryScreen, PreviewCard, lines 1419–1685), [DirectPremiumInputBox.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/DirectPremiumInputBox.kt), [DirectEntryJournal.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/DirectEntryJournal.kt), [DirectEntryBatchWriter.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt), [CherryImportAction.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryImportAction.kt), [ImportPermissionPolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/ImportPermissionPolicy.kt), [BatchActivity.java](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/debug/java/com/myanmar/cherrydirectcapture/BatchActivity.java). See [quick-entry.md](quick-entry.md), [import-boundary.md](import-boundary.md), [capture-review.md](capture-review.md), [import-permission-lifecycle.md](import-permission-lifecycle.md).

## Distinguish native stages
Quick Entry route delegates to DirectQuickEntryScreen in the current supported variants; legacy individual-entry/edit paths are separate. Direct form initializes from working/default scope only if no readable persisted form is available. Existing journal is loaded at entry and refreshed on resume. A read failure locks the form rather than silently clearing the file. Manual draft, imported review, pending native confirmation and actual saved receipt are distinct. Selected customer must belong to selected agent. Changing the agent in unlocked scope clears customer selection. Date/session/backdate flags are native scope, not implicit authorization. Imported drafts lock ordinary scope changes. No AI access to private draft text or permission state is granted here.

Input Box presents draft tabs, active draft and count summary, with existing status labels “အဆင်ပြေ”, “ပိတ်ဂဏန်း”, “စာရင်းအမှား”, “Limit ကျော်”, “မစစ်ရသေး”. State is not just tab color; unchecked/loading must not be described as valid. Draft addition and editing have native bounds. Preview is re-keyed by scope, draft contents, native revision and scope readiness; it is an advisory read, not a durable receipt. Native confirmation revalidates under the transaction; all entries and receipt are committed together. Failure to confirm is not permission to retry outside native token policy.

| Native state / visible label | Interpretation and preservation boundary |
|---|---|
| “ဒိုင်နှင့် ထိုးသား ရွေးပါ” | Scope not ready; no silent selection by similar name. |
| Preview progress / “မစစ်ရသေး” | Validation not completed. |
| “မပြည့်စုံသေးပါ” / native issues | Native parse or validation cannot confirm; retain actual error and original content. Do not invent corrected input, bypass restrictions or replace native calculation. |
| “စာရင်း ယာယီသိမ်း၍ မရပါ။” | Journal persistence failed; UI does not establish durable saved data. |
| “ယာယီစာရင်း ဖိုင်ကို မဖတ်နိုင်ပါ။ မူရင်းဖိုင်ကို မဖျက်ထားပါ။” | Journal read failure; native UI fails closed, preserves file. Do not recommend clearing app data. |
| “စာစောင် ဖယ်ရှားရန်” | Existing confirmation concerns an unsaved draft, not deletion of a saved record. |
| All Clear / “စာစောင်အားလုံး ဖျက်ရန်” | Native confirmation concerns unsaved Input Box drafts only; locked state prevents action. Not a ledger reset. |
| Saving | Back handling is blocked during save; no duplicate request or success claim. |
| “ယခင်အတည်ပြုချက် ရလဒ်ကို ပြန်ရယူရန်…” | Outstanding native token; outcome must be reconciled by existing receipt path, not a fresh duplicate write. |
| “စာရင်းသွင်းပြီးပါပြီ” | UI received native receipt IDs and reset draft persisted successfully; count refers to saved entries. No general inference from a preview or confirmation tap alone. |

If native save returns but journal clearing fails, UI reports recovery of saved result. If an exception occurs, native UI clears save token only after positively checking no receipt exists; otherwise the immutable retry token remains. This is an idempotency boundary, not a guarantee of unlimited retries or authority to replay requests. D1 must not expose a write, retry, import or capture action.

## Import permission and review status
ImportPermissionPolicy distinguishes DISABLED, CONNECTING, READY and UNKNOWN; red icon can represent a special grant or connecting state, not just readiness. Only READY allows reveal of supported installed source options. Existing action has bounded foreground checking and ignores repeated busy taps; on resume refreshes status, on pause cancels its pending UI check and closes popup/dialog. Unknown means status could not be established. Existing setup/recovery are user-controlled UI paths; no AI instructions for privileged setup, credentials, automatic re-enabling or bypassing Android consent. A resume token is not a fresh authorization.

| Native state / message | Interpretation |
|---|---|
| White/red icon | Presentation of current snapshot; alone cannot prove accessibility readiness. |
| “အသုံးပြုခွင့် စစ်ဆေးနေသည်” | Checking; no claim of active capture. |
| “Import မရနိုင်သေးပါ။ ထပ်နှိပ်၍ စမ်းပါ။” | Native action unavailable; reason must not be guessed from color alone. |
| “Import ဖွင့်၍ မရပါ။ အသုံးပြုခွင့်နှင့် App ကို ပြန်စစ်ပါ။” | Launch failed; fresh token is cleared by existing UI if persistence succeeds. |
| “ယခင် Import ဆက်လုပ်ရန်” | Existing capture-token state; not evidence a new source is armed or saved. |
| Review with mixed chat names | Native confirmation blocked. Same displayed chat name is not sufficient identity proof. |
| Link / Media excluded | Locked media is not recoverable text selection. |
| Review uncertainty / legacy review | Existing explicit acknowledgment and stale snapshot validation; no automatic dedup or silent removal. |
| “Import ကို ပယ်ဖျက်မလား?” | Existing cancel confirmation concerns capture/review and journal capture state, not saved ledger records. |

The current source review requires eligible stopped content and a valid name/scope, rejects mixed chats and rechecks snapshot freshness before handing off reviewed data. Messenger review has separate structure and acknowledgment rules from Viber; do not treat them as interchangeable. Hand-off is not a saved record. Following hand-off, DirectQuickEntryScreen shows “ဒိုင်နှင့် ထိုးသား အတည်ပြုရန်” with reviewed chat/count/date/session and existing scope. A mismatch dialog explicitly states that existing Input Box drafts would also move to the newly chosen scope. This is an owner decision, not a silent remapping by a model. Dismissal of reviewed import clears capture/review state according to existing native path; no ledger deletion. Native journal persistence and later preview/receipt are separate stages. Do not create an AI interface to capture another app, perform privileged setup, or submit financial entries.

## Open
Complete capture source bodies and exact device behavior, merged permissions, failure-injection tests, actual UI state and owner acceptance remain open. Existing source references document the native design, not a newly executed validation. No original app, database, permissions or runtime changed.
