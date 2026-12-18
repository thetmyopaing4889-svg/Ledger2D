# Cherry AI progress and handover

Branch `feature/cherry-ai-from-2205-20261212` in `thetmyopaing4889-svg/Ledger2D`. Verify HEAD before editing. Keep main, Build 2205, signing, existing installs and live data intact.

**Next step** — Verify Preview 34 Android results, compare XML, lint and APK evidence with Preview 33, and record the next foundation task. Preserve the proposed agent report and integrated checks in steps 07, 09 and 11. Keep Smart Import deferred.

**Latest verified candidate** — [Preview 33](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50245759586) at `626c068ac81c11adf05fd8724002a154fedc3f18`, protocol v16 offline. [Date and identity clarification](CHERRY_READ_CLARIFICATION_MM.md) · [Active-chat corrections](CHERRY_READ_CORRECTIONS_MM.md) · [Answer checks](CHERRY_ANSWER_REVIEW_MM.md). Preserve existing installations. No Dev rollout or owner phone acceptance yet.

Read [§19.8](cherry-smart-ai-cloud-migration-master-plan-from-2205.md#198-foundation-first), the [governing register](cherry-ai-current-governing-decisions.md) and [technical handover](CHERRY_AI_HANDOVER_2026-12-17.md). Follow the current next step above when older instructions conflict. No Dev deployment or owner phone acceptance is implied by a green build.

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
