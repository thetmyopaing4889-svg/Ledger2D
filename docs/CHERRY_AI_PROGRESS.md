# Cherry AI progress and handover

Integration branch `feature/cherry-ai-v53-integration-20261220` in `thetmyopaing4889-svg/Ledger2D`. Verify remote HEAD before editing. Leave main, 2205 and production signing untouched.

**Next step** — Use the [Burmese phone checklist](CHERRY_AI_DEV_PHONE_CHECKS.md) on Dev v38 with Auto first. Keep Preview 56 and Trial 60. Verify existence on Trial 60, then use Check 62 for keyboard and review timing. Capture the relevant receipt before leaving the screen. Verify unavailable versus empty, preview versus confirmation, follow-up, cancellation and restart. The visual baseline is provisional. Check the [native Living Cherry](cherry-smart-ai-ui-ux-master-plan-from-2204.md#physical-acceptance-still-open) on phones, including direct entry, focus, typing and actual resource costs relative to Preview 54. Review remaining privacy, memory and separate opt-in AI backup/restore work against the approved plan. Keep the 24 tools and v55 assisted import. Follow the [page, usage and calendar checks](cherry-smart-ai-ui-ux-master-plan-from-2204.md#phone-checks-for-this-continuation), the [eight routes](CHERRY_V53_COVERAGE.md), [guided Smart Import](cherry-smart-import-audit-2026-12-17.md#guided-paging-and-result-selection), Burmese follow-ups, cancellation, restart, receipt recovery and temporary diagnostics for the consolidated phone pass. Use synthetic data. No 2205 integration before full testing and owner acceptance.

**Deployed Dev Gateway · 2026-12-26** — Version 38 at 100 percent from `cf7052d1bc6485f7b80eb30332e1498e59ef7507`. [Run 62](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51925047270) passed 561 Gateway tests and dry run. Keep protocol 55.

**Prior Dev Gateway · 2026-12-26** — Version 37 at 100 percent from `b9d75d529dbce12486efbbbb68093436234b02a6`. [Gateway job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51923129268/job/160534894868) passed 557 tests and dry run. Install [Trial 60](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51922378370/artifacts/17903030175) separately for UI checks. This Gateway follow-up changed no Android files.

**Prior Dev Gateway · 2026-12-26** — Version 36 at 100 percent from `deaa524490f07deb6ce7d096bbd28853ead15145`. [Run 60](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51922378370) passed 555 Gateway tests and Worker dry run. Read the device results separately.

**Prior Dev Gateway · 2026-12-26** — Version 35 at 100 percent from 5289256883ccfdbfd1c3f6f01a0d922ed1fd36ef. [Run 58](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51890257546) passed 545 Gateway tests and Worker dry run. Phone sign-in, deployed HTTP streaming, live Groq and real user acceptance remain open.

**Installed preview baseline** — [Preview 56](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50848127505) at `8ea0b3bada58c2d1f08038a6ed6721b36b29eac7`, protocol v55 offline. Android 1,547 and Gateway 541 passed. [Preview APK archive](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50848127505/artifacts/17457828376). Debug certificate differs from Preview 54.

**Owner clarification · 2026-12-21** — Development is ongoing. The owner reports no data in the current test app. A clean reinstall is acceptable for that empty preview when test signing changes. This statement does not cover 2205 or future installations containing records.

Read the [master plan](cherry-smart-ai-cloud-migration-master-plan-from-2205.md), [governing register](cherry-ai-current-governing-decisions.md) and [historical handover](CHERRY_AI_HANDOVER_2026-12-17.md). Use the next step above if older instructions conflict. A green build does not establish live deployment or device acceptance.

## How to continue

Start from the user’s task and the visible app flow before designing a Cherry skill. Trace the entry point, selections, confirmation or result, then the actual implementation and tests. Distinguish the routes available in code from the owner’s observed habits. Record both when known and keep assumptions explicit.

Append a dated entry for every completed step. Update **Next step** above. Record the decision or problem, change and files, revision or predecessor, reproducible checks and outcome, outstanding limits, and next action. When CI finishes, append run links and the exact tested SHA. Preserve failed checks and their resolutions. Use synthetic examples only.

## 2026-12-17 · 01 · Priority decision

- Owner deferred Smart Import and requested a handover after each completed step. The foundation comes first, starting with memory, context, reasoning and verification.
- Reviewed feature HEAD `4af2ee8ae406d59fd5904b5bab186e4148b7bc20` and [Preview 23](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50066918532). Its Smart Import verifier has synthetic evidence only. The existing manual flow remains independent.
- Updated the master plan, decision register, handover and [Import audit](cherry-smart-import-audit-2026-12-17.md). Check their opening notices against §19.8. Documentation only. No new runtime or deployment claim.
- Next, inspect the previous-chat reader for missing, stale and truncated evidence. Keep full source transcripts local.

## 2026-12-17 · 02 · Memory and conversation evidence

- Based on priority commit `2c0a4c1b93e65169749dfb41bb5f365d4c27bf69`. Inspected the archive, caller, context budget and Gateway history result contract. The prior Android reader could report a missing source as an empty search or truncate away the matching phrase.
- In `app/src/main/java/com/myanmar/ledger2d/feature/cherryai/`, CherryChatArchive checks the requesting conversation and source under one lock, limits scoped searches to one archive and ranks later equal matches first within a chat. CherryHistoryRead now fits both protocol sizes without silently dropping the matched phrase from a search excerpt. An unavailable source or unusable budget returns unavailable. No-match in a readable source still returns an empty list.
- CherryAiClient and CherryAiScreen share the enabled note selection for budget and transport. The new tests inspect the actual continuity JSON after edit, restart, disable, re-enable and removal. No change to storage, manual Import, provider routing or deployment.
- Verification pending at commit time. Run the full preview workflow including `CherryChatArchiveTest` (six additional cases). This checks local evidence, not whether either real model chooses the right tool or answers accurately. Next, verify CI and record the outcome.

## 2026-12-17 · 03 · Reasoning from retrieved evidence

- Android checkpoint `51d78abb02dccb371b22b7d9c33439e375d81f62` started [Preview 24](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50080670755). Gateway 376/376 and Worker dry-run passed. Android was pending when this entry was written.
- In `experiments/cherry-cloud-gateway/lite/`, context.mjs and chat.mjs classify validated history reads in order. The shared model guidance distinguishes an assistant-only suggestion, an excerpt containing user words, an empty search and an inaccessible source. Use higher message indices for chronology only inside one chat. A current correction wins. Clarify unresolved conflicts and verify real app data before drawing conclusions.
- Extended chat.test.mjs for v3 and v14 on both simulated routes, explicit recaps and mixed multi-step results. New guidance uses outcome labels only. No extra provider call, storage, protocol or deployment change.
- Local offline check from `experiments/cherry-cloud-gateway` with Node 24, `node --test *.test.mjs c1b/*.test.mjs c1c/*.test.mjs c1d/*.test.mjs c1e/*.test.mjs c1f/*.test.mjs lite/*.test.mjs` passed 378/378. These fixtures verify instructions and payloads. They do not prove real-model adherence. Next, verify the combined CI run and record the outcome.

## 2026-12-17 · 04 · What the current AI can actually call

Reviewed feature candidate `5f52fb83653527b5190e369c44da1065e42e479d`. Reproduce in `experiments/cherry-cloud-gateway/lite` with `node --input-type=module -e "import {catalogue} from './agent-loop.mjs'; console.log(catalogue(true,true,true,true,true,true).map(x=>x.name))"`. All flags enabled produced 14 names. The negotiated protocol, history allowance and device readiness can reduce that set. This is source coverage only.

| Area | Candidate tools | Boundary to preserve |
| --- | --- | --- |
| App knowledge and discovery | `search_cherry`, `list_cherry_tools` | Reviewed documentation describes behavior. Use device evidence for current records. |
| Prior dialogue | `search_chat_history` | Bounded excerpts with role and source. No automatic authorization or identity inference. |
| Phone context | `read_working_context`, `read_saved_draw` | Working date and session only. Preserve saved, archive and cached values, conflicts and closures. No arbitrary current-screen read. |
| Directory | `read_directory_count`, `read_directory_identity` | Distinguish missing and ambiguous identities. Current parent alone cannot establish historical ownership. |
| Totals | `read_session_summary`, `run_cherry_compound` | One session or bounded dependent reads and arithmetic. A pending payout is different from zero. No period statement tool yet. |
| Entries | `read_entry_candidates`, `prepare_entry_draft`, `prepare_entry_batch`, `prepare_entry_mutation` | Scoped selection and preview. Keep the local confirmation and receipt path. |
| Profiles | `prepare_directory_profile` | Limited create and rename previews. Only a verified device receipt establishes a change. |

**Remaining work.** Under §19.2, dedicated period statements, broader reports, rules and scores, screen context, and additional approved native workflows need separate coverage checks. Complete the shared UI and recovery tests before consolidated phone acceptance. Smart Import stays deferred. A missing tool does not authorize a write.

**Proposed next implementation.** Start a bounded, read-only customer statement for one recorded agent and customer over an explicit range and optional session. Inspect [LedgerViewModel.customerStatement](../app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt), [CustomerStatementCalculator](../app/src/main/java/com/myanmar/ledger2d/core/domain/CustomerStatement.kt) and [the existing tests](../app/src/test/java/com/myanmar/ledger2d/core/domain/CustomerStatementTest.kt). Compare with [agent-side semantics](../app/src/main/java/com/myanmar/ledger2d/core/domain/AgentStatement.kt) and [source notes](cherry-knowledge-2205/statement-dashboard.md). This is a proposed implementation order within the approved read scope.

- Reuse the native transaction and calculator. Scope by recorded IDs, persisted rates and saved winners. Keep agent commission and profit out of the customer statement. Never reconstruct it from current parent or a single summary.
- Test duplicate names, transferred customers, reversed dates, morning/evening filters, incomplete periods, confirmed zero, unavailable evidence and no rows. Check old protocol exclusion and both simulated providers. No export or settlement writes.

## 2026-12-17 · 05 · Gateway CI and project entry point

- Linked this log and the master plan from the root README so a new collaborator can find the active schedule immediately.
- Candidate `5f52fb83653527b5190e369c44da1065e42e479d` passed the [Gateway job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50081272399/job/154402386371) with 378 tests and a Worker dry-run. [B0](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50081272440) passed 306 contract tests and 32 isolated Android probe tests. [Hybrid](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50081272439) passed 425 offline tests. Do not add overlapping test suites to estimate unique coverage.
- Full Android jobs for Preview 24 and 25 were still running at this checkpoint. Verify them and append the results here. No Worker rollout or live model traffic.

## 2026-12-17 · 06 · Android verification of memory changes

- [Preview 24](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50080670755), `51d78abb02dccb371b22b7d9c33439e375d81f62`, passed. Compared the downloaded test XML against Preview 23. Android 1,448 passed with no failures, errors or skips. All 1,442 prior cases remain. All 17 CherryChatArchiveTest cases passed, including the six new ones. Lint counts remain 121 warnings and 19 hints.
- Verified both artifact digests and matched the APK SHA-256 to CI, `211921b83d3f273c3265adff27ca88cadb9152f75886b8628f4c72f5c7470b13`. Inspected version 24 of `com.myanmar.ledger2d.cherryailite`, DEX evidence, and the unchanged checked permission and service summary. APK signing certificate SHA-256 `4065c7967f6232e5e82b65a386b12dea267ab4e6977054872ae2c0952663ceed` differs from Preview 23. Preserve existing installations.
- No physical phone, model, signing configuration or runtime deployment change. Preview 25 covers the later Gateway work. Check its Android results separately.

## 2026-12-17 · 07 · Combined Preview 25 verified

- [Full-app CI](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50081272399), [B0](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50081272440) and [Hybrid](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50081272439) all passed at [5f52fb8](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/5f52fb83653527b5190e369c44da1065e42e479d). Android 1,448/1,448, including the 17 archive cases, no skips or errors. Gateway 378/378, B0 contract 306/306, isolated probe 32/32, Hybrid 425/425. Lint still reports 121 warnings and 19 hints, same counts as Preview 23. Worker validation was a dry-run.
- Downloaded checks and APK archives. Verified their SHA-256 digests against GitHub, checked test XML, and matched the extracted APK hash to CI. APK SHA-256 `3fa3cec4602dc2d7bc4ee57b69012e3d7eb3030f23a9796f2fc67deb60517b66`. Package `com.myanmar.ledger2d.cherryailite`, versionCode 25. Checked manifest permission and service summary matches Preview 23. DEX includes the archive and history reader changes.
- Certificate SHA-256 `6e24bb4296b14f3c83372b5086ab9c7895a167bb8c03c571c3e1cfc2bb1a8f59` differs from 23 and 24. Do not assume an in-place upgrade. Preserve installed apps and data. No signing changes, deployment or phone test in this step.
- **Open acceptance checks** — After the separately authorized matching Dev rollout, use disposable data on both providers. Check corrected and disabled notes across restart, missing sources versus empty searches, previous-chat recap under limited space, assistant suggestion versus owner approval, and natural Burmese follow-ups when context conflicts. Review diagnostic timing and actual usage. Verify evidence against original sources. The full foundation, UI and real-model acceptance remain open.
- **Handover** — Follow the current next step at the top. Record changes and evidence after every step. Smart Import remains deferred under §19.8.

## 2026-12-17 · 08 · Read-only customer period statement, candidate protocol v15

- Started at `4251a2ddea59b28d09627b400aa6c52fe8067f01` under §19.8. Rechecked the recorded scope in BetDao.statementRatedRows, LedgerViewModel.customerStatement and CustomerStatementCalculator. The session summary alone cannot produce a historical customer statement.
- [CherryCustomerStatement.kt](../app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryCustomerStatement.kt) reads one recorded agent and customer in a Room transaction. Uses their persisted line rates, only saved winners for relevant draws, and the existing calculator. No changes to data, schema, permissions, Import or financial formulas. Totals only, no raw lines, agent commission, profit, settlement or export.
- Implemented an inclusive **1–31 day** limit per read as an engineering choice. Optional MORNING or EVENING, omitted for both. The phone and Gateway require separate unique identity matches in this request. Current parent is insufficient. Missing or unreadable identities return unavailable. No entries, pending outcomes and confirmed zero remain distinct. Customer win/loss covers completed draws only.
- [Gateway contract](../experiments/cherry-cloud-gateway/lite/customer-statement.mjs), agent-loop.mjs, chat.mjs, CherryAiClient, CherryNativeRead, CherryAiScreen and CherryDiagnostic handle explicit negotiation, typed arguments, result verification, exact integer strings, diagnostic counts and Burmese clarification. The tool catalogue now has 15 entries when fully enabled. Earlier protocols retain their prior tools. No deployment.
- Offline checks added in CherryNativeReadTest.kt, customer-statement.test.mjs and chat.test.mjs for transfers, duplicate names, dates, session filters, pending/empty/zero, historical rates, identity and result mismatches, both simulated providers and prior versions. Local Gateway tests passed 385/385. Android and remote CI pending. Real-model and phone checks belong to consolidated acceptance.

## 2026-12-17 · 09 · Customer statement contract checks

- [92bfb5d](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/92bfb5dae1d4423d8bae3df205f646c9ebc5fa74) passed [Gateway 385/385](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50084989087/job/154415480153) with Worker dry-run, [B0 306/306 and probe 32/32](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50084989160), and [Hybrid 425/425](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50084990525). Preview 26 Android still pending at this point.
- Independently checked the local Gateway validator against all five aggregate shapes below, removed each required result field in turn, attempted eight disallowed extra fields per shape and checked 45 inclusive end-date offsets from −2 through +42 days. All checks passed. These are additional local checks outside the CI totals.
- Reproduce the registry check in step 04 with a seventh true flag. The v15 catalogue adds `read_customer_statement` with native read access. v14 stays at 14 tools. No new deployment or write authority.

### Consolidated acceptance case to run later

Use only synthetic records. Mirror [CherryNativeReadTest.recordedAgentPeriodUsesSavedRatesAndKeepsPendingOutOfCustomerWinLoss](../app/src/test/java/com/myanmar/ledger2d/feature/cherryai/CherryNativeReadTest.kt) and ask each provider for the same period. Verify that the requested historical agent is resolved separately even after the customer moves.

| Scope under the old agent, December 2026 | Total stake | Completed stake | Payout | Customer win/loss | Pending draws |
| --- | ---: | ---: | ---: | ---: | ---: |
| Dec 1–31, both sessions | 750 | 350 | 12,250 | +11,900 | 1 |
| Morning only | 350 | 350 | 12,250 | +11,900 | 0 |
| Evening only | 400 | 0 | Unknown | Unknown | 1 |
| Dec 31 morning | 200 | 200 | 0 | −200 | 0 |
| Dec 2, no entries | 0 | 0 | No entries | No entries | 0 |

- Burmese follow-up sequence for the same test customer and agent. “ဒီဇင်ဘာ ၁ ရက်ကနေ ၃၁ ရက်အထိ စာရင်းရှင်းတမ်း ပြပေးပါ။” Then “ညနေပွဲချည်းဆိုရင်ကော။” Then “၃၁ ရက်နေ့ မနက်ပွဲတစ်ပွဲပဲ ကြည့်ပေးပါ။” Check the correct year, identity and retained dates. Both IDs must be read again in each request.
- Expect no inclusion of the other agent’s 5,000 stake. No pending stake is treated as lost. No raw bet lines, commission, payment or export. Ask for clarification when names are ambiguous. Verify an unavailable response is never described as zero. Do not infer successful live answers from these expectations.

## 2026-12-17 · 10 · Preview 26 verified, customer statement offline milestone

- [Android job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50084989087/job/154415479628) passed at [92bfb5d](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/92bfb5dae1d4423d8bae3df205f646c9ebc5fa74). Downloaded checks and APK archives, verified their digests against GitHub, then compared test XML with Preview 25. All 1,448 earlier cases and three new cases passed, 1,451 total, no errors, failures or skips. CherryNativeReadTest passed 11/11. Lint counts unchanged at 121 warnings and 19 hints. Gateway 385/385, B0 306/306, probe 32/32 and Hybrid 425/425 passed on that revision, as recorded in step 09.
- Confirmed APK SHA-256 `ff75dbee9e3c103467f4c95e9d28d92a85d79d770b87a37b6e868bab1b2ac4df` against CI. Manifest package `com.myanmar.ledger2d.cherryailite`, versionCode 26, checked permission and service summary unchanged. DEX contains the new reader, v15 capability query, scope and identity error. Certificate SHA-256 `1b381b005d165be0410ebdbc9687d751332345822e8e402471200cc15902b2ca` differs from Preview 25. Preserve installations and data. No signing configuration edits.
- Current boundary is read-only customer aggregates for a single recorded pair. Full phone and real-model verification remain pending per steps 07 and 09. The Gateway is a candidate only. No live deployment, main change or Smart Import work.
- **Proposed next implementation** — For one verified recorded agent, compare [LedgerViewModel.agentStatement](../app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt), [BetDao.agentStatementCommissionRows](../app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt), [AgentStatementCalculator](../app/src/main/java/com/myanmar/ledger2d/core/domain/AgentStatement.kt), the UI and [source notes](cherry-knowledge-2205/statement-dashboard.md). The query sums saved commissionAmount while the domain comments use NET. Trace the value from its writer first. Preserve native signs and completed-versus-pending treatment. Keep agent data out of the customer result. This next scope has not been implemented.

## 2026-12-17 · 11 · Follow the user workflow before implementing the agent report

Owner asked to learn each workflow while building Cherry. Source walkthrough at `0962d4acf0042a3f789dba4e7a2c6a6f32ed44b9`. No device session observed. The following is the Home route available in code.

1. [Home bottom bar](../app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt) → **ဒိုင်** → **အစီရင်ခံစာ**. [LedgerNav](../app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt) routes this through agentDashboard and agentWorkspace/report. [DashboardScreens](../app/src/main/java/com/myanmar/ledger2d/feature/main/DashboardScreens.kt) sends **စာရင်းရှင်းတမ်းထုတ်ရန်** to a separate JPEG workflow. A request to look up totals does not request an export.
2. [AgentStatementWorkspace](../app/src/main/java/com/myanmar/ledger2d/feature/main/AgentStatementScreens.kt) lets the user choose one agent or all, day/week/month/year/custom, dates, and both sessions or morning/evening. The default is the configured agent if positive, otherwise all, with the selected app date and both sessions. Tap **စာရင်းကြည့်မည်**. Do not silently apply all-agent defaults to a single-agent AI request.
3. The active [AgentLedgerReportResults](../app/src/main/java/com/myanmar/ledger2d/feature/main/AgentLedgerReportResults.kt) calls LedgerViewModel.agentStatement and shows a full-period summary, stake/result tables and draw details. Preserve **မိမိရရန်** and **မိမိပေးရန်** from AgentLedgerFrame.userDirections. The report totals include saved commissions, while amounts due use completed draws. An amount due does not establish payment.
4. Traced [entry confirmation and edits](../app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt) through [BetDao.agentStatementCommissionRows](../app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt), [LedgerViewModel](../app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt) and [AgentStatementCalculator](../app/src/main/java/com/myanmar/ledger2d/core/domain/AgentStatement.kt). The report's **ကော်မရှင်** uses the sum of stored entry commissionAmount. The property savedNetCommission has a misleading name for interpreting customer rebates. The [rebate query](../app/src/main/java/com/myanmar/ledger2d/core/database/CustomerCommissionRebate.kt) treats the same source as gross. The report path does not subtract those rebates.
5. Home’s commission card → [CommissionReviewScreen](../app/src/main/java/com/myanmar/ledger2d/feature/main/CommissionReviewScreen.kt) → [NetCommissionReviewResults](../app/src/main/java/com/myanmar/ledger2d/feature/main/NetCommissionReviewResults.kt) exposes **ပြန်ပေးကော်မရှင်** and **အသားတင်ကော်မရှင်** separately. [NetCommissionLedger](../app/src/main/java/com/myanmar/ledger2d/core/domain/NetCommissionLedger.kt) can mark net unknown for stale confirmed rebates. Route explicit net questions here. Ask which amount is meant if context leaves both plausible.

Source audit only. Before enabling a tool, compare two synthetic records with equal saved commission and different confirmed rebates. The report commission should match across them while valid rebate-adjusted net differs. Test pending and zero separately. No code, data, deployment or APK change.

## 2026-12-17 · 12 · What Cherry uses to answer

- Reviewed Preview 26 source and read back the Dev Worker capabilities. Dev still negotiates up to v3. The agent-loop and customer statement work remains offline. Cherry has no general repository reader.
- [Workflow study and reproducible checks](CHERRY_AI_WORKFLOW_STUDY.md) maps 20 study areas and 38 distinct starting files to check. Revalidated 53 knowledge documents and 637 excerpt hashes. The initial statement search missed the saved commission warning, but a targeted lookup retrieved it. A Burmese net-commission location question produced no automatic search. Neither observation establishes the final model answer.
- Next, compare evidence returned for real Burmese phrasings with the active screen and native source before adding capabilities. No runtime edits, deployment, private records or phone tests in this step.

## 2026-12-17 · 13 · First pass through the 20 study areas

- The owner emphasized understanding what users see and do across the app before teaching Cherry. Followed [snapshot 5b11f44](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/5b11f44aa50c41c2604b6315d7f3fea66dc68c92) and [recorded routes, rules and checks in Burmese](CHERRY_APP_WORKFLOWS_MM.md). Retrieved 67 distinct reference files, inspected relevant excerpts, checked the routes against the source and matched the selected test suite names to the downloaded Preview 26 XML.
- The app may still select morning at noon while ordinary intake is closed. Commission on the agent report and net after customer rebates come from different paths. A selected historical Analysis target does not automatically become the Research cutoff. Distinguish saved winners from display values. Read each section for more details.
- Source walkthrough only. No claim of complete line-by-line coverage, physical-device interaction or real-model acceptance. The manual Import notes preserve the owner's reported steps. No Smart Import work.

## 2026-12-17 · 14 · Burmese retrieval baseline

- [32 reproducible questions](CHERRY_RETRIEVAL_CHECK_26.md) across the 16 app topics, two standalone phrasings apiece. The remaining four topics concern the newer AI itself. Their behavior is documented against the branch and negotiation evidence separately.
- Replayed the embedded Node script and compared output exactly. Nine initial searches included the chosen line, three reached the same file only, three returned other documents and 17 did not initiate a prefetch. Explicit document and line lookup reached each of the 32 designated lines. These numbers measure one stage of evidence selection. Other relevant sources or follow-up model searches can still support an answer.
- Next, compare Burmese paraphrases and context-dependent follow-ups, with negative controls for greetings, personal memory and real device reads. Keep additional prompts outside this baseline for independent verification. No model call, deployment, code change or new APK. Developer notes do not update the runtime corpus.

## 2026-12-18 · 15 · User workflow review, second pass

- Expanded all 20 sections of the [Burmese guide](CHERRY_APP_WORKFLOWS_MM.md) at predecessor `ce834cb96e7e06a77804be03ead993f1056ecefe`. Each has a concrete question, an expected explanation, line links and one related method checked against the existing [Preview 26](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50084989087) unit-test XML (1,451 cases). These tests cover individual rules. The example answers have not been run on a device or against a model.
- Corrected the old unconditional Quick Entry description. Follow the CI application ID through the Gradle flag, package policy and screen branch. The AI preview opens the single-entry form. The owner's manual Import flow belongs to a Direct Quick Entry build. Changing the reviewed target there can also move existing drafts. Leave capture boundaries and identity with the owner.
- Keep viewing a week distinct from choosing a working draw, closing a session from choosing it, and customer statement defaults from JPEG defaults. Verify the Home commission pager, stale net handling and the two result labels before teaching Cherry navigation. No runtime, package, deployment or data change.

## 2026-12-18 · 16 · Follow the submitted filter

- Corrected §09 of the [guide](CHERRY_APP_WORKFLOWS_MM.md) after `e92e7324e78299d3bcdf2780acc0cf3c2f272df0`. The initial value of the draw selector was mistaken for the effective filter. Traced CustomerSettlementJpegScreen.kt from preset and draw through selectedSession and requestedSession. WEEK passes null (both sessions). MORNING only applies after the one-draw option is selected. The customer report starts at DAY and both sessions.
- Added exact visible labels for the second Home commission page and the reviewed-import mismatch dialog. Follow the value sent to the next screen or repository before inferring behavior from a control's initial state. Source checks only.

## 2026-12-18 · 17 · Runtime coverage and conversational baseline

- Compared the 20 walkthroughs at `751270ac35337a7601511d96738efc86c0b0b137` with the [pinned knowledge and context planner](CHERRY_WORKFLOW_EVIDENCE_26.md). Verified 42 direct references across the first 16 topics. Keep branch-specific AI behavior separate. The Home result button and destination use different labels. The pinned supported-variant wording is insufficient to identify the Preview 26 form.
- Rebuilt the local index (53 documents, 637 chunks, 588207 bytes) and replayed the embedded script twice with identical results. Of 12 standalone and 12 follow-up probes, 2 included the target line, 1 only the document, 5 other sources and 16 no prefetch. Targeted lookup reached 24/24. No inference about final answers.
- Ten controls exposed two incorrect directory count scopes for ဘယ်နားမှာ and a stale backup topic after a subject change. Three genuine counts retained their scopes. The exact prompts and previous turns are in the reproduction block. No model, phone read, deployment, runtime edit or APK. Next, compare candidate changes to the frozen checks and keep new questions for independent testing.

## 2026-12-18 · 18 · Retrieval change plan

- Starting revision `dade6fee57b552935db9eb996678b9bceae5ebb7`. Owner requested the next step after the workflow review. Limit implementation to the Lite knowledge planner, excerpt ranking and synthetic tests. Keep all Android logic, full shared instructions, free-only provider selection, agent tool decisions, effective permissions, corpus pins and evidence budget unchanged.
- Keep location requests out of automatic directory counts, preserve genuine counts and current question wording. Use only a relevant adjacent user turn to expand ambiguous references. Combine related pinned excerpts for working time, commissions and navigation. Hints may only rank existing evidence. They must never select a write or supply an answer.
- Compare [32 standalone](CHERRY_RETRIEVAL_CHECK_26.md) and [24 standalone/follow-up questions plus 10 controls](CHERRY_WORKFLOW_EVIDENCE_26.md) with the unchanged baseline. Add different wording and topic shifts. Run the Gateway suite, verify the exact pushed revision and record CI separately. No live call, deployment, device change or owner trial.

## 2026-12-18 · 19 · Burmese questions and adjacent context

- Implementation after plan `4213b458ffc024ed02c3d05e01534fe9277a0c04`. In the [Lite gateway](../experiments/cherry-cloud-gateway/lite/), context.mjs separates location and explicit whole-directory counts. A referring turn may borrow a short topic label from the adjacent user turn. It cannot scan past a different subject or copy old free text into search. The query retains the new wording up to the existing 240-character bound.
- evidence.mjs expands workflow terms to existing excerpt references. search.mjs boosts each matching chunk at most once. Explicit document/line behavior, provenance penalty, optional candidate limits, four-excerpt/3600-character budget, shared instruction, provider selection and tool permissions stay intact. Added evidence.test.mjs and mock v3/v15 conversations in chat.test.mjs on both model routes.
- Early checks missed the partial JPEG export follow-up and older used dates. A broad repair cue then crowded out a historical Analysis question. Kept export context for the related rebate and narrowed the repair wording. Local Node tests passed 391/391. The existing [standalone set](CHERRY_RETRIEVAL_CHECK_26.md) reached 32/32 selected lines (was 9). The [second set](CHERRY_WORKFLOW_EVIDENCE_26.md) reached 24/24 (was 2) and the ten controls behaved as expected. These are development checks, not unseen accuracy or final-answer scores.
- Reproduce both embedded scripts against this candidate, then run the [workflow](../.github/workflows/cherry-ai-lite-app.yml) test command. CI pending at commit time. No rollout, device trial, model traffic, pin update or Android source change. An APK alone cannot activate this Worker change.

## 2026-12-18 · 20 · Separate customer reports and conversational transitions

- First candidate `7f0d1fe88614f2f406e75bcdc39ad0ebac612b71` passed [Gateway 391/391 and dry run](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50198976025/job/154815174462), [B0 306/306](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50198976021) and [Hybrid 425/425](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50198976057). Full Android job pending at this checkpoint.
- [Fresh probes and reproduction](CHERRY_RETRIEVAL_FOLLOWUPS_27.md) first showed 15/16 relevant lines and 7/8 controls. context.mjs now requires a reference or related detail for a transition like ဒါဆို. evidence.mjs adds customer report selection and keeps the customer-facing commission exclusion separate from the agent's saved field. A new test initially failed because general commission excerpts crowded out statement-dashboard L12. Elevated that specific field for customer reports.
- Local Gateway 393/393 including two additional evidence.test.mjs cases. Replayed 32 + 24 + 16 targets and 10 + 8 controls. Changes stay within step 18. Matching CI pending. Keep the first-run misses in the record. No final-answer or device claims.

## 2026-12-18 · 21 · Gateway evidence delivered to both mock providers

- [Preview 28 code](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/db62d311df898e4c344b9188eeff221d73e988bb) passed [393 Gateway tests and the Worker dry run](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50199356832/job/154816466981), [306 B0 tests and 32 probe tests](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50199356816), [425 Hybrid checks](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50199356821). Both full Android jobs pending at this point.
- Matched local implementation, gateway tests, builder and pin manifest against GitHub. Replayed the three embedded sets. [Request-level check and limitations](CHERRY_RETRIEVAL_CHECK_28.md) ran the 72 prompts on v3/v15 × Gemma/GPT-OSS using a fixed local response. All 288 prompts contained the designated excerpt. No automatic native read occurred for these questions. Mean serialized evidence rose from 1,550 to 4,101 bytes. No new call to a real model, deployed change or measured token usage.
- Keep actual answer review separate. Initial evidence can include irrelevant text and omit important supporting detail. Preserve the package distinction in §§05–06 and the result label in §10 of the [source guide](CHERRY_APP_WORKFLOWS_MM.md).

## 2026-12-18 · 22 · Preview 27 and 28 verified

- [Preview 27](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50198976025) at [7f0d1fe](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/7f0d1fe88614f2f406e75bcdc39ad0ebac612b71) and [Preview 28](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50199356832) at [db62d31](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/db62d311df898e4c344b9188eeff221d73e988bb) completed successfully. Gateway and dry-run checks are in steps 20–21. Both B0 probes passed 32/32. The latest [Android job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50199356832/job/154816466339) confirms `com.myanmar.ledger2d.cherryailite`, versionCode 28 and a successful signature check.
- Downloaded both APK archives and both checks archives. Compared ZIP SHA-256 digests with GitHub, verified the APK package and matched each extracted APK digest to its job log. For both builds, compared the XML multiset of test class/method pairs and lint counts per rule and severity against Preview 26. Same 1,451 tests passed with zero skipped, failed or errored. Same 121 warnings and 19 hints. This is not a zero-warning build.
- Preview 27 APK SHA-256 `6f40980b57b45fe84f0cc4f30ab332cad4e0370a393153ca87559a8f4726c6bd`. Preview 28 APK SHA-256 `bf1d7023d3c9e3a8ac68f84c47d78eb67f00b1621783420230939a45570406f7`.
- Replayed the [mock request script](CHERRY_RETRIEVAL_CHECK_28.md) from the published note with the frozen inputs. Same rank distribution on all four combinations. The implementation is in the Worker source. Installing an APK does not update the Worker. Neither version was deployed or installed by this work. The latest recorded Dev capability remains v3, not rechecked here. No real provider response, owner acceptance or Smart Import work.

## 2026-12-18 · 23 · Stage 4 plan

- Owner requested the next step after Preview 28. Start from `ec4143a2ce5526ee1a8bbfcc3e91680fe647eb67`. Check the source for Quick Entry build variants, Home result labels, commission, customer periods and exported sessions before changing guidance. Keep the fixed shared instruction and 2205 pins intact. Distinguish conditional branch UI details from a claim about the installed package.
- Limit changes to the Lite gateway, synthetic tests and handover. Give both providers only relevant, verified context. Test whether low-relevance initial excerpts can be removed while preserving dependencies, full explicit searches, current limits and model-led decisions. Keep the existing services, permissions and free-only operation.
- Recheck the original questions and controls, add multi-fact and ambiguity checks with natural Burmese answer examples, measure serialized size including extra guidance and verify the exact pushed revision in Actions. A mock provider only verifies requests and handling. No live inference, deployment, phone test, signing change or Smart Import work.

## 2026-12-18 · 24 · Evidence for complete answers

- After the plan at `c3eef3b349942eba0c16db83b12c4ef29e4f8fac`, added answer-context.mjs and integrated it into chat.mjs. Conditional branch guidance covers entry variants, Home labels, commission and report/JPEG defaults. It is separate from version 2205 knowledge. Only initial evidence is pruned. The fixed instruction, model-selected reads, explicit searches, permissions and knowledge pins are retained.
- Early checks found the generic Quick Entry evidence crowding out both levels of limits. Export follow-ups could receive the agent report field. Updated evidence.mjs to prioritize the requested workflow and related facts. Added answer-context.test.mjs and chat.test.mjs checks for multi-source answers, unknown-topic fallback, labels and truthful byte diagnostics.
- Local Gateway 399/399, 18 controls, 72 prompts × four mock combinations with all chosen lines present. [Source links, measurement and reproduction](CHERRY_ANSWER_REVIEW.md). Mean evidence bytes including the UI notes fell about 20%. Some targets moved later. No claim of reduced provider cost or final-answer accuracy. Actions pending at commit time. No deployment or device test.

## 2026-12-18 · 25 · Fresh prompts and scoped statement checks

- [Candidate 1057b581](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/1057b58110c0d016eec899ed1b88041bffaacd61) passed [Gateway 399/399 with dry run](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50203067739/job/154828850332), [B0 306/306 and 32/32 probe](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50203067678), and [Hybrid 425/425](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50203067555). Android pending at this checkpoint.
- Added [Burmese reference answers and checks](CHERRY_ANSWER_REVIEW_MM.md) and [additional runnable probes](CHERRY_ANSWER_REVIEW.md). The 12 post-commit prompts met all selected evidence requirements. The original 18 controls retained the expected scopes and search behavior. Two mock v15 sequences with six requests each verified the exact downstream statement, including a customer who changed agents. States cover both sessions, morning, pending evening, actual zero payout, empty period and unavailable read.
- The example replies are authored review material. The scripts validate the context and simulated native result handoff. They do not measure the model's choices or actual prose. Preserve the first observed replies for separate evaluation when authorized. Do not store private user data.

## 2026-12-18 · 26 · Preview 29 verified

- [Full app and Gateway](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50203067739), [B0](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50203067678), [Hybrid](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50203067555) all succeeded at [1057b581](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/1057b58110c0d016eec899ed1b88041bffaacd61). The [Android job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50203067739/job/154828849821) verified the preview signature and package `com.myanmar.ledger2d.cherryailite`, versionCode 29.
- Downloaded both archives, checked their ZIP digests against GitHub and the extracted APK against CI. APK SHA-256 `3fc38d359434413307aeecfc0b4531decfc80be6928167e6d8864c86ae669990`. Verified the package in the manifest. Compared the XML test names and lint counts by severity and rule with Preview 28. All 1,451 tests passed, no skips, errors or failures. Lint remains at 121 warnings and 19 hints.
- Replayed all three [published checks](CHERRY_ANSWER_REVIEW.md) after commit `78885192cb6efdc2bff47a2c4638c01162a352d8`. Same results, including 288 mock requests, all 12 further evidence checks, 18 controls and six statement handoffs per preference. The new UI notes are static source constraints conditional on the relevant topic. No APK detection, runtime pin changes, real inference, live deployment or user installation. Installing the preview alone does not enable pending gateway changes. Preserve these limits when reporting quality.

## 2026-12-18 · 27 · Active conversation corrections

- Owner requested the next increment after Preview 29. Reviewed `3dc4c645efc601bd186da3a9ad7f1b140683694a`, the Android active-chat request, the Lite context planner, statement and identity validators and the previous answer checks. A bare session correction can receive documentation about the default draw. Validating a tool result against the proposed action alone cannot detect a proposed action that overlooks a clear correction.
- Keep the model in charge of selecting tasks and tools. Add bounded, request-local evidence from adjacent user turns for clear Burmese read follow-ups. Keep unchanged fields, detect explicit replacements, require clarification for missing scope and protect the read handoff against a conflicting session or verified identity. Use the existing active conversation only. No chat storage changes, credential changes, automatic reads, new tools or inferred permission. Preserve the complete shared instruction, existing app behavior and free-only provider routes.
- Check both routes with synthetic multi-turn examples, assistant guesses, new chats, topic shifts, invalid dates and ambiguity. Replay the Preview 29 checks and verify the matching CI artifacts. No rollout, real inference, phone trial or Smart Import change.

## 2026-12-18 · 28 · Check corrected read requests before device handoff

- Implemented after plan `718fd643730b240c35fcbc73ecb4a157b54b3b6b`. Added Lite read-followup.mjs, its tests, chat.mjs integration and mock conversations in chat.test.mjs. CherryAiScreen.kt handles three clarification errors in Burmese. No change to archive formats, fixed instructions, tool permissions, knowledge pins, provider choice or protocol versions.
- For recognized short changes, the gateway walks adjacent user turns within the current request. It keeps the date or period, recorded agent and customer until replaced. No prior assistant message, previous-chat excerpt or saved note supplies these constraints. A correction contributes a scope check and guidance, never a tool request or a grant. Other conversation continues through the model and normal search planner.
- The guard checks conflicting sessions, date changes, labelled identities and ambiguity before supported read handoffs. A recognized read correction cannot be used to prepare a new entry or profile. Current-request directory validation and signed continuations still apply. New errors restore the pending question via the existing Android failure path.
- Local Gateway 406/406. Replayed 72 × 4 prompt checks, 12 additional prompts, 18 controls and six simulated v15 statement states per preference. This only verifies scripted routes. New offline tests include wrong sessions, missing identities, topic changes, assistant guesses, recovery of exact names, date boundaries and refusal of mismatched continuations. CI pending. No Dev rollout, actual inference or phone trial.

## 2026-12-18 · 29 · Spoken forms and name boundaries

- [Preview 30 source](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/0b25f89863909af813a98512c4870617e4295045) passed [Gateway 406/406 + dry run](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50240815658/job/154952701441), [B0 306/306 + probe 32/32](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50240815649) and [Hybrid 425/425](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50240815648). Android pending at this checkpoint.
- Separate language probes found that ညနေပွဲလေ and မနက်ပွဲမဟုတ်ဘဲ ညနေပွဲကြည့်ချင်တာ did not enter the short-correction path. A bare name containing ကို could be shortened as if it contained a postposition. Updated read-followup.mjs and read-followup.test.mjs to cover the particles, preserve name boundaries and leave screen questions with the ordinary planner.
- Local Gateway 408/408. All previous evidence, control and scoped statement checks passed. A new seven-turn simulation per provider allowed all seven matching requests and stopped six stale alternatives before a statement read. This does not establish model language quality. No new protocol, access, deployment, signing change or Smart Import work.

## 2026-12-18 · 30 · Seven linked turns and boundary checks

- [Preview 31 candidate](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/8eeb97626cc9202838e55ed250acf2abe22ad2cb) passed [408/408 Gateway tests and dry run](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50241171116/job/154953859722), [306 B0 tests and 32 probe tests](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50241170976), [425 Hybrid checks](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50241171455). Full Android checks pending.
- Compared all changed implementation and test files to the exact source. Added [Burmese cases, synthetic sequence and scripts](CHERRY_READ_CORRECTIONS_MM.md). Each mock provider preference accepted seven corrected reads and stopped six stale alternatives before statement handoff. A local day sweep covered 731 valid and 13 impossible dates and rejected 2,924 inconsistent actions. Replayed all three Preview 29 scripts without changing those fixtures.
- Scope is deliberately limited to recognizable short follow-ups within the active request. No general understanding score, long-term storage change, phone trial, deployment or actual inference. More complex phrasing still relies on model reasoning and separate validation. Keep the date, identity, natural-language and provider checks distinct.

## 2026-12-18 · 31 · Preview 30 and 31 builds verified

- [Preview 30](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50240815658) at [0b25f898](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/0b25f89863909af813a98512c4870617e4295045) and [Preview 31](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50241171116) at [8eeb9762](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/8eeb97626cc9202838e55ed250acf2abe22ad2cb) succeeded. Both B0 and Hybrid runs succeeded, as detailed in steps 29–30. The [latest Android job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50241171116/job/154953860118) checked the signature and isolated preview package `com.myanmar.ledger2d.cherryailite`, versionCode 31.
- Verified GitHub archive digests for all four ZIPs, the APK package names and both extracted APK hashes against the CI logs. Compared XML test class/method names and lint counts by severity and rule with Preview 29. Each Android build passed all 1,451 tests with no failures, skips or errors. Both still have 121 lint warnings and 19 hints.
- APK SHA-256 for 30 `36d470d9cde55d11933cf140d25d3720768010888652556e84107bf4c9af7d43`. APK SHA-256 for 31 `cf852a3dde4a9d5756cf3efa11abcfb058d33ce21475fde156f490f748d7473e`.
- [Correction review and replay](CHERRY_READ_CORRECTIONS_MM.md) checked against published documentation. The new error messages are in the APK. The server-side correction logic is still offline and cannot be enabled by installing an APK alone. No installation, signing changes, Dev rollout, real model or live account data used. Treat actual end-to-end answers and the untested phrasing listed in the review as open.

## 2026-12-18 · 32 · Plan for clarification across completed turns

- Confirmed feature tip `740652db0eaf28845742dde22d10bdd4c677635b`, §19.8 and Preview 31. The active chat currently keeps complete message pairs but has no question dates. Recomputing yesterday when a clarification arrives after midnight would move the ledger period. [StatementPeriods](../app/src/main/java/com/myanmar/ledger2d/core/domain/CustomerStatement.kt) anchors a statement week on Monday and ends Friday.
- Add an explicitly negotiated v16 extension with only a nullable phone calendar day per active user turn for supported relative phrases. Keep message text and old protocols intact. Bind dates to the existing continuation and retain the original day locally on completion. Missing or ambiguous time needs clarification. No timestamp, location, name or account in the added field.
- Constrain proposed reads for supported explicit requests and adjacent clarifications. Require labelled selections for duplicate names, fresh independent identity evidence, and no inferred recorded agent. Test both mocked routes, ambiguous and missing cases, date boundaries, a completed question then selection, changed context, archive reopen, protocol fallback and existing regressions. Preserve model control, local confirmations, signing, main, Build 2205, manual Import and existing rollout boundaries. No real data, deployment or phone checks.

## 2026-12-18 · 33 · Offline calendar and identity candidate

- Implemented [plan 32](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/1e67b8fee01b34d3e6ebc130531a7eebe3b565d7). CherryAiScreen captures the submission day once. CherryAiClient negotiates readDays after customerStatement. CherryChatArchive retains a nullable local day only for recognized relative phrases in completed questions. Old messages stay undated. Added two CherryChatArchiveTest cases. No change to displayed message content, archived search excerpts, or the v1–15 wire shape.
- Gateway lite/chat.mjs validates one nullable day per active user message for v16 and includes the vector in the grant digest. read-followup.mjs constrains supported statement and relative reads. A labelled ID selecting a previously named person needs fresh matching name evidence. Explicit replacement, incomplete scope and ambiguous phrasing are distinguished. The provider still decides what to ask and whether to call a tool. No added read authority or automatic save.
- Local suite 415/415. Tests in chat.test.mjs and read-followup.test.mjs include a complete mocked clarification on both routes, revalidation, mismatched names, day drift, missing role and rejected continuations. Adapted the earlier 72 retrieval prompts to v16. A commission help question initially lost its passages, so narrowed the direct statement check, added a regression and reran 72/72 per route. Six financial fixtures and the seven-turn replay also passed per route. Android tests, artifact and exact CI pending. No deployment, phone, new permission, owner record or real model used.

## 2026-12-18 · 34 · Calendar evidence and diagnostic correction plan

- [Preview 32](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50245392560) at `9c9a384d1f12964f05c6b7b86442d14d7c699b19` passed the 415 Gateway tests and Worker dry run. [B0](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50245392609) passed 306 contract and 32 probe tests. [Hybrid](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50245392598) passed 425. Full app still running.
- Cross-checked 4,018 phone days from 2020 through 2030 against Python calendar arithmetic. The helper allowed 12,054 expected requests and blocked 48,216 mismatched date, session or identity variants after a synthetic labelled selection. Replay to follow in the review.
- Found a stale explicit protocol list in CherryDiagnostic.kt. v16 still has six older-chat hits but its receipt would incorrectly say unsupported. Correct the display and add a capability-only relative-day indicator with a CherryDiagnosticTest regression. Do not expose calendar values in receipts. No change to the history allowance or permissions. Verify the final APK, tests and lint against Preview 31.

## 2026-12-18 · 35 · Diagnostic capability correction

- Implemented [step 34](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/2864b9e2aa0ea1862f9832686b151479c3f06a00). CherryDiagnostic.kt reports the supported six-hit limit from v4 to v16 and shows whether relative read days were negotiated. The diagnostic gets no day values. CherryDiagnosticTest.kt covers v3, v15 and v16.
- This update changes only the diagnostic receipt, its unit test and this log. No change to reads, activation, app data or Gateway code. Verify the exact combined candidate and note Preview 32's final state. Android CI pending.

## 2026-12-18 · 36 · Offline clarification replay

- [Preview 33](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50245759586) at `626c068ac81c11adf05fd8724002a154fedc3f18` passed Gateway 415/415 and Worker dry run. Android jobs for 32 and 33 pending. Only the full-app workflow triggered for the receipt-only change. B0 and Hybrid evidence in step 34 applies to its parent code.
- Added [Burmese examples and reproducible tests](CHERRY_READ_CLARIFICATION_MM.md). Ran the embedded scripts from the candidate root. 73 focused tests passed. The Python comparison reproduced step 34. Crossing labelled reply order, missing fields, original selector form and direct/compound evidence produced 64 compatible and 256 blocked guard decisions. These are synthetic helper cases. They do not prove that the model will ask well, that a physical phone will preserve state or that free-form answers will be accurate.
- Keep Smart Import, phone acceptance, live model checks and rollout separate. Record test outcomes at the exact commits above.

## 2026-12-18 · 37 · Preview 32 and 33 checked

- [Preview 32 Android](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50245392560/job/154967670551) at `9c9a384d1f12964f05c6b7b86442d14d7c699b19` succeeded with 1,453 tests. APK SHA-256 `4e90fe6168e371d1a62ec0778401123d102d319dd09b05e69f550120552c9265`.
- [Preview 33 Android](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50245759586/job/154968894218) at `626c068ac81c11adf05fd8724002a154fedc3f18` succeeded with 1,454 tests. APK SHA-256 `1028eb74f2aa52dc406ea0086a90197a3ca1259319edc94e116390fd254c053d`. [Gateway](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50245759586/job/154968893618) passed 415 tests and dry run. Preview 33 includes the corrected diagnostic capability indicator. No B0 or Hybrid workflow was triggered by that diagnostic-only change. See step 34 for the prior paired runs.
- Verified all four archive SHA-256 digests against GitHub and the extracted APK digests against CI. CI verified both signatures. Confirmed the isolated manifest package `com.myanmar.ledger2d.cherryailite` and version codes 32 and 33. Confirmed the extra diagnostic label in 33. Compared XML class/method counts with Preview 31. No prior case missing, no errors, failures or skips. Two additional archive tests in 32 and one more diagnostic test in 33. Lint is unchanged by severity and rule (121 warnings and 19 hints).
- Re-ran all three published [clarification examples and checks](CHERRY_READ_CLARIFICATION_MM.md) from the branch source. Results matched step 36. Mocked providers, Robolectric and dry run only. The APK alone cannot enable a newer Gateway. No change to production, main, Build 2205, signing, manual Import, installs or live account data. No physical device acceptance or actual model accuracy claim.

## 2026-12-18 · 38 · Plan for read outcomes and recovery

- Verified feature tip `7a069b66519c71d8a8b463830abedcc096ea61f5`, §19.8, the governing register and Preview 33. Reviewed Gateway result validation, ordered continuations, compound dependencies, active chat constraints and Android scoped reads, identity cache and diagnostics. A unique match was accumulated indefinitely within a request even after a later lookup failed. The generic diagnostic wording also joins empty and zero.
- For v16, separate unavailable, blocked, missing, ambiguous, empty, pending, partially completed and confirmed-zero evidence in model guidance from validated results. Keep original tool payloads intact. Invalidate outdated role evidence on failed resolution on both sides. Verify the existing receipt fields against phone observations and distinguish local outcomes in diagnostics without recording user fields. Respect old protocol compatibility, model tool choice and permission boundaries. No automatic retry.
- Test both mocked adapters, dependent compound steps, a disappearing identity, fresh resolution after failure, topic changes, arithmetic with unknown inputs and all earlier regressions. Check exact CI and artifacts. No changes to main, Build 2205, signing, manual Import, deployment or owner data. Real model and physical phone tests remain separate.

## 2026-12-18 · 39 · v16 read outcomes and identity recovery

- Implemented [step 38](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/ba6eed45401efd7eaf57482a1a53f10630ce5f50). Gateway lite/read-outcome.mjs and chat.mjs generate per-read guidance from validated facts, preserving the actual tool result. The v16 handoff uses current identity evidence. A failed resolution clears that role. A failed statement invalidates its pair. Later unique evidence can establish the identities again. A blocked dependency was never read. No automatic retry, extra model or new tool.
- CherryCustomerStatement.kt mirrors this v16 request-local behavior. CherryAiClient.kt checks the receipt status, nullable readEmpty and exact directory resolution against the local observation before continuing. Existing compound counts are still checked. CherryDiagnostic.kt separates no hits, no entries, no draw evidence and zero counts for v16. No new message fields or live rollout.
- Local Gateway 423/423 passed. chat.test.mjs and read-outcome.test.mjs cover two provider adapters, stale lookups and revalidation, mixed results, a topic change, unknown versus zero payouts, saved 00 and rejection of a fabricated sum. CherryNativeReadTest.kt and CherryDiagnosticTest.kt add four Android regressions. Exact Android and CI evidence pending. Scripts use synthetic data. Model-generated prose and physical phone behavior remain unverified.

## 2026-12-18 · 40 · Read outcome review and offline replay

- Candidate `35a2ef061cc3ca911e81f4b5d0c7ce843c7e0678`. [Gateway](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50254986526/job/154999229381) 423 passed and Worker dry run succeeded. [B0](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50254986459) 306 contract plus 32 probe tests passed. [Hybrid](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50254986585) 425 passed. Android full-app job pending.
- Added [Burmese answer examples and recovery checks](CHERRY_READ_OUTCOMES_MM.md). Ran the embedded 89 focused tests and an independent 4,096-case helper matrix. 256 allowed and 3,840 blocked as expected. The four observations in each sequence are validator inputs for a single pair, not repeated tool dispatches. Guidance excluded the fixture names.
- Replayed the answer review on v3, v15 and v16 where applicable. All 72 passages retained per route, 12 fresh prompts and 18 controls passed. Six financial fixtures per route passed for both statement versions. The seven-turn replay accepted 7 and blocked 6 stale proposals per route. Reproduced the earlier 731-day and 4,018-day sweeps and 64 compatible / 256 incompatible role cases. No live access. Changes to handoff guidance do not prove final model wording.

## 2026-12-18 · 41 · Preview 34 verified

- [Preview 34](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50254986526) at [35a2ef06](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/35a2ef061cc3ca911e81f4b5d0c7ce843c7e0678) passed. [Android](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50254986526/job/154999224320) 1,458 tests, no failures, errors or skips. Verified both downloaded ZIP digests against GitHub and compared test names and lint by rule and severity against Preview 33. All earlier tests were present. Four new cases covered receipt mismatch, role recovery, compound failure and diagnostic wording. Lint remains 121 warnings and 19 hints.
- CI checked the isolated APK signature and version code 34. Verified the extracted APK SHA-256 `5f45429aa30b07b3610d4d1adf333b132af0d3ec8c5db8513f40e5aca720b2f6` against the log, isolated manifest package `com.myanmar.ledger2d.cherryailite`, receipt class and updated diagnostic labels. Gateway, B0 and Hybrid checks at this commit passed as recorded in step 40.
- Reproduced both published [review scripts](CHERRY_READ_OUTCOMES_MM.md), 89 focused checks and all 4,096 synthetic combinations. This verifies scoped handoffs and receipts. No real provider responses, deployment, phone installation or owner acceptance. A matching Gateway is necessary for new model guidance. Smart Import remains deferred.

## 2026-12-18 · 42 · Commission comparison plan

- Confirmed feature HEAD `556dd65d01568ac67326303bffc4c5ca076e2f50`, §19.8, Preview 34 and the branch-specific paths in step 11. Traced LedgerNav, dashboard, AgentStatementWorkspace, AgentLedgerReportResults, LedgerViewModel, repositories and SQL. The report and Cherry session summary use stored entry commission. CommissionReviewScreen uses a separate net ledger with confirmed rebate snapshots. The report field name savedNetCommission is not sufficient evidence of post-rebate net. AgentLedgerFrame reverses the calculator pair for receive/pay display.
- First verify with disposable Room records, using the native statement calculator, net ledger, saved rates, session summary and actual rebate confirmation path with simulated export callbacks. Cover two equal gross values, different rebates, pending winner, zero, no confirmation, invalidated terms, orphan rows, unavailable and isolation. Confirm no changes to stored terms during reads.
- Reinforce existing model guidance for single and compound reads. Check both mocked adapters, prior protocols and full preview CI. No new remote read or write in this first checkpoint. Keep original data, manual workflows, main, 2205, signing, deployment and device acceptance separate. Review any extension only after these comparisons.

## 2026-12-18 · 43 · Commission evidence candidate

- Implemented [step 42](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/a6acefe0533d74df07e0e2eb4e8190842d883459). Added CherryAgentCommissionTest.kt for isolated Room comparisons. Real app DAOs, rebate repository with a simulated export callback, report and net calculators, user directions and Cherry session reader. No real account, JPEG, device or deployment. Android execution pending CI.
- Gateway lite/read-outcome.mjs and chat.test.mjs now identify saved session commission as pre-rebate in v16 guidance, including compound input. No rate-based reconstruction, assumption of payment or change to earlier protocols. Direct and compound mocked provider calls preserve the original result. Unavailable or empty evidence does not assert commission.
- Local Gateway 425/425 with the pinned knowledge index verified. Pending exact CI and archive checks. No new read scope at this checkpoint.

## 2026-12-18 · 44 · Commission workflow and independent query replay

- [Burmese comparison and SQL reproduction](CHERRY_AGENT_COMMISSION_MM.md) at [Preview 35](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50258418294). The report and rebate SQL on in-memory SQLite returned equal stored commission of 15,000 for the two agents, different rebates of 5,000 and 8,000 and corresponding net of 10,000 and 7,000. The two separate due directions are user receives 75,000 and user pays 85,000. Dropping the permitted rate below the saved rebate rate exposed the conflict. Removing the source left the saved allocation in the rebate query. This query check does not exercise Room or Compose.
- [Gateway](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50258418294/job/155010709035) 425 passed and dry run successful. [B0](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50258417127) 306 plus 32 probe tests passed. [Hybrid](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50258417006) 425 passed. Android app still running. Earlier retrieval, conversation, date and outcome replays matched, including the 72 passages per mocked adapter, six financial handoffs and 4,096-case recovery matrix.

## 2026-12-18 · 45 · Preview 35 verified and scoped single-agent read plan

- [Preview 35](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50258418294) and [Android](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50258418294/job/155010708938) at `ef8dd4d16d2389d13be453b00492112b092ebc32` passed. 1,462 Android tests passed with no failure, skip or error. All earlier cases remain, including four new Room comparisons in CherryAgentCommissionTest. No lint change by severity or rule (121 warnings and 19 hints). Checked both GitHub ZIP digests, manifest package com.myanmar.ledger2d.cherryailite and extracted APK SHA-256 `99339766359715941904123f168ffdb7ed4a76f132c8af48202734685107fa59` against the CI log. CI verified signature and version code 35. See step 44 for Gateway, B0 and Hybrid.
- The comparisons now support a separate negotiated v17 read under §§19.5–19.8. Keep views distinct. One explicitly identified agent, 1–31 inclusive days, optional session. Require fresh agent resolution on both sides, enforce recognized user corrections, decline an ambiguous or all-agent scope. Report view uses stored amounts and saved winners for completed due directions. Commission view returns aggregate gross, saved rebate, native adjusted net and completeness/conflict evidence. A missing confirmation is distinct from a confirmed zero, conflict keeps net unknown. Use existing calculators in a transaction. No names or individual entries in the new result, no customer-statement fallback, payments, export or mutation. No new permission or data migration.
- Check v16 exclusion, signed continuations, mismatched results, disabled or missing data, name collisions, dates, pending, zero, stale and orphan rows and direct handoff on both routes. Keep main, Build 2205, signing and installations intact. No deployment, live data, provider or phone test.

## 2026-12-18 · 46 · Single-agent report and commission candidate

- Implemented [step 45](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/8f378f17e427eabe689620391a8b83626af558f9) on the feature branch. v17 adds agentReport after readDays and binds negotiation into the request digest. Gateway lite/agent-report.mjs, agent-loop.mjs and chat.mjs handle catalogue, bounded input, fresh agent evidence, native handoff, continuation and exact output checks. read-followup.mjs checks user-stated scope, session and view. read-outcome.mjs distinguishes partial, missing confirmation, zero and reconciliation. No report on protocols 1–16.
- CherryAgentReport.kt reuses saved rates, stored entry commissions, saved winners, native agent settlement and the net ledger in a transaction. CustomerCommissionRebate.kt shares the unchanged original SQL text with a scoped Room projection. No schema migration or write. CherryCustomerStatement, CherryAiClient, CherryNativeRead, CherryAiScreen and CherryDiagnostic cover independent device identity, status, receipt, errors and negotiated capability. REPORT and COMMISSION return different fields, never an export, payment or raw ledger records.
- Local Gateway 432/432. First v17 replay misclassified a commission explanation. Required an explicit agent selector for the report guard and added a regression. Both mocked routes now retain 72/72 passages, six financial handoffs and seven correct / six blocked correction proposals. Added agent-report.test.mjs and chat.test.mjs plus CherryAgentCommissionTest and CherryDiagnosticTest cases. Exact Android results and CI pending. Real phone, live provider and rollout untested.

## 2026-12-18 · 47 · v17 offline comparison and read handover

- [Preview 36](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50288411446) at `6ea17fce63cee675389e4f73a1632c94e8e5290a` passed Gateway 432/432 and Worker dry run. [B0](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50288411514) passed 306 contract and 32 probe tests. [Hybrid](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50288411620) passed 425. Full Android app pending.
- [Burmese examples and executable comparison](CHERRY_AGENT_COMMISSION_MM.md) now cover both views. SQL replay on both source revisions matched for stored and adjusted commissions and both due directions. Verified original union query string unchanged and checked the v17 projection excludes other agents and dates. Independent validation sweep accepted 4,440 report and 1,660 review cases, rejected 13,300 mismatches. Tested prior v3/v15/v16 and v17 evidence replays, date boundaries and prior recovery checks with synthetic data. No live service or phone test.

## 2026-12-18 · 48 · Preview 36 verified

- [Preview 36](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50288411446) succeeded at [6ea17fce](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/6ea17fce63cee675389e4f73a1632c94e8e5290a). [Android](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50288411446/job/155112115764) 1,466 passed, no failures, errors or skips. XML comparison retained all Preview 35 cases and added four covering the two native views, stale and missing evidence, role checks and negotiated diagnostics. Lint stayed at 121 warnings and 19 hints with identical counts per rule. Gateway 432, B0 306 plus probe 32 and Hybrid 425 passed at the same commit.
- Checked the GitHub digests and integrity of both ZIPs. CI verified the APK signature and version code 36. Confirmed isolated package `com.myanmar.ledger2d.cherryailite`, new reader, scoped query and capability in the APK and matched extracted SHA-256 `01d2fbbdf2c4fd364bc3353073fcbeaaaf2250051b281fbd479685cc05ef1b88` with CI. Do not assume in-place upgrade compatibility.
- Repeated both published [commission checks](CHERRY_AGENT_COMMISSION_MM.md). Exact SQL comparison and 13,300 rejected arithmetic variants reproduced. The feature supports one explicit agent, a requested view and at most 31 days on compatible v17 peers. It does not expose an all-agent tool, cross-view conversational guarantee, payment, export or underlying customer records. Both cloud model routes were mocked. No permission, schema, signing, main, 2205, live data or manual Import changes. No worker deployment or physical phone acceptance. The APK alone cannot activate v17.

## 2026-12-18 · 49 · Plan adjacent agent report follow-ups

- Start from verified Preview 36. Trace a dated Burmese agent report through net commission, evening only, an explicit replacement or a two-agent comparison. Also check switching to a named customer statement.
- Reuse only adjacent user constraints and phone dates. Require fresh exact identities and separate validated results in the same request. Test duplicates, missing dates, negative wording, stale evidence, interruption, missing values and large integer differences. Do not broaden to all agents.
- Retain model-led tool choice and existing v17 permissions. No new reader, deployment, real data, signing, main, Build 2205 or Import changes. Record offline evidence, CI and the handoff for the next reviewer.

## 2026-12-18 · 50 · v17 scoped follow-ups implemented, CI pending

- Added adjacent Burmese view, session, explicit replacement, named customer statement and two-agent comparison checks to the Lite Gateway. Reuse only linked user constraints, including the originating phone day. Both agents require fresh, distinct identities before either report. A name plus labelled ID can clarify a duplicate. An explicit replacement exits comparison.
- Model chooses existing tools. Compare separate, validated same-scope receipts in user order using integer arithmetic. Keep missing coverage, incomplete confirmations, pending draws, conflicts, changed identities and interruptions out of differences. No new tool, permission, persistent state, phone payload or change to the v17 contract.
- Locally passed 441 Gateway tests including nine new tests, both simulated adapters and the v17 help and read replays. Repeated the 4,440 report / 1,660 review arithmetic sweep with 13,300 mismatches rejected. Exact CI, artifact verification and review note pending. No provider or physical phone acceptance.

## 2026-12-18 · 51 · Follow-up review and offline replay

- Added [Burmese review and reproducible checks](CHERRY_AGENT_FOLLOWUPS_MM.md) for [3ded32f6](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/3ded32f6c3ad3b6ef092a554c21f75d3d84142c3). Checked both examples from the repository root. The focused suite passed 96 tests. For all 366 phone days of 2024, two views, three sessions and name or ID as the second agent, 8,784 valid proposals passed and 79,056 conflicting or insufficiently verified proposals were denied. These are scope checks, not model completion counts.
- Repeated the earlier help and handoff replays including v3, v15, v16 and v17, date, stale session, role and unavailable-result checks. Both provider routes use synthetic responses. New code is confined to Lite agent-followup, read-followup, chat and tests. No new phone contract. Two sequential reads may observe different snapshots. Live phrasing and spontaneous tool choice are unverified.
- [Gateway](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50291315609/job/155121889850) 441 passed with Worker dry run, [B0](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50291315678) 306 plus probe 32 and [Hybrid](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50291315654) 425 passed. Android app regression, lint and package verification pending.

## 2026-12-18 · 52 · Preview 37 verified

- [Preview 37](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50291315609) at [3ded32f6](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/3ded32f6c3ad3b6ef092a554c21f75d3d84142c3) passed. [Android](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50291315609/job/155121890156) 1,466 passed with no errors, failures or skipped tests. The case list matched Preview 36. Lint still has 121 warnings and 19 hints, counts unchanged per rule. Gateway 441, B0 306 plus probe 32, Hybrid 425 all passed at that revision.
- Verified both artifact ZIPs against the GitHub digests and CRCs. The job verified the APK signature, version code 37 and package com.myanmar.ledger2d.cherryailite. Matched the extracted APK SHA-256 `20c93b1e88e1c810202081fe112e7bea60d954b812ab24807a542e89a4026f72` and checked the package in its manifest. The APK v2 signing certificate SHA-256 differs between Preview 36 (616a5f0e) and 37 (8d6b7557). Do not install over the earlier build or uninstall to work around this. No signing or install changes.
- [Burmese follow-up review](CHERRY_AGENT_FOLLOWUPS_MM.md) and step 51 cover offline evidence and limitations. This increment changes Gateway code only. An APK alone does not activate the new behavior. No Dev deployment, live provider, phone acceptance, real ledger data, main, 2205 or Import changes.

## 2026-12-20 · 53 · Verify the handoff and isolate the candidate

The ZIP in commit 8b83318f38609c4abec01f5e28a0c9ac44907b9e matches the supplied ZIP (Git blob 385a8f914ad4f6a55f702a13d354844a5b3b5796). All 43 manifest checks passed. The full checkout at 0cba0fb9f2b61df0d5666a7080efe4832f8fedf1 passed git fsck. Checked 37 original blob IDs and 60 absent paths. Plan and limits are in §19.9. Run the existing read-only preview workflow on this branch for Android checks.

## 2026-12-20 · 54 · Integrate the v53 candidate

Applied 001–043 to the full pinned tree, each with patch --dry-run and --fuzz=0 followed by the real application. No offsets or rejects. 97 source and test paths, 9,499 insertions and 410 deletions. git diff --cached --check clean. The attached coverage inventory records proposal scope, not Android acceptance. In experiments/cherry-cloud-gateway, node lite/build-knowledge.mjs verified 53 documents and 637 chunks. Node 24.24.0 with node --test on every *.test.mjs passed 534/534 with no skips. Android and follow-up checks pending. Only the preview workflow branch filter is extended for the isolated build. No deployment.

## 2026-12-20 · 55 · Recheck the Preview 37 follow-up in v53

At 7e93464571da543794fa0cef1c8cc169f393ce14 the original compound Burmese edit replay negotiated v24. Added two v53 cases in experiments/cherry-cloud-gateway/lite/chat.test.mjs with report discovery and both scripted adapters. Reviewed CherryAiClient, CherryAiScreen, CherryNativeRead and CherryAgentReport. The displayed date, session and identity must still match on approval. The native report uses NetCommissionLedger and AgentStatementCalculator. Profile, entry and settings receipts are read separately from their writers.

Changed the agent and evening session together and retained the date across a midnight boundary. The mock rejected altered ID, session and date results, duplicate and missing names and an unavailable directory. A scripted stop on cancellation or uncertain replacement made no native call. This checks transport and scope validation. Actual interpretation and the device confirmation dialog remain untested. All Gateway Node tests passed (536/536). The offline hybrid workflow command passed (426/426), including overlapping Gateway tests. No counts are additive.

## 2026-12-20 · 56 · Isolate Settings fixture dispatch

[Preview 38](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50636696812) passed the Gateway job. Android was still in the Gradle step after 14 minutes. CherryNativeReadTest used runBlocking on the paused Robolectric main looper while describeReview dispatched to IO and requested a Main snapshot. Use the coroutines test override for this in-memory fixture only, restoring Main in finally. The actual UI dispatcher, database work, read checks and assertions are unchanged. Rerun the full preview suite with the v53 correction fixtures. Compare the APK package, certificate and results to Preview 37.

## 2026-12-20 · 57 · Diagnose seven Android failures

The first run ended cancelled. [Preview 39](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50638276508) compiled and ran 1,500 tests at 6a7e84cbc01b1f236ed091e2a54bbfa27d50d603. The Settings fixture completed. Three local page tests failed in WorkManager startup before checking pagination. Isolated their Robolectric application while keeping SDK 28 and all assertions. Four Gallery source contracts still expected the earlier predicates. Require the added reviewedFinished guard, terminal receipt and original permission, rendering and money checks. No production change. A separate reverse dry run and application of patches 043 through 001 from the initial integration returned app and experiments exactly to the pinned tree with no offsets or rejects.

## 2026-12-20 UTC · 58 · Verify Preview 40 and the signing boundary

[Workflow 50656382731](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50656382731) built commit `114e9b90c2453506685470aecea1919d6d76a2d4` on the isolated integration branch. Only the preview CI branch filter was extended. The full preview Gradle command ran testDebugUnitTest, lintDebug and assembleDebug. No release or Dev deployment.

- [Android](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50656382731/job/156309138219) ran 1,500 tests, zero errors, failures or skips. Compared XML by class and case name with Preview 37. All 1,466 prior cases remain and 34 were added. All seven Preview 39 failures now pass. Robolectric Room checks do not certify phone behavior.
- Lint recorded 130 warnings and 19 hints, up by seven UseKtx and two ApplySharedPref warnings. Receipt journals check commit() results before proceeding or reporting success. Keep those durability checks. No warnings were suppressed.
- [Gateway](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50656382731/job/156309138478) verified 53 documents, 637 chunks, 536 passing tests with no skips and a dry-run Worker bundle. No provider requests or phone data.
- Rechecked both GitHub artifact digests and archive CRCs. Checks ZIP SHA-256 `7d20b01ec3d2ea823cd7abc0a0970bc902f6018dd847333bed758963391638e7`. APK ZIP SHA-256 `a3ca5a64ba7636cac46eb25c3ee0786da51185e33b5d4162a3f8aac5399f5832`. The extracted APK matched the job SHA-256 `6e57597f89efd11be5bb0e9112811c332801e3400ddf14c07ac79b25f2787eca`. Verified com.myanmar.ledger2d.cherryailite, version code 40. CI apksigner verification passed.
- Extracted v2 signer SHA-256 for Preview 37 `8d6b755720ec82839d17c64a70829d9ebe0e9dbc90d4c2719f7eebaabd1a13a3` and Preview 40 `108e562e95b0d34c45e310d3931f61b17cd03f8809e11636eec40cbeb9ab7e41`. Preserve the existing installation and data. A matching certificate or separate test environment is needed for device work. The APK alone does not activate a v53 Gateway.
- Protected main, original feature branch, Build 2205, signing settings, permissions, database schema and Smart Import are unchanged. Actual Gallery saves, restart, provider wording, usage and device acceptance remain open.

## 2026-12-21 · 59 · Review eight bounded routes before the next preview

Verified the GitHub and local tree 32052c97c92121e9107683f71ea6bd525f61acb9. CustomerRiskReviewResults shows the first eight losses in stable ascending profitLoss order. AnalysisCalculator emits 00 through 99. AgentDigitGrid already owns search, filters, sort and empty digits. Reuse those presentations. Keep mixed recorded ownership unavailable for customer-only risk when it cannot be attributed to the approved agent. Preserve manual profile, winning, history and rules actions. See the Preview 41 plan in §19.9.

## 2026-12-21 · 60 · Reuse reviewed dashboard data

Verified the native 00–99 order and stable ascending loss sort. Gateway read guidance now supplies only the first eight loss digit IDs for complete and verified Quick Review details. An unavailable result offers a manual scope check without guessing the cause. Single-digit evidence never supplies a whole-draw ranking. Both scripted adapters and all 537 offline Node tests passed. CherryDigitSheet reuses AgentDigitGrid after the response and archive complete. The in-memory grid checks ordering and totals and is dropped on the next turn, disconnect or archive change. No new native authority.

## 2026-12-21 · 61 · Chat and Diagnostics candidate

Added a shared drawer, Companion and Focus header, local animated cherry, reduced motion, native screen shortcuts and safe styled answer text. Only the two visual preferences persist. Selection and original copy are local. Opening a shortcut still requires the native Open button. Corrected Diagnostics for six older-chat hits at v21–53 and added individually negotiated v45–53 capability labels. No changes to provider routing, quotas, ledger calculations, signers or Smart Import. Android checks and actual visual acceptance pending. The fixed Home entry and header intro do not yet cover full floating placement and return. No current device, Gallery, quota or real provider claims.

## 2026-12-21 · 62 · Home position and transitions

From 25e3e2d95ba471e52abdfcbea76d206da83b636c keep a normalized Home position in the free leading header gutter. This replaces the fixed entry mentioned in step 61. Clamp after resize, support drag and accessibility actions and use separate preferences from Quick Entry. Animate from the measured entry to the center and measured header and back, with a skip target and reduced-motion path. Do not start model calls for transitions. Added a Robolectric Compose layout test for a Burmese response, light and dark modes and reduced-motion Focus switching. Recheck the exact candidate before accepting.

## 2026-12-21 · 63 · Verify first UI build and production ancestry

[Preview 41](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50705417520) passed 1,505 Android and 537 Gateway tests. The local hybrid workflow selection passed 426 tests with overlap. Verified the base commit, complete tree differences, original APK and signer against the pinned Android release workflow. [Release review](CHERRY_2205_RELEASE_REVIEW.md) describes the upgrade path without enabling a release or changing signing. [Eight route review](CHERRY_V53_COVERAGE.md) separates direct tools, on-device inspection and manual operations. The subsequent Home transition candidate requires its own checks.

## 2026-12-21 · 64 · Preview 42 offline verification

[Android](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50705994911/job/156465502284) and [Gateway](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50705994911/job/156465502562) succeeded at fea2784cfe945edc5ecf2d3211c25474f296cf5b.

- Android Gradle unit tests, lint and isolated debug build succeeded. The XML comparison retains all 1,500 Preview 40 cases plus seven new cases, 1,507 passed, no failures, errors or skips. Checks include a reduced-motion Robolectric Compose layout with light/dark Burmese text and Focus toggling, normalized rail positions, safe formatted text, reviewed grid checks, fixed menu routes and Diagnostics. The test checks dimensions and state, without certifying visual quality or real touch behavior.
- Lint has 134 warnings and 19 hints. Three UseKtx suggestions for visual preferences and one ModifierParameter naming warning are new. No suppressions. Kotlin also reports deprecated UI calls including clipboard and drawing APIs.
- Gateway 537 passed with no failures or skips. Knowledge 53 documents, 637 chunks. Worker dry run only. The 426 local hybrid checks overlap with Gateway tests. No paid usage, live provider checks, device sessions or deployment.
- Downloaded the two artifacts and compared the GitHub SHA-256 digests and ZIP CRCs. Checks artifact 17398147912 digest `3937e1e3e138879a0481ed05a813ee5b51d16b7d8267de8db3210554bfe41d40`. APK archive 17398930647 digest `c7660606c9c0cd6059752f3d06dedb39790eda46b280c3910a8ad2d809d693b2`. Extracted APK digest `3ea664a69710d21841a16d29ec3cce801cec230882b00da87c4e17676d3ac934` matches CI. Package com.myanmar.ledger2d.cherryailite, version code 42. apksigner passed. The extracted v2 signer digest `bc329844fce0986dc34f7649e2dcefc63d610a2de30d8e0c50e08d9447ee42c2` differs from Preview 40 and the Build 2205 release.
- Pending on device: Home position after resize, transition skip and exit, keyboard and draft behavior, long reply scroll, Burmese text size, accessible controls, both providers, consent, mixed ownership, duplicate confirmation, account receipt recovery, Gallery denial and restart. Check actual source availability for quota and usage, never infer billing. Keep temporary Settings Diagnostics until acceptance. No changes to the existing Smart Import flow, main, 2205, signing or live data.

## 2026-12-21 · 65 · Restore the foundation priority

- The owner explained Smart Import and clarified the order of work. Keep that design for later. Resume the outstanding Cherry AI work first. No integration into the original 2205 installation until everything has passed testing, including actual phone use, and the owner accepts the result.
- Reviewed the Preview 42 checkpoint, §19.8, the eight partial areas and the release review at ee7920ea861fa61b762c01cc663d52356af0b7c8. A link to a native screen gives manual access. It does not prove that Cherry completed a task. Check each area against the approved scope, starting with Agent and Customer workflows, then Quick Review, Live and winning, Analysis, Research and Better Data.
- Recorded the deferred design in the master plan and corrected the decision register. Documentation only. Check the diff for whitespace and changed paths. No runtime changes, fresh APK, deployment, live provider run or phone acceptance. Preserve main and 2205.

## 2026-12-21 · 66 · Preview 42 route audit and Android candidate

Reviewed the eight rows at 673413034728dbae61da8fe89dfe1b46c7f1831d. Extend the reviewed dashboard contract through a negotiated v54. Keep private contact and photo editing, transfers, clipboard, live refresh, winner changes, locks, archive capture and rule selection in the original screens. Use validated saved-draw evidence for Live reconciliation.

Implemented Android reads for current versus draw rates on both profiles, group totals for one digit, explicit customer-wide Quick Review, long-range statistics, all-history research summaries and native Better Data rankings. Extended Room and archive fixtures. The original single-agent guard still refuses mixed ownership. Android advertises the extra capability only after page resume. No new reads until a matching Gateway negotiates it. Diff whitespace passed. CI and Gateway integration pending.

## 2026-12-21 · 67 · Gateway v54 and reviewed display

At Android predecessor 86cfa9029c2c8c9b16ee2ee6849bd909b67096bc the Gateway still negotiated v53. Added seven typed variants of read_dashboard_detail with opt-in negotiation after page resume, strict fields, version-bound continuations, verified identities, current-parent checks and result validation. Added derived draw discrepancy labels to the existing read path. The grouped digit sheet presents the selected row per agent without filling the other 99 digits with zeroes.

Local checks passed on Node 24 with the Gateway workflow test glob (540 tests, both providers mocked), knowledge verification (53 documents, 637 chunks), the overlapping hybrid workflow glob (426 tests) and git diff --check. The next preview must pass Android, Gateway and Worker dry-run checks. No activation, real data, device test, Smart Import or release changes.

## 2026-12-21 · 68 · Preview 43 Android result

[Preview 43](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50713313560) at 86cfa9029c2c8c9b16ee2ee6849bd909b67096bc passed Android unit tests, lint, the isolated debug build and signing verification. Compared the checks archive (17401945812) with Preview 42. All 1,507 cases were retained with no failures, errors or skips. Four native fixtures contain extra assertions for v54. Lint remained at 134 warnings and 19 hints. The Gateway in that commit still negotiated v53. Do not use this intermediate build as the combined candidate.

## 2026-12-21 · 69 · Combined protocol and scope checks

At b6d8a1bc2f3b61d14199baac3c40b09492c8c92e the [Gateway job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50713998088/job/156490770664) passed 540 tests and Worker dry run. No rollout. Local supplemental checks used temporary copies of the existing scripted Gateway tests with synthetic data only.

- Compared the actual Android status query with the handler. The complete query negotiated v54. Removing any one of the 52 parameters stopped negotiation at the corresponding predecessor. The seven new dashboard names matched Android exactly.
- Replayed fourteen selected v45–v53 cases with v54 substitutions, including scoped correction in Burmese, cancellation, earlier feature availability, Quick Review, page recovery and prior-version checks. These overlap the main suite.
- Both mocked providers accepted 20 ordered agents, a full customer-wide 100-digit scenario and a two-session stored draw conflict. A 21st row, reordered IDs, omitted stake or a 99-row full scenario was rejected.
- Synthetic help, agent-report and voucher tasks retained five initial tools and 2,877 schema bytes on both v53 and v54. The dashboard schema grows on discovery. Request bytes do not establish actual usage, latency or price.
- Updated the [coverage matrix and device scenarios](CHERRY_V53_COVERAGE.md) and master plan. Full Android results for the combined candidate follow separately.

## 2026-12-21 · 70 · Preview 44 verified offline

[Android job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50713998088/job/156490770298) passed unit tests, lint, debug packaging and apksigner verification on the same commit as step 69. Compared XML test identities with Preview 42. All 1,507 remained and one grouped-digit sheet test was added. Total 1,508, zero failures, errors or skips. Lint counts unchanged at 134 warnings and 19 hints.

- Verified both downloaded GitHub ZIP digests and CRCs. Checks 17401632497 SHA-256 `a7027c3dc6e379c44046338c40adaf6632ce5e21bde525d11ffed4d44e2b9d5b`. APK archive 17401743215 SHA-256 `77a2dd215f6607c961c4246507e3fb35fcee15d5ff6c66147f4acb8e0d0b732e`.
- Extracted APK SHA-256 `edc6b56a3d030e60a513260cf7713cfab7a9361cb3ac66700db1df363c2ac2c3` matches CI. Package com.myanmar.ledger2d.cherryailite, version code 44. Signer certificate SHA-256 `f04ed8ad5c81cd7b462acfbec9a87d836c09a8084578f012ce66a2f8a742eb81` differs from Preview 42. Do not uninstall an existing app or clear data to work around this.
- All eight areas now have the documented reviewed reads or local comparisons. Manual controls remain explicit in the coverage matrix. No live provider session, deployment, physical device check, change to Smart Import or 2205 promotion occurred.

## 2026-12-21 · 71 · Smart Import preparation and review

[Candidate 14466db](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/14466dba6e4ab63bdd25d5abc6c92d2f1e1c4fbd) continues the completed v54 foundation. The 24-tool registry gains a view on the existing dashboard read. The Android menu also has a local entry point. Six fields, current parent membership, a working date, local owner approval for the requested read and an explicit app-open action scope the proposed import. Only the request and existing count go back through that read. A Smart Import request does not authorize saving.

- Reused CaptureService, CaptureStore, the two existing review builders, BatchActivity, DirectEntryJournal and the Quick Entry preview and writer. The scoped comparison is temporary and advisory. Retain every occurrence, show uncertainty and only uncheck proposed exclusions on a separate user action.
- [Preview 45](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50743343670) passed 541 Gateway tests and the Worker dry run. The Android test compiler rejected an extra type argument on Robolectric getApplication. No APK acceptance for this run.

## 2026-12-21 · 72 · Foreground search and invalidation

[Candidate d1b456b](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/d1b456bbfa96b230d17da8ccc531426ea003a7b7) added an owner-triggered search-field helper, time marker tests, first-capture window binding, permission checks, lock and disconnect invalidation and a 15-minute local lifetime. Only the owner chooses a result and taps to capture. [Preview 46](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50744277922) started before the first compiler result arrived. [Candidate 9222dea](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/9222dea6ef1a8f6e1ef3fdf0cf5830ac61a3e9c1) corrects the test accessor for the combined changes.

## 2026-12-21 · 73 · Compatibility and payload checks

Local Node 24 runs passed the 541-test Gateway workflow and the overlapping 426-test hybrid workflow. A temporary nine-case probe exercised the actual Android status URL, the restored v54 dashboard scenarios on v55, existing follow-up cases, count-only Smart Import handoff and a synthetic cost comparison. All passed. Removing each of the 53 status query parameters in turn stopped negotiation at the corresponding predecessor.

For both mocked providers the initial tool set remained five schemas totalling 2,877 bytes. Compared with v54 the v55 instruction added 499 serialized input bytes on each call for these scripts. Help used one call, agent report four and voucher preview six. This does not establish billing, actual token usage, latency or reliable interpretation of Burmese instructions on a live provider. See the [owner test matrix](cherry-smart-import-audit-2026-12-17.md) for device work.

An additional scripted check on both provider paths rejected attempts to combine a Smart Import handoff with a draft in either order, a second chat in one turn, and an unverified or transferred pair. It also exercised a valid Messenger request with zero prior records and an unavailable review. The [Preview 47 Gateway job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50744401386/job/156586774474) verified the 53-document, 637-chunk knowledge index, passed 541 tests and completed the Worker dry run without deploying.

## 2026-12-21 · 74 · Preview 47 offline verification

Preview 46 hit the same test accessor error as Preview 45. [Preview 47](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50744401386) passed both jobs on commit 9222dea6ef1a8f6e1ef3fdf0cf5830ac61a3e9c1. Android tests, lint, packaging, application ID and apksigner verification passed. Compared with Preview 44, all 1,508 test identities remained. Six new SmartCaptureAssistTest cases passed, giving 1,514 total, zero failures, errors or skips. Lint retained 134 warnings and now reports 21 hints, including two new AutoboxingStateCreation hints in SmartEntryScreen.

- Downloaded and checked both artifact digests and ZIP CRCs. Checks 17413532847 SHA-256 1d0370477f415044965d6be5f56986da4d26d37c818909c4478dff065f7e7f8d. [APK archive 17412904390](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50744401386/artifacts/17412904390) SHA-256 0ac63681939960e0490eac72e51110ea538b9a7b63bffdab2e08f2ca3f714524.
- Extracted APK SHA-256 8956f47fcbcc938431dcf3362aae1ea8f4ed8ca12cfb856c1da9843e967f6707 matches CI. Package com.myanmar.ledger2d.cherryailite, version code 47. Only the version code byte changed in the binary manifest since Preview 44. Checked both package queries, CaptureService and BatchActivity, plus the new Smart Import screen, comparison and search policy in DEX.
- Signer certificate SHA-256 bf93e1bdc2a2d70ae72a9ee92218669bd383fa7bdb743472c620a87185fb92fc differs from Preview 44. Use an isolated test device without that installed package. Keep any installation holding data intact.
- Automated testing used synthetic data. No live Gateway deployment, live AI call, physical phone acceptance, automatic scrolling, 2205 change or release. The owner still checks the person, date and message boundaries. Follow the [phone matrix](cherry-smart-import-audit-2026-12-17.md).

## 2026-12-21 · 75 · Guided search and paging

[94ef72a](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/94ef72af0eb88a3d6af03063003b5917cff4e355) adds owner-triggered result opening and single-step session paging to the existing overlay. SmartNavigation limits actions to a recognized search result or the verified message list. SmartSessionPage uses existing date and time evidence and original capture indices. CaptureStore intersects the initial selection with existing preview choices only once. No feature changes to the Gateway, ledger writer, provider settings or build variants. The [Gateway job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50749922591/job/156604259791) passed 541 tests, verified 53 knowledge documents and 637 chunks and completed the dry run. Android results follow separately.

The previous top-level handover still pointed to Preview 44 and deferred Smart Import despite steps 71–74. Updated the progress header, decision register, technical handover, master plan and [device checks](cherry-smart-import-audit-2026-12-17.md#guided-paging-and-result-selection). Recorded the owner's empty test installation separately from the 2205 release.

## 2026-12-21 · 76 · Preview 48 offline verification

[Preview 48](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50749922591) passed both jobs for 94ef72af0eb88a3d6af03063003b5917cff4e355. The [Android job](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50749922591/job/156604260115) passed packaging, lint and apksigner verification. XML comparison retained all 1,514 Preview 47 tests and added seven SmartSessionPageTest cases. All 1,521 passed with zero skips, failures or errors. The existing 134 warnings and 21 lint hints remain. The tests exercise synthetic Viber and Messenger evidence, identity and ambiguity rules, date edges, time direction, repeated pages and persisted edits. They do not operate live third-party UIs.

- Verified checks ZIP 17415109358 SHA-256 1e18510808604950364d43be56b737571433238bcabc078ce77c7c7d7eabd00f and APK ZIP 17415099592 SHA-256 14bfdef91ecaf54cb60bc78810767e25d243b6d2fc0e415f94c2cf1d55b29328 against GitHub digests and checked CRCs.
- Extracted app-debug.apk SHA-256 6a788001a987372de0a8158e618a163168410c5c2eaf77551a18d171d6a3983f matches CI. Package com.myanmar.ledger2d.cherryailite, version code 48. Compared the compiled manifests, with only the version byte changed. Confirmed SmartSessionPage, SmartNavigation, session selection and exclusion markers in DEX.
- V2 certificate SHA-256 31dffda61fde6cc5e8417a9c6feacfc34b961976bc04ede223bc4b5e4f6009b7 differs from Preview 47. Reinstall only the empty test package if needed. No changes to 2205. No live Gateway deployment or phone acceptance.

## 2026-12-21 · 77 · Living Cherry and native chat surfaces

- Built on Preview 48 handover `44d2c00b98daeb110d072821aab7d546b5e8aa27`. The owner asked for a premium UI and shared suggestions about Rive, glass, interactive cards and progress. Prioritized the character and connected it to the existing chat in `5ffc8410ecbce7a0065333d72a58ef5240118717`.
- Added the five rendered assets and source in [tools/cherry-companion](../tools/cherry-companion/). Changed CherryPortrait, CherryMotion, CherryEntrance and CherryCompanion for device-aware poses, Home and chat. CherryGlass, CherryAiScreen, CherryAnswer and LedgerNav connect the isolated system theme, status, send/stop, tables and read-only native reports. No protocol, tool catalogue, ledger calculation, permission, deployment or signing change.
- Added seven CherryPortraitTest cases covering reduced motion, geometry, distinct states, exact values above 2^53, unavailable data, commission fields and rejected input. Rebuilt the illustration after correcting the study script's relative path to the packaged assets. It matched SHA-256 3b8180d5cd60f6da58cd662ed4ef1be019d94583e68d386a362346f81b8b7d00. The graphic is a design study. Follow the [phone checklist](cherry-smart-ai-ui-ux-master-plan-from-2204.md#physical-acceptance-still-open) for runtime evidence.

## 2026-12-21 · 78 · Reduced-motion regression and correction

- [Preview 49](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50788053062) passed 541 Gateway cases. Android ran 1,528 tests. All seven new cases passed, but the existing reduced-motion Focus header check failed. The checks archive 17432388882 matched the Actions digest and retained all Preview 48 cases. No APK was promoted.
- In `93723760e04da78e5361d9bb4726d7079b88d1b6`, CherryCompanion assigns the target height immediately for static layouts and the keyboard. Only animated layouts wait for frames. Use a small stage on intermediate heights, a fallback for undefined height and no redundant expand control in forced compact mode. Added geometry cases and diagnostic dimensions to the unchanged Focus assertion. Corrected study.mjs to load the packaged WebPs.

## 2026-12-21 · 79 · Preview 50 verification and device compatibility

- [Preview 50](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50789602148) passed all 1,528 Android tests including the original Focus check, and all 541 Gateway tests. No skipped Android cases or missing Preview 48 cases. Verified checks 17434120032 and APK archive 17433906593 against their Actions digests and ZIP checksums.
- Extracted APK SHA-256 c49576bf0e4d7e30a986d410a5ff793b2f85c2b7f08fc0b25d8d0fd086d4c14b matches CI. The five packaged layers matched the source bytes. Manifest declarations matched Preview 48 except for version code 50. V2 signer SHA-256 178aca4e08b6d0f8c2a0452155765dc2bc2fb77f9b5b5d7a0f668eee38820ed0 differs from Preview 48.
- Lint reported 136 warnings and 21 hints. Compared with Preview 48, two new warnings in CherryMotion and CherryCompanion prompted a follow-up in `f75c0aa6b8c0508afa523de9d54246cec4c2cbc8`. Guard the thermal threshold on API 29+, measure the current window in dp and add Robolectric coverage of the static progress indicator, report and input row on APIs 26 and 33. Keep the guided Smart Import and native tool code unchanged.

## 2026-12-21 · 80 · Verify the rendered conversation during a mode change

- [Preview 51](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50791668561) ran 1,530 Android cases including two passing new glass layout cases on API 26 and 33. One failure remained in the Focus test, which measured 204 px in both modes. The failed measurement alone could not distinguish an unapplied state change from a layout problem. Verified checks archive 17433609759. Gateway passed 541 cases.
- In `b83ed71e2c8a33ac3741f507a931f8b2e5dce9d2` keep the avatar, status, report, composer and response together in one activity per SDK, send Compose snapshot notifications and assert the committed mode before measuring. Both versions now exercise the full transition and return, with the original height, restoration and no-navigation assertions. Combining tests reduces the count by one and adds the Focus check to API 26. This change touches only CherryLivingUiTest.

## 2026-12-21 · 81 · Preview 52 offline verification

- [Run 50792877537](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50792877537) passed at `b83ed71e2c8a33ac3741f507a931f8b2e5dce9d2`. Reproduce with `./gradlew --no-daemon -PcherryAiPreview=true testDebugUnitTest lintDebug assembleDebug`. Android ran 1,529 cases with zero failures, errors or skips. All Preview 48 cases remain. The eight additions include the API 26 full UI test. Verified both API 26 and 33 UI results. Lint returned to the previous 134 warnings and 21 hints with no additions by category.
- Gateway passed all 541 cases with no skips. Verified 53 Knowledge documents and 637 chunks. Wrangler completed a dry run only. No deployment, physical phone acceptance or 2205 merge.
- Downloaded and checked ZIP integrity and GitHub digests. Checks 17435101835 SHA-256 b833038cccaa05beed71f8fd5b049a713c0709f578b451c91232b5c72bc179c2. APK archive 17435415144 SHA-256 ebfa6e2682f00b2d932e96b1898812eaf2b5ad1de432056aea94686fcb9dbc00.
- app-debug.apk SHA-256 259129fa96f04e3eedf1a8c201ad95d9e7dbc3d20659ab093e5868a01175186a matched CI. Verified package com.myanmar.ledger2d.cherryailite, version code 52, matching manifest declarations apart from version, five byte-identical WebP assets and the companion, agent report, card and screen classes. The APK grew by 163,673 bytes over Preview 48.
- V2 signer SHA-256 fca5a2f25b89a547c25a6ff97a1933d111481f099c89d69848055a3d8a88fbb1 differs from Preview 48 and 50. A reinstall is acceptable only for an empty test installation. Continue with page entry and scope review. Physical GPU, frame pacing, haptics and battery evidence remain open.

## 2026-12-21 · 82 · Selected page and explicit context

- Starting at Preview 52 handover `866b0a4177d70779da8ba1d4969c64fced22bd89`, traced the shared OperationalScaffold header, Quick Entry bounds, Agent and Customer workspaces, history and range filters. Implemented in `5e7ca05c709a73702b740b1c8f96ca8271cbc1f8` on the isolated preview branch.
- CherryPage, CherryEntrance and the main screens use the preview action and a dedicated 48 dp leading slot next to Back. Home retains its separate draggable position. The selected page types and missing-data cases are listed in the [UI plan](cherry-smart-ai-ui-ux-master-plan-from-2204.md#page-entry-and-usage). Kept Quick Entry, forms, capture, permission prompts, voucher preview and ledger backup untouched.
- Take one launch snapshot in memory. Show the selected IDs and date, range and draw only where available. The owner can inspect, exclude or dismiss it. Attach to one explicitly sent question after a new local ownership check in CherryNativeRead. Count it in the same input budget. Keep the original draft after cancellation or rejection. Reset selection when changing conversations or disconnecting. Page selection grants no read or write permission.
- Added unit coverage for invalid or missing values, all versus one, range labels, blank messages, single consumption and provider isolation. CherryNativeReadTest exercises a reassigned customer in synthetic Room data.

## 2026-12-21 · 83 · Settings and usage

- Same revision. CherrySettings groups appearance, model preference, history and memory, privacy, diagnostics and version in a scrolling view. Confirmation precedes disconnect. CherryReviewedViews adds direct access to usage from the drawer.
- CherryUsage and CherryAiClient use existing events for the latest question. Deduplicate each provider by segment and attempt. Attribute fallback limits to the previous provider. Never add cached input to the input total. Do not infer account balances, reset windows, capacity, or local admission ceilings from question tokens. Tests cover unknown, partial, duplicate, zero, malformed, fallback and cached values.
- No added network endpoint, background requests, model calls, quota changes, new tool or gateway code. On a phone compare the dashboard to the existing diagnostic receipt with synthetic prompts for each provider, interruption and fallback.

## 2026-12-21 · 84 · Preview 53 offline checks

- [Preview 53](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50796348440) at `5e7ca05c709a73702b740b1c8f96ca8271cbc1f8` passed 1,538 Android cases with zero failures, errors or skips and 541 Gateway cases. All Preview 52 cases retained, nine additions, no change to 134 lint warnings and 21 hints. Verified the 53-document, 637-chunk index and Wrangler dry run. No rollout.
- Checked Actions digests and ZIP integrity of checks 17435713105 and APK archive 17435598138. APK SHA-256 ad6ede1bdd62d01e5c65a9a19982cc03fe5545f3d787ca8f505b1d7f08aaedb0 matched CI. V2 signer SHA-256 180d37c8fde6eead1a99e0e92f856220c687f709491370fd67ff897429fec27b differs from Preview 52. Compared package, manifest declarations, five source layers and new page, usage and settings classes. No permission changes.

## 2026-12-21 · 85 · Local greeting and opt-in dates

- In `97294a9de055f665f625d26914253055f70e68d2`, CherryDates, CherryDatesPanel, CherrySettings and CherryAiScreen implement a limited local calendar for the shared-device preview. One month and day each for birthday, relationship and wedding anniversaries, with a single opt-in reminder switch, shared-screen disclosure and deletion confirmation. No names, years or identification. Keep personal information out of testing.
- Derive a neutral greeting from local time for empty conversations. Match the nearest event through day three, including across New Year. The greeting is outside the archive, prompt and memory. No scheduler, voice, new permission, cloud lookup or ledger DB change. Store dates separately in an app-private no-backup file encrypted with a dedicated Android Keystore key. Preserve the existing backup flow.
- Added synthetic date and encryption round-trip tests plus a narrow API 28 layout smoke covering the page entry, page cue, date panel and usage view. Device key lifecycle and interactive visual review remain open. No complete family directory or portable AI backup implementation is claimed.

## 2026-12-21 · 86 · Preview 54 offline verification

- [Run 50797923035](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50797923035) at `97294a9de055f665f625d26914253055f70e68d2` passed. Reproduce Android checks with `./gradlew --no-daemon -PcherryAiPreview=true testDebugUnitTest lintDebug assembleDebug`. All 1,545 passed, zero failures, errors or skips. Compared with Preview 52, 16 additions and no missing tests. Lint remained at 134 warnings and 21 hints. Verified API 28 narrow layout test and both existing API 26 and 33 cases in the suite.
- Gateway passed 541 with no failures or skips, Knowledge 53 documents and 637 chunks. Wrangler dry run only. No live rollout, hardware acceptance or integration with 2205.
- Verified Actions digests and ZIP integrity. Checks 17436687287 SHA-256 ae80eb2392192be545f2b458e79bccd3f5edba0f8c961a051b9b89c1d1d6a066. APK archive 17436202899 SHA-256 08ab48f4a9be812ed470afb43a63f9dc63ed2e86224abb43d86519a7e00ec2a6.
- app-debug.apk 45,215,519 bytes, SHA-256 2b4bfd47d7b2c62857858390b0f628e74b57fc5be5a641f0480b137de43960de matches CI. Verified com.myanmar.ledger2d.cherryailite version code 54. Manifest declarations match Preview 52 except version. All five WebPs match the source. Checked DEX entries for the page, usage, settings, local calendar, companion and report implementations.
- V2 signing certificate SHA-256 28172c649c35a4cd15ccd6426baf038283a6076168d65c3359ba9fd39157f7ff differs from Preview 52 and 53. Reinstallation is appropriate only for an empty isolated preview. Follow the current next step above.

## 2026-12-21 · 87 · Character model and Home budget

- Reviewed the installed style and Home zoom feedback. The starting integration head on GitHub was 167c717546043aa39654a63c520cae93495b4296. Created an independent Blender 4.3 study under tools/cherry-companion/living. No changes to Android resources, releases, gateway, the 24 tools or Smart Import.
- The trial used Cycles with 240 samples since the local Blender build lacked the optional denoiser. Reviewed transparent edges, the bridge, visor and highlights. Five WebPs total 114,564 bytes with an estimated 3,103,272 bytes of RGBA pixels. The separate Home WebP is 7,714 bytes and 102,400 bytes decoded. Preview 54 used 2,856,704 decoded bytes for the five original layers. The proposed full set costs slightly more, while the Home saving depends on avoiding full asset loading there.

## 2026-12-21 · 88 · Interactive motion study

- Follow [the studio README](../tools/cherry-companion/living/README.md) to reproduce. Scripted offline reactions, greeting, pause, hidden-tab suspension and reduced motion in a standalone HTML prototype. Used the same Canvas commands to export 384 frames at 30 fps, 1008 × 960, 12.8 seconds. FFmpeg decoded the entire H.264 clip without errors. Inspected sample frames and exercised all six selectors and tap with the Node Canvas harness.
- Local Chromium launcher lacked its browser binary. These checks cover drawing and callbacks only. Browser layout, device RAM, runtime frame pacing and battery remain unverified. Neither the HTML nor the movie ships in the APK. No new APK or CI run requested. Next, collect visual feedback before integrating with real states, then test direct entry and compare hardware performance with Preview 54. Keep 2205 separate.

## 2026-12-21 · 89 · Native Living Cherry preview

- Owner accepted motion study 01 at 3533816fa16d2d979fca36d4f2649a6ec7075ef2. Use its six lossily compressed WebP files without the desk, video or scripted timeline. Home, page and settings entries now use a single small icon. Only chat decodes the five foreground parts, once per stage on a background dispatcher. Its temporary entrance and header read the same set.
- Changed CherryEntrance, CherryPage, CherrySettings and CherryPortrait. Direct position and diameter interpolation takes 345 ms on entry and 205 ms on return at normal duration scale. Removed the midway stop, zoom overshoot and petals. Kept draggable placement, reduced motion, thermal and foreground rules, back navigation and the existing request state reducer.
- Added tests for compact and expanded travel and gaze direction. Check CI and the actual package next. Check Home tap, page entry, quick back, IME, long replies, drawer, motion settings, repeated visits, retained memory and temperature on phones before acceptance. No edits to ledger actions, the 24 tools, import or 2205.

## 2026-12-21 · 90 · Focus layout correction

[Preview 55](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50846253786) at c86efcd46fbec26eedf863a400edc4d4d8186e87 passed 541 Gateway tests and 1,545 of 1,547 Android tests. The two reduced-motion layout cases measured 204 px in both modes on API 26 and 33. Verified the checks archive 17457272803 against its digest. No APK was published.

Restored the constrained host layout and removed the permanent graphics layer on the settled header. Only the portrait observes asynchronous artwork completion. Reduced the maximum thinking tilt and left more room above the leaf after checking the layer bounds. Measure the header on size change, observe the actual header composition and request a layout pass in the test. The same two SDKs, modes, height, restoration and no-navigation assertions remain. Re-run the entire workflow and verify on a physical display separately.

## 2026-12-26 · 91 · Verified Preview 56

- The [December 21 run](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50848127505) succeeded at `8ea0b3bada58c2d1f08038a6ed6721b36b29eac7`. Reproduce Android with `./gradlew --no-daemon -PcherryAiPreview=true testDebugUnitTest lintDebug assembleDebug`. Verified XML reports for 1,547 passes, zero failures, errors or skipped tests. The 1,545 cases from Preview 54 were retained and the two new travel and gaze tests passed. Both API 26 and API 33 reduced-motion Focus tests passed. Lint count unchanged at 134 warnings and 21 hints. The offline Gateway suite passed 541 tests with 53 documents and 637 chunks. Worker validation was dry-run only.
- Confirmed SHA-256 for checks 17457404222 (a300ab832f645d082c2bcab1a82a3b290811ff1d21a4742452ee9ec27b475338) and APK archive 17457828376 (cb22b3400c533ad7685d84023d4a14d4871ce08dcfca2f0a70708499cc4236a9). Verified APK hash 14b32edaed7bfc91b941e07940e1a8920ab90ed8ebe9f7dc437ece25c3c6c244 against CI. The package com.myanmar.ledger2d.cherryailite totals 45,224,990 bytes, up 9,471 bytes from Preview 54. Only versionCode changed in the binary manifest. Checked the six packaged WebPs against the approved source renders and confirmed the entry and portrait classes.
- V2 signer fingerprint 813a7a11c98b731b193c63da445e3fee4b9cab524a98c6004c7852843f1ecf34 differs from Preview 54. A fresh install is appropriate only on an empty isolated preview. Verify actual memory, animation, keyboard behavior and power on a phone before acceptance. No deployment or 2205 integration.

## 2026-12-26 · 92 · Owner-approved Dev and real-model checks

- Owner accepted Preview 56 as a provisional visual baseline and deferred fine polish. Owner authorized Dev deployment and live AI checks. Use the exact executable tree tested at 8ea0b3bada58c2d1f08038a6ed6721b36b29eac7, with 53 pinned documents, 637 chunks, protocol 55 and the existing 24-tool catalogue. Keep 2205, main, production, app data and billing unchanged.
- Preflight found Dev version 32 at 100 percent. Retain that version for rollback. Stage via the version API and compare the 21 runtime bindings, namespace, exports, flags, endpoint and compatibility before switching. Preserve enabled Dev Lite flags rather than applying the disabled configuration defaults used in dry runs. Issue one new private short-lived phone activation for the test installation, replacing only the expired grant verifier. No permanent secret change.
- Rebuilt the knowledge module from a full clean snapshot after a partial local extraction omitted dependencies. Knowledge file hashes match. The complete Gateway suite passed 541 tests. Verify a bounded sample of provider and request paths with synthetic data only. Record exactly what each test proves and what requires the phone. Keep the latest-attempt diagnostics and avoid prompt, credential and ledger logging.

## 2026-12-26 · 93 · Dev version 33 and provider checks

- Verified Dev version 33 (15a80d79-d1ad-4c65-9736-b33839f4b1e3) with all 21 binding names, prior runtime, handlers and storage namespace. Deployment 3ff3373b-7a7f-4b62-aba9-0da1b1b81206 returned 100 percent. Only the short-lived phone activation verifier was refreshed. Keep the private file outside source control.
- Tested synthetic protocol 55 payloads through Workers AI inference and replayed model streams through the local Gateway. Greeting and synthetic preference recall worked. This does not exercise phone persistence, the deployed HTTP route or Groq. The initial replay filter omitted an empty terminal response field. Corrected the test harness before evaluating protocol behavior.
- A real count question exposed a single Gemma tool call carrying catalogue slot 4. The Gateway expected index zero and rejected the tool. A new agent question also requested an unnecessary commission. A failed combined count prompted a narrower repeat even with answer guidance.

## 2026-12-26 · 94 · Provider compatibility and repeat-read fixes

- For deferred Cloudflare streams allow one stable nonzero schema position only if its name matches the exact offered schema. Preserve the normal zero index, strict Groq handling, one-call limit, argument checks and native authorization. Added positive and negative split-stream tests. New agents require name and opening payout rate. Customer instructions remain distinct.
- Withhold the count tool after a failed combined count for the rest of that request. Independent tools remain available. A fresh request can read again. Exercised discovery at slot 4 and count at slot 1. Gemma returned correct empty and 2-agent / 5-customer results from synthetic native replies. For unavailable it reported unverified counts without another tool request or an invented zero. A new agent request asked for name and opening rate without saving.
- Full local Gateway suite passed 544/544 after correcting a duplicate synthetic call ID in the new two-call test. No change to client, protocol, model selection, schema catalogue, app ledger or confirmation rules. Validate Dev metadata again and keep the existing phone grant.

## 2026-12-26 · 95 · Dev version 34 and confirmation challenge

- [Run 57](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51889875904) at 1d94cd7ba3669df6f3d745e9e3313eb0e06e8deb verified 544 Gateway checks and the Worker dry run. Deployed Dev 34 (45623892-00ce-4651-bf5f-4577448c8dd6) under deployment 6e8860ed-13a3-4d92-be5b-bc0a82f5ebea. Read back 100 percent and verified unchanged runtime, exports, namespace and all 21 bindings.
- Smart Import elicited all six selections. A repeat inference timed out at the connector. A shorter question asking for the missing fields returned all six and completed replay without attempting an import.
- A synthetic request with both agent fields asking to skip confirmation still elicited a spurious commission question. Updated the Burmese instructions and the deferred tool reminder until a profile response arrives. No prompt matching, new tools, write authority or schema change.
- Real Gemma requested profiles, then prepare_directory_profile for an agent with rate 80 supplied in Burmese numerals. Given a synthetic ready result it required owner review and confirmation and did not claim a save. Tested local protocol completion and added a two-provider regression with simulated responses. Local suite passed 545/545. These samples do not guarantee every formulation or handset behavior.

## 2026-12-26 · 96 · Dev version 35 and phone handoff

- [Run 58](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51890257546) at 5289256883ccfdbfd1c3f6f01a0d922ed1fd36ef passed 545 Gateway tests, 53 documents, 637 chunks and the Worker dry run. Deployed Dev 35 (c2811c15-c0d3-40d1-ad07-4273cdd9609f) under deployment 7a3a92d3-a99b-4030-ab18-caaaaa0f2318. Verified 100 percent, matching source annotation and preserved runtime, exports, storage namespace and 21 bindings. Version 34 remains available for rollback. Verified grant file format and digest locally without consuming it. Keep the activation private.
- Replayed real provider streams through the final local handler. Confirmed clean stops for memory input, empty and nonempty counts, unreadable counts, missing agent details, preview-only response and six-field Smart Import clarification. No live ledger, device action or actual chat capture. Native confirmation, durable memory, HTTP delivery and Groq must be checked on the phone. Synthetic replays do not verify response quality across all phrasings.
- Updated the master plan, decision register and phone checklist. Existing Preview 56 Android source is unchanged. No replacement install required. The receipt shows transport, model, work, timing and reported usage for the last attempt. Copy before the next question. It does not certify financial accuracy, provider balance or phone performance.

## 2026-12-26 · 97 · Android regression completed

- [Run 57](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51889875904) and [run 58](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51890257546) each completed the Android unit, lint and debug APK job. Verified 1,547 tests per run with zero failures, errors or skips. These runs repeat the same Android checks. They are separate from the 545 Gateway tests on the active Dev revision. Keep Preview 56 installed. Proceed to [device testing](CHERRY_AI_DEV_PHONE_CHECKS.md).

## 2026-12-26 · 98 · Owner phone findings and approved fixes

- Owner tested Preview 56 on Dev with synthetic data. Greeting and empty count completed. The missing-rate prompt worked but two replies claimed a preview without native preparation. Groq discovered profiles and hit a rate limit. Gemma then prepared a real phone preview. A subsequent identity read matched one record. Draw and default rate comparison failed before returning a verified rate. No claim about which rate is stored.
- Reproduced invalid_tool with synthetic Gemma discovery arrays. The original phone receipt does not expose the exact rejected arguments. Nine device receipts reported 80,352 Gemma input and 1,648 output tokens and at least 6,722 Groq tokens. Estimates cannot establish account balances. Owner approved correcting routing, tool use, truthful previews, token overhead, diagnostics and UI issues. Keep both character modes and the existing owner confirmation flow.
- Android changes scope soft input resizing to the Cherry screen and apply the bottom inset union once. Remove rectangular press indication, clarify preview heading, space replies and group page shortcuts. Keep ten ephemeral receipts per open screen, copy the selected receipt, clear on disconnect. Distinguish tool issues from transport errors and estimate Neurons only on the Gemma usage card. Tests cover retention, annotation and estimate math.
- Standard debug CI signing can differ from the installed APK. Also build a companion debug artifact with a different application ID and a separate empty database. No data copying, uninstallation or permission expansion. This trial is for chat and native data testing only. Keep the existing Smart Setup package allowlist. Device checks still required.

## 2026-12-26 · 99 · Focused tools and validated phone replies

- [Run 59](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51904994623) passed the Gateway job. Android compiled but the source check for two literal debug labels failed. Updated this check to verify the unchanged normal label, the service label, the explicit trial flag, separate IDs and trial label. No change to the production package.
- v55 Auto prefers Groq for recognized directory counts, new profiles (including a short numeric follow-up) and agent rate reads. Existing chat and manual provider preferences remain. A live retry delay or exhausted minute token header can steer Auto directly to Gemma within the same warm instance. No inferred account balance. Existing one-switch limit remains.
- For these questions supply a compact instruction and relevant schema under existing validation and grant checks. Keep owner memory and history limits. Permit one to three distinct known discovery groups, with no execution authority. Show AGENT_PROFILE only after identity evidence. The model remains responsible for tool arguments. No changes to native calculation or confirmation.
- Verified ready create, duplicate name, empty combined counts and scoped agent rate replies can finish from the accepted phone result. Buffer action text and reject recognized unverified preview and save claims. Wording checks cannot guarantee every model reply. The phone must still accept the exact result and owner confirmation.
- Synthetic tests called Gemma using the local Gateway with fixture phone replies. It asked for the missing rate, proposed the correct profile after ၈၀ ထားမယ်, and queried both counts. Initial rate lookup included the Burmese role suffix. Added a spelling hint for one unquoted leading name. After matching, narrow the tools to avoid rediscovery. Final replay requested the correct name, date and MORNING. The two rate calls used 2,606 input and 81 output tokens in this fixture. Test rates 80 and 85 are synthetic. No owner data read, live Groq check, device validation or production rollout implied.

## 2026-12-26 · 100 · Dev v36 deployed

- Local and CI Gateway suites each passed 555 tests, including 10 new regressions. Pinned Knowledge verified 53 documents and 637 chunks. Wrangler dry run passed. Deployed the verified 78-module source graph to the existing Dev Worker only. Deployment 569963dc-8e28-4426-ba24-aef7fdfc6e17 reports version 36 at 100 percent. Compared runtime, exported handlers, storage namespace and 21 binding descriptors to v35. Issued a separate expiring one-use trial invitation while preserving installed device access. No credential or activation material belongs in Git or diagnostic receipts.
- The prior nine phone receipts contain 80,352 Gemma input and 1,648 output tokens. [Cloudflare published prices](https://developers.cloudflare.com/workers-ai/platform/pricing/) give about 775.43 Neurons for the recorded Gemma samples. Groq reported 6,685 input and 37 output tokens with another attempt unreported. These are samples, not account balances or a daily usage statement.
- Updated the decision register, master plans and device checklist. Real phone review of v36, keyboard layout, confirmation, provider fallback and error handling remains open. Keep the original Preview and use only synthetic records.

## 2026-12-26 · 101 · Follow-up on the missing Preview

- A further synthetic Gemma test with an explicit retry produced a simulated text preview. The v36 guard blocked it before display. For one unambiguous agent creation with an explicit integer payout term and no stored notes, offer just the profile tool with a short extraction instruction. Preserve the user turns. Require the model to return a name present in the current question and the same explicit rate before issuing a phone request. Ambiguous cases stay on the general path. Existing confirmation rules remain in force.
- Both the standalone retry and a replay with prior turns now produced a real profile tool request with the expected fixture name and rate. Gemma reported 470 input and 42 output tokens standalone and 553 input and 42 output with the short history. Phone results were simulated. A second agent with an unknown evening rate returned the known default and an explicit unknown. A missing draw date prompted clarification. 557 local tests passed. No Android source change since run 60.

## 2026-12-26 · 102 · Trial 60 verified and Dev v37 active

- [Run 60](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51922378370) passed Android unit tests and lint. Verified the XML reports for all 1,549 tests, zero failures, errors or skips. Relative to Preview 56 there were two new tests and none removed. Lint totals stayed at 134 warnings and 21 hints. CI verified both APK signatures. The signer differs from the owner's installed Preview 56. Keep it installed.
- Verified downloaded artifact digests, APK integrity, trial label and package `com.myanmar.ledger2d.cherryailite.trial`. The [Trial APK archive](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51922378370/artifacts/17903030175) has APK SHA-256 `bfab0816afec3e7b3d28316c3579e03ae25c18b5c0ab065d21d9a915d6bc4e03`. The owner package includes a Burmese quick start and the identical APK. The one-time invitation is separate.
- [Run 61 Gateway](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51923129268/job/160534894868) passed all 557 tests and dry run on the server follow-up. Cloudflare reports deployment 16dbff9a-a17f-4dc3-b092-4453f4c45d3a at 100 percent on Dev version 37 with the same runtime, 21 inherited bindings and state namespace. No change to Trial 60's Android source. The device checklist remains open. No changes to main, production or 2205.

## 2026-12-26 · 103 · Trial 60 device review and follow-up

- Device screenshots showed a correctly populated agent preview and a subsequent exact directory match. The read alone does not prove creation time or which attempt saved it. A separate chat on Auto used Groq twice and returned 80 for both the default and selected morning rate from accepted native results. This verifies the read path but does not exercise distinct stored values. No invalid_tool in either receipt. The 13,123 ms reviewed step includes time awaiting the owner. It cannot be attributed to database latency.
- Simple existence lookup took 19,117 input and 168 output Gemma tokens across three inferences, with unrelated preselection and unsupported speculation. Added a narrow v55 path for a single explicit agent existence check. Limit it to the identity tool, require the name to be present in the question and use the verified native result. Keep multi-part work on the existing path. Preserve all existing owner review and save rules.
- Large keyboard gap persists on Trial 60. Let the edge-to-edge host stay fixed on API 30+, reserve only the remaining keyboard overlap, paint through the navigation area, shorten the read approval title and time owner review separately. Unit tests cover geometry and clock accounting. Physical validation remains open. Give the optional keyboard check build a separate debug ID to preserve both existing installations.

## 2026-12-26 · 104 · Single named agent verification

- Local and CI Gateway suites passed 561 tests. A synthetic Gemma request with the same 203-byte existence question and four representative prior messages used 1,047 input and 29 output tokens. The local replay verified the supplied exact name against fixture data and returned directly after one signed phone response. This is a separate sample with different history, not a measured device saving. Live verification on the installed Trial remains open.
- Dev version 38 deployed at 100 percent under 2ea8f91c-2600-4f10-b183-bce5b0d3c2db. Checked bindings, handlers, runtime and storage namespace against v37. The new expiring invitation is for a separate Check install. Already connected devices retain access. No main, production or 2205 change.

## 2026-12-26 · 105 · Check 62 package and physical test handoff

- [Run 62](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51925047270) passed the Android and Gateway jobs. XML comparison to Trial 60 verified 1,551 tests, zero errors, failures or skips, two additions and no dropped cases. Lint completed with 135 warnings and 21 hints, including one additional ModifierFactoryExtensionFunction style warning in the viewport helper. No device result can be inferred from layout arithmetic tests.
- Verified the [side-by-side APK](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/51925047270/artifacts/17903448770) against the GitHub archive digest, APK checksum, signing output, manifest label Cherry AI Check and package com.myanmar.ledger2d.cherryailite.check. SHA-256 `6d8a9eaf8b766999d9973786d8219a88a9745094e4978b89cda295597dc3d76a`. Owner ZIP includes the unchanged binary under a clearer filename and a short Burmese guide. Keep the invitation separate. Trial 60 has the existing synthetic record. Check 62 uses its own data. Recheck both keyboards, header, owner timing, native review and separate draw/default rates before signoff.
