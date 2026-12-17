# Cherry AI progress and handover

Branch `feature/cherry-ai-from-2205-20261212` in `thetmyopaing4889-svg/Ledger2D`. Verify HEAD before editing. Keep main, Build 2205, signing, existing installs and live data intact.

**Next step** — Check full-app CI for the implementation below. Record the tested commit, run, test totals, package and open issues before moving on.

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
