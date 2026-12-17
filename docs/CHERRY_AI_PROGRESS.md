# Cherry AI progress and handover

Branch `feature/cherry-ai-from-2205-20261212` in `thetmyopaing4889-svg/Ledger2D`. Verify HEAD before editing. Keep main, Build 2205, signing, existing installs and live data intact.

**Next step** — Check the combined Android and Gateway workflow on the newest code revision below. Record its test results, artifact identity, and remaining gaps.

Read [§19.8](cherry-smart-ai-cloud-migration-master-plan-from-2205.md#198-foundation-first), the [governing register](cherry-ai-current-governing-decisions.md) and [technical handover](CHERRY_AI_HANDOVER_2026-12-17.md). Follow the current next step above when older instructions conflict. No Dev deployment or owner phone acceptance is implied by a green build.

## How to continue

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
