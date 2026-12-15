# App usage workflow map — Build 2205

Status: D1 offline owner-guide draft, not a runtime action registry. Baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255. Cross-checked current navigation, Settings and ViewModel entry points and existing source-study chapters. This is a proposed organization of existing workflows; full individual screen body, actual device and owner-language validation remain open. No real data, permissions or actions invoked.

## Shared prerequisites and state
- Explain user goal and distinguish existing screen guidance from execution. Current D1 has no native AI read/write capability.
- Native working date/session, selected agent/customer IDs, explicit aggregate scope, confirmed result status and data revision are independent. Defaults are conveniences, not authorization or proof of current selected scope. Distinguish no records, pending, blocked and confirmed zero.
- Native preview, user confirmation and native commit receipt are separate. A preview is never a saved record. Do not bypass original validation, permission, or confirmation.
- Current navigation evidence: [LedgerNav.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt), [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt), [DashboardScreens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/DashboardScreens.kt), [LedgerViewModel.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt). Use the owner's existing UI only. These are documentary routes, not an AI allowlist.

## Setup and day-to-day use
| Owner goal | Existing user-facing workflow / boundary | Detail |
|---|---|---|
| Open app | Welcome when shown → Home; native working context initializes before navigation | settings-profile.md |
| Create or edit profile | Home add agent; add customer chooses agent first; list → info → edit for existing profile. Photo crop remains draft until native profile save | settings-profile.md, management-navigation.md |
| Default workspace | Home → Settings → Default workspace selection; agent before customer; changing agent clears default customer | settings-profile.md |
| Enter/review records | Home → Quick Entry; validate selected agent/customer/date/session, existing native input and preview, owner confirmation and saved receipt. No direct AI commit or invented values | quick-entry.md, myanmar-2d-parser.md |
| Review imported material | Quick Entry import → owner-controlled source/permission and capture → review → scoped native draft; review is not saved entry. No AI initiation of privileged setup or chat capture | import-boundary.md, capture-review.md, import-permission-lifecycle.md |
| Inspect saved records | Customer Dashboard → သွင်းထားသောစာရင်း → selected scope. Read native entries; correction/deletion remain separate owner-controlled paths | operational-helpers.md |
| View totals | Agent Dashboard → အကွက်စုစုပေါင်း; per-agent versus combined recorded totals. Customer Dashboard → အကွက်စာရင်း; selected customer or all within agent | management-navigation.md |
| Review financial report | Agent/Customer Dashboard → အစီရင်ခံစာ; select scope, period and session; native totals and pending/completed distinctions | statement-dashboard.md, report-risk.md |
| Review commission | Home commission detail or Customer Dashboard → ကော်မရှင်; gross/net review differs from historical report field names. Changing rates requires existing native confirmation | financial-core.md, operational-helpers.md |
| Ordinary voucher | Customer saved-entry view → select entries of one customer and one draw → existing preview → owner export. Not a settlement or rebate confirmation | voucher-settlement.md |
| Settlement JPEG | Appropriate Agent/Customer Dashboard → စာရင်းရှင်းတမ်းထုတ်ရန် → selected scope/period → native validated preview; owner export; customer optional rebate has separate durable state | voucher-settlement.md |
| View result | Home → ထီပေါက်စဉ် → ထီပေါက်စဉ်ကြည့်ရန်; distinguish daily/weekly/monthly view from current LIVE display and saved winner | live-result.md, history-recovery.md |
| Manual result | Home → ထီပေါက်စဉ် → ပေါက်ဂဏန်းထည့်ရန်; owner chooses date/session; native manual lock and validation govern result changes | live-result.md |
| Manage closure/limits | Existing closed-day and agent-dashboard controls; selected scope and native validation, explicit owner confirmation; not inferred from external OFF | management-navigation.md, history-recovery.md |
| Historical analysis/Research | Home → 2D Analysis → existing selected tab and native result; no demo substituted for actual data; descriptive historical evidence only | analysis-research.md |
| Better Data / rule reader | Existing Better Data or Rules page; distinguish saved evidence, historical score, pending and unsupported evidence. No new recommendation or autonomous discovery | better-data.md, rules-feedback.md, rule-presentation.md |
| Backup / restore | Home → Settings → existing manual backup/restore UI. User owns password and file; restore replaces rather than merges and requires explicit confirmation. No AI secret handling | backup-restore.md |

## History Result Update — exact screen and behavior
Source [SettingsScreen](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt) has section “အတိတ်ရလဒ်များ” / Historical results, button “အတိတ်ရလဒ်များ အပ်ဒိတ်လုပ်ရန်” / Update historical results. Idle message describes filling missing results through yesterday. Existing button calls ViewModel.updateHistory; disabled while Working; shows Idle/Working/Success/Error, not a navigation to a new screen. ViewModel guards duplicate working call, invokes HistoryUpdateRecovery.update, publishes native summary and revision change on success, returns Idle on cancellation and Error on failure. Source-backed summary in [history-recovery.md](history-recovery.md).
First successful bootstrap fills prior-use archive; subsequent invocation also repairs missing archive and eligible prior-day daily/winner records through yesterday. Does not reset accepted records, override manual locks, or fill today's live result through this path. Missing operational winner repair requires existing accepted entries and validated evidence; conflicting sources remain unresolved. Native result summary is the evidence of changes, not pressing the button. A success message is not proof every missing result was repaired. For missing current-day result, explain separate LIVE/auto-save/manual-result pathways; don't treat History Update as real-time polling.
Owner-facing answers should identify the button and scope and explain pending/conflict or error based on actual native status when available. In D1 the assistant cannot press the button, read actual result counts, schedule repair, or report that a user's data has been recovered. No automatic action is authorized.

## Next validation before any agent action
This workflow map covers feature-level navigation and boundaries, not a complete step-by-step phone manual. Audit exact screen labels, state transitions, cancel/back/empty/error branches and owner-approved Burmese usage. For each proposed later capability, identify a narrow native read/preview interface, required scope, validation, privacy, confirmation and receipt; separate D2–D4 authorization and C2 residual disposition remain required. Keep no arbitrary DB, route execution, privileged setup, or automatic writes. Owner exam should test ambiguous identity, selected vs default scope, pending vs closed vs confirmed zero, history update bootstrap vs later repair, and backup replacement. No runtime publication or test execution in this checkpoint.


## Detailed Settings workflow
See [Settings, historical repair and backup/restore states](workflow-settings-recovery.md) for exact reviewed labels, status messages, owner confirmation and failure boundaries. This is documentary guidance only; no live operation or test execution.


## Detailed Home and entry state references
See [Home and navigation](workflow-home-navigation.md) and [Quick Entry and Import states](workflow-entry-import.md). These are source-derived state and display descriptions, not execution or permission authorization.
