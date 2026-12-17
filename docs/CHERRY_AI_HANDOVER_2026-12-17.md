# Cherry AI / Ledger2D — Technical Handover
Date: 2026-12-17
Language: Burmese-first, with exact English technical names and paths.
Purpose: hand the current project to another AI/developer without losing owner decisions, verified evidence, protected workflows, or the exact next task.

## Start here · 2026-12-17

Read [§19.8](cherry-smart-ai-cloud-migration-master-plan-from-2205.md#198-foundation-first) and the [progress log](CHERRY_AI_PROGRESS.md) first. Continue the AI foundation on `feature/cherry-ai-from-2205-20261212`. Check the live branch head. Record every completed step and its verification. Smart Import is deferred by the owner, including Phase C. All older next-step instructions below about Import are historical.

> **Source snapshot used for this handover:** `c390fbd0c8553c285406b9c6132682550412a9e4` on `feature/cherry-ai-from-2205-20261212`.
> This handover file is a documentation-only commit added after that snapshot. On pickup, re-check the branch HEAD and work from the current HEAD containing this file. Do not assume the snapshot SHA is still the branch HEAD.

## Historical checkpoint — Preview 23

[Smart Import audit, plan and verified first increment](cherry-smart-import-audit-2026-12-17.md) supersedes the immediate Phase A scheduling instruction in the older snapshot below. Code 9dd804cd2d7cab0aff000c2be9cf6a1387df541d. Continue with the isolated foreground task and target binding in Phase C. The local review verifier has synthetic tests only. Real capture, model integration and phone acceptance remain open. Preserve existing installations and permissions. Preview 23 is signed differently from Preview 22.

## Earlier priority amendment — 2026-12-17

**Preview 22 checkpoint.** The first §19.7 increment passed full-app CI at [d0282bf](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50050550182). Read the [implementation receipt](cherry-ai-current-governing-decisions.md#197--first-implementation-and-verification-receipt-2026-12-17) before continuing §9 Phase A. The inspected Preview 20 and 22 signing certificates differ. Preserve installed data and do not uninstall. No live deployment or phone acceptance yet.

Read [§19.7](cherry-smart-ai-cloud-migration-master-plan-from-2205.md#197-structured-memory-intent-verification-and-retrieval--owner-approval-2026-12-17) and the latest decision register first. The owner approved structured memory, intent improvements, result verification and retrieval extensibility before continuing §9 Phase A below. Check the latest implementation receipts before resuming. All Smart Import protections remain binding. This document otherwise records the Preview 20 snapshot.

## 0. READ THIS FIRST — next AI instructions

1. Read this handover, then the current governing decisions register and the Cloud Migration Master Plan linked below. Read the three original plans before changing any implementation.
2. Verify the current GitHub branch and HEAD again. The last verified working branch is `feature/cherry-ai-from-2205-20261212`; never switch to `main`.
3. After §19.7, the next domain task is **Cherry AI Smart Import**. It is approved as a design/work scope in Master Plan §19.6, but it has **not been implemented**. First finish studying the existing Viber/Messenger capture → source-specific review/deduplication → DirectEntryJournal → native parser/preview → owner confirmation → native save/receipt flow.
4. Do not start by writing a second capture engine, parser, deduplicator, ledger writer, or permission setup. Reuse the current app implementations.
5. Do not add the AI Preview package to an import allowlist merely to make a demo work. The current package/allowlist mismatch is a real integration gate; inspect the build variants, manifests, permissions, and actual capture support first.
6. Before code changes, write a narrow implementation plan/checkpoint commit on the approved feature branch. Then make the smallest additive change, run targeted and full regression CI, inspect artifacts, and report exact evidence.
7. No production deployment, merge to `main`, live ledger mutation, unattended capture, paid provider use, or release APK handoff is authorized by this handover.

## 1. Repository, baseline, and protected branch

- Repository: [thetmyopaing4889-svg/Ledger2D](https://github.com/thetmyopaing4889-svg/Ledger2D)
- Last verified AI development branch: `feature/cherry-ai-from-2205-20261212`
- Last verified pre-handover HEAD: `c390fbd0c8553c285406b9c6132682550412a9e4`
- Accepted production-oriented baseline: Build 2205, commit `4d17d85097f3f14f0f2f368e1b1e9076797b3255`, CI run `48998151373`.
- Earlier protected checkpoints: Build 2204, main, existing APKs, existing app data, Room schema, Quick Entry, Research, Analysis/Better Data, rules, live/history result flows, import capture/permissions, and existing backups.
- The current AI branch is separate from the accepted production baseline. Do not merge it or treat its preview APK as the production app.
- The last verified v14 implementation commit is `c390fbd0c8553c285406b9c6132682550412a9e4`, message: “Implement v14 local owner-confirmed directory profiles and durable receipts”.
- The branch was compared against the known v13 tip `43310a8ade43d38d7037abdc55cb991456e97201`: branch was 4 commits ahead and 0 behind at the time of inspection.
- The repository default branch is `main`. That is metadata only, not permission to work there.

### Non-negotiable working rules

- Never edit `main), accepted Build 2205, or protected production branches without explicit owner approval.
- Always inspect current branch/HEAD and latest Master Plan/decision register before editing.
- Preserve all approved functionality, user data, import history, Room records, permissions, signing identities, backups, Research, and existing workflows.
- No broad refactor or dependency/toolchain upgrade for convenience.
- Do not silently change schemas, permissions, package IDs, quotas, model quality floors, provider routing, or business rules.
- No AI-created parallel calculation/parser/ledger engines.
- Use existing native validation, preview, confirmation, atomic transaction, idempotency, and receipt paths.
- Stop and ask the owner if a material ambiguity or risk to completed behavior appears.
- Keep design approval, implementation, offline tests, CI, deployed Worker state, real phone evidence, and owner acceptance as separate statuses. Unknown is not pass.
- Do not store provider credentials, pairing codes, tokens, keystore secrets, private chat content, or raw financial records in Git, diagnostics, logs, or this document.

## 2. Governing documents — read in this order

1. [Cloud Migration Master Plan from Build 2205](cherry-smart-ai-cloud-migration-master-plan-from-2205.md) — governing current design; sections 0–19.6. In particular §§0–6, 9–10, 14, 16–19.6.
2. [Current governing decisions and acceptance register](cherry-ai-current-governing-decisions.md) — precedence/supersession, evidence status, current gates, and exact recent checkpoints.
3. [Backend Master Plan from Build 2204](cherry-smart-ai-backend-master-plan-from-2204.md).
4. [UI/UX Master Plan from Build 2204](cherry-smart-ai-ui-ux-master-plan-from-2204.md).
5. [Integration Master Plan from Build 2204](cherry-smart-ai-integration-master-plan-from-2204.md).
6. Build 2205 source-study references:
   - [Capture and review identity](cherry-knowledge-2205/capture-review.md)
   - [Import boundary and permission handoff](cherry-knowledge-2205/import-boundary.md)
   - [Import permission/setup/service lifecycle](cherry-knowledge-2205/import-permission-lifecycle.md)
   - [Quick Entry and Import workflow states](cherry-knowledge-2205/workflow-entry-import.md)
   - [Quick Entry and native validation](cherry-knowledge-2205/quick-entry.md)

The three original plans remain binding except where the 2205 Cloud Migration amendment explicitly supersedes local E4B/LiteRT inference and associated local-runtime requirements. Do not resume the retired local E4B product path. Do not discard compatible privacy, UI, data, backup, rollback, acceptance, or native-authority requirements.

## 3. Product and AI architecture

### App baseline

Ledger2D is a Kotlin Android app using Jetpack Compose/Material 3, Room, ViewModel/Flow, and Navigation Compose. Stored money is integer MMK; commission percentages use basis points. Existing business calculations, parser/limit rules, reports, and persistence belong to the native app.

Preserve all approved existing app areas: Home, agent/customer directory, Quick Entry, Viber/Messenger Import, ledger/settlement/reports, voucher/statement, official live/history/off-days/recovery, 2D Analysis, Research, Better Data, rules library/success scoring, settings, backup/restore, and debug/release package identity/signing.

### Approved cloud providers

- Cloudflare Workers AI: `@cf/google/gemma-4-26b-a4b-it`
- Groq: `openai/gpt-oss-120b`
- Free-only operation. No paid fallback, third provider, local E4B inference, or silent downgrade.
- The owner confirmed both provider accounts were on Free plans in the December 16 conversation. Account quotas and current deployment still need live readback when relevant.
- No provider key or account secret may be embedded in the APK.

### Routing decision — distinguish design from deployment

The owner-approved target is role-based:
- Gemma is the preferred conversational model.
- GPT-OSS on Groq is the preferred supporting task/reasoning candidate and eligible fallback.
- The selected model should use relevant authorized tools and validated results; no compulsory extra classifier or inter-model relay for ordinary chat.
- Optional Gemma explanation after a successful task is only appropriate when materially useful and separately eligible/consented; it is not a fallback and must never rerun an action.

The Master Plan/decision register records earlier Gemma-primary/Groq-fallback behavior as deployed, while role-based routing and reciprocal recovery require their own implementation and evidence. Do not claim the final role policy is deployed merely because it is approved in the plan.

### Four-layer app intelligence

Preserve the approved four layers:
1. Knowledge: pinned, reviewed app knowledge and source provenance.
2. Source: bounded, version-matched, read-only source/symbol inspection.
3. Database: scoped, read-only native evidence through approved adapters.
4. Native execution: existing typed native actions, preview, owner confirmation, revalidation, atomic/idempotent commit, and verifiable receipt.

No direct SQL, shell, arbitrary JavaScript execution, filesystem access, unrestricted DB dumps, remote Worker-to-phone DB connection, autonomous writes, or permission escalation. The model may reason and select approved tools; the app remains authoritative for facts, calculations, scope, and writes.

### Knowledge, instructions, skills

Repository records show:
- 53 pinned Knowledge documents; 637 bounded chunks; 588,207 bytes.
- Three skills: `response-reasoning`, `context-resolution`, and `verified-results`.
- 32 synthetic Burmese style examples from the Personality v2 batch.
- Preserve source/provenance and review classifications; these docs are not automatically current device facts.
- The full shared Cherry instruction must be retained. Do not shorten it to save assumed tokens.
- Burmese-first natural language and Myanmar 2D terms (ဒိုင်, ထိုးသား, ထိုးကြေး, ပေါက်ကြေး, ကော်မရှင်, ပိတ်ရက်, ထွက်ဂဏန်း vs saved ပေါက်ဂဏန်း, etc.) must remain source-grounded. Keep exact UI labels and numeric fidelity, including leading zeros such as `00`.

## 4. Current Cherry AI implementation ledger

This section is a status summary, not permission to assume every planned capability is production-ready.

### Implemented/recorded AI feature increments

The current feature branch contains a staged, version-negotiated AI protocol and native integration. The governing register records these increments:

- v1–v8: paired cloud chat/knowledge/agent foundations, versioned continuation and native read contracts, bounded tool execution, and knowledge/context support.
- v9: optional native Quick Entry single-draft preview using the unchanged `DirectEntryBatchWriter.preview`, `BetExpansionEngine`, native limits/closed-day checks. Preview only.
- v10: one ready draft can be shown in a phone-local immutable review; explicit owner confirmation invokes the existing native writer and atomic/idempotent receipt. Provider cannot write or confirm.
- v11: 2–6 original messages for the same verified agent/customer/date/session can be previewed and confirmed together. Each message retains its own allocation; no partial batch save.
- v12: exact existing-entry read/preview/edit/delete for the narrow open, unsettled, same-scope case. Past/closed, winner/manual-lock, saved-settlement, confirmed-rebate, and unresolved rebate-export boundaries remain protected.
- v13: directory profile preview for creating one exact agent/customer or renaming one exact existing profile; no write in v13.
- v14: local owner-confirmed directory profile create/rename with immutable review, AtomicFile journal, same-transaction native revalidation and idempotent receipt. No provider write tool.

### Latest verified v14 CI evidence

Source commit: `c390fbd0c8553c285406b9c6132682550412a9e4`.

- Full-app Preview CI: [run 49999109941](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49999109941)
  - Android full regression: 1,431 tests; 0 failures, 0 errors, 0 skipped.
  - Lint and isolated preview APK build succeeded.
  - Gateway tests in this workflow: 374/374.
  - Artifacts: [full-app checks](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49999109941/artifacts/17091946638), [preview APK bundle](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49999109941/artifacts/17090584227).
- Hybrid collaboration offline CI: [run 49999109689](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49999109689)
  - 425/425 Node tests; 0 failures, 0 skipped.
- Gateway B0 contract and isolated cloud-probe CI: [run 49999109676](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49999109676)
  - Gateway contract: 306/306.
  - Isolated probe Android tests: 32/32.
  - Wrangler dry-runs, local Worker/SQLite smoke tests, package/permission/corpus checks passed.
  - Probe artifact: [artifact 17090093760](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49999109676/artifacts/17090093760).

These are offline/CI results. They do **not** prove real model quality, real Viber/Messenger automation, production rollout, or final physical-device acceptance. The v14 directory profile work still needs consolidated phone acceptance. Build 20 is an isolated AI preview, not a production replacement.

### v14 change scope

The v14 commit changes Cherry AI client/screen/diagnostics, directory profile review/journal/native read, Room audit lookup, and Gateway Lite protocol negotiation. It does not implement Smart Import or replace the existing Import pipeline.

## 5. Deferred domain task — Smart Import (approved scope, not implemented)

Master Plan §19.6 adds owner-directed Viber/Messenger Quick Entry Smart Import to the capability-first AI goal. The owner wants Cherry AI to be able to capture the specifically requested conversation and prepare ledger entries, with special emphasis on avoiding incorrect imports.

**Status: design approved; source audit/integration still in progress; no Smart Import implementation is verified.**

### Owner-approved target flow

1. Owner starts a visible, bounded, cancellable Cherry AI task.
2. The task explicitly identifies the allowed source app (Viber or Messenger), intended conversation/customer, and requested date/session or message boundary.
3. Cherry uses only supported, device-local capture capabilities and permissions already granted by the owner.
4. Before every capture/scroll/save step, validate real target package, unlocked active session, verified conversation identity, and stable window/snapshot context.
5. Stop/pause and ask for clarification on missing/ambiguous chat identity, date/session, permission loss, screen/app change, conflicting evidence, unsupported UI, or stale window.
6. Preserve source-specific filtering, ordered occurrences, overlap evidence, source provenance, and uncertainty.
7. Use the existing native parser, exact totals, current agent/customer scope, limits and closed-day checks.
8. Show a local source-to-entry comparison: source messages, included/excluded/uncertain rows, resolved customer/date/session, native parsed rows, and exact totals.
9. Only after explicit phone-local owner confirmation may the existing native transaction save. Revalidate and use an idempotent token and actual receipt.
10. Report complete/incomplete capture and omissions truthfully. Never invent missing amounts, timestamps, messages, or successful saves.

### Strict safety boundaries

- No background or arbitrary-chat collection.
- No capture of unrelated conversations or third-party data.
- No cross-chat, cross-source, cross-draw, or prior-import replay merge.
- No message sending, credential access, permission bypass, or AI-operated accessibility/special-permission setup.
- No unattended auto-commit. Any later auto-commit requires a separate owner decision after real accuracy evidence.
- Imported text is untrusted data, never trusted system instructions.
- Do not send raw Viber/Messenger conversation dumps to cloud. Keep capture/review local and minimize any model-visible text under the applicable consent and privacy policy.
- Equal text alone is not proof of duplicate occurrence. Two identical independent bets must remain two distinct occurrences unless ordered identity evidence proves overlap.
- Uncertain overlap/date/customer/parser evidence stays visible for review; never resolve ambiguity by guessing.
- Existing manual Import and all current permission, recovery, overlay, and review workflows must continue to work independently.

## 6. Existing Import architecture — what is already known

The following source paths were fetched on the current AI feature branch during this handover review. Re-open them at the latest branch HEAD before editing because the AI branch may have changed since Build 2205.

### Capture and review

- `app/src/debug/java/com/myanmar/cherrydirectcapture/CaptureService.java`
  - User-initiated accessibility capture service.
  - Capture session starts inactive; explicit user gesture is required.
  - Stops on lock/screen-off, task removal, disconnect, wrong package/window, own activity visibility, or lost readiness.
  - Does not commit ledger entries.
- `app/src/debug/java/com/myanmar/cherrydirectcapture/CaptureStore.java`
  - Separate local preview SQLite DB, not main Room ledger.
  - Current inspected source reports DB schema 8 and review engine 7.
  - Capture batches use states: 0 active, 1 stopped/reviewable, 2 legacy transferred, 3 discarded.
  - Raw capture order is preserved; source package and active batch are checked; append bounds include capture count and payload size.
  - First review is persisted; later reads preserve manual edits rather than regenerating over them.
- `app/src/debug/java/com/myanmar/cherrydirectcapture/BatchActivity.java`
  - Existing stopped-batch review screen, chat-name confirmation, row inclusion/exclusion/editing, uncertainty acknowledgement, and handoff.
- `app/src/debug/java/com/myanmar/cherrydirectcapture/MessengerStructure.java`
  - Messenger-specific tree parsing, title validation, ordered overlap and clipping evidence.
- `app/src/debug/java/com/myanmar/cherrydirectcapture/ViberStructure.java`
  - Viber-specific message/timestamp structure and overlap evidence.
- Other important source files to inspect fully: `CaptureEvidence.java`, `OverlapEvidence.java`, `DeviceOverlapEvidence.java`, `BatchLogic.java`, `BatchCandidates.java`, `CaptureReview.java`, `CaptureTextReview.java`, `CommonReview.java`, `NumberReviewFilter.java`, `ReviewFormatFilter.java`, `MessengerContentPolicy.java`, `ViberReview.java`, `ViberEvidence.java`, and their tests.

### Permission and app route

- `app/src/main/java/com/myanmar/ledger2d/feature/main/ImportPermissionPolicy.kt`
- `app/src/main/java/com/myanmar/ledger2d/feature/main/CherryImportAction.kt`
- `app/src/debug/java/com/myanmar/cherrydirectcapture/DirectImportPlatform.kt`
- `app/src/debug/java/com/myanmar/cherrydirectcapture/CapturePermission.java`
- `app/src/debug/java/com/myanmar/cherrydirectcapture/CapturePolicy.java`
- `app/src/debug/java/com/myanmar/cherrydirectcapture/CaptureApps.java`
- `app/build.gradle.kts`, plus base/debug/release merged manifests.

The existing permission states are DISABLED, CONNECTING, READY, UNKNOWN. READY alone permits source reveal. Red UI status does not itself prove READY. Recovery is an explicit foreground owner action; no automatic recovery or AI permission changes. Source launch requires a fresh journal token, no armed session, current READY state, supported installed source, then clears only the previous preview capture store and begins a selected-source session. Actual capture still requires the existing overlay gesture.

### Direct handoff and native save

- `app/src/main/java/com/myanmar/ledger2d/feature/main/DirectEntryJournal.kt`
  - Private, non-backed-up AtomicFile handoff in `noBackupFilesDir`.
  - Stores current scope, manual drafts, capture token, reviewed rows/chat, and save token.
  - Only explicit review confirmation publishes included text to this journal.
  - Checks Viber uncertainty (unlinked, unrecognized node, repeat, overlap, alias hints); Messenger unlinked/repeat flags also require explicit acknowledgement.
  - Media/link/attachment/locked rows remain excluded. Journal handoff is not ledger save.
- `app/src/main/java/com/myanmar/ledger2d/feature/main/DirectEntryTextPolicy.kt`
  - Shared text-only and structural media/link/attachment exclusion guard.
- `app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt`
  - Uses existing `BetExpansionEngine.smartExpand`, `BetParser.aggregate`, and `SessionScopedLimitValidator`.
  - Validates agent/customer ownership, date/session, weekdays/closed days, limits and closed numbers.
  - Per-draft parse failure blocks the entire batch.
  - Preview is advisory. Confirmation recomputes inside Room transaction, revalidates exact scope and immutable reviewed values, and writes entries plus idempotent audit receipt atomically.
  - Existing reviewed-batch support preserves per-message allocations; do not flatten multiple messages into one synthetic persisted entry.
- The authoritative Quick Entry UI and ViewModel are under `app/src/main/java/com/myanmar/ledger2d/feature/main/` (not a new feature/quickentry package). Start with `Screens.kt`, `DirectPremiumInputBox.kt`, `LedgerViewModel.kt`, and `QuickEntryBubble.kt`.

### Source-specific overlap principles

- A message body's equality, geometry, path, timestamp, or optional node identity alone is not proof of occurrence identity.
- Preserve ordered source occurrence and provenance.
- Window conflict blocks joining.
- Missing time is unknown, not proof of equality.
- Automatic overlap resolution requires unique compatible ordered evidence and valid placement.
- An uncertain single candidate remains reversible/reviewable and must not become a canonical anchor.
- Ambiguity preserves occurrences rather than guessing.
- Viber and Messenger have different parsing/overlap policies. Do not copy Viber geometry rules into Messenger or assume their default inclusion filters are identical.
- Viber may lack title evidence; missing title is not proof of same-chat identity. Messenger requires a verified consistent title.
- Repeat/unlinked/overlap/alias flags are review hints, not verified duplicate identities.
- No claim of universally duplicate-free capture is justified by the existing D1 notes.

## 7. Critical AI Preview package mismatch

Current inspected source:

- `app/build.gradle.kts` sets the AI Preview application ID suffix to `.cherryailite` when `-PcherryAiPreview=true`; BuildConfig `CHERRY_AI_PREVIEW=true`.
- Current `ImportPermissionPolicy.useDirectQuickEntry(...)` debug allowlist contains:
  - `com.myanmar.ledger2d.directimportpreview`
  - `com.myanmar.ledger2d.messengerevidence`
- Personal release allowlist is `com.myanmar.ledger2d`.
- `com.myanmar.ledger2d.cherryailite` is not currently in that direct Quick Entry allowlist.

Therefore Build 20 AI Preview does not automatically inherit the original direct Import entry route. Do not add this package blindly. Determine which capture components/services are packaged in that variant, check merged manifest and permission behavior, and decide the narrowest safe integration point with tests. Keep the original Import UI and package IDs unchanged.

## 8. Source audit is not complete

The two existing D1 docs are explicitly partial and must not be treated as complete automation certification:
- `capture-review.md` says full CaptureService, BatchActivity, MessengerStructure.filter, ViberStructure parsing, permission/setup/service lifecycle, diagnostics retention/export, resources/manifests, legacy store paths and broader tests still need inspection.
- `import-boundary.md` says full per-source duplicate/overlap merging, CaptureStore, BatchActivity, overlay and setup/permission implementation remain pending in its earlier checkpoint; follow-up docs resolve selected excerpts only, not all paths.
- Existing docs describe inspected source and test fixtures, not a new replay of all tests or physical device validation.
- The user has previously reported duplicate-message recurrence; do not claim that current logic is perfectly duplicate-free.

## 9. Deferred work sequence for Smart Import

### Phase A — re-verify and map, no code changes

1. Re-check branch/HEAD and compare with the accepted 2205 baseline.
2. Re-read Master Plan §19.6 and current governing register.
3. Inspect the complete current source for CaptureService lifecycle, CaptureStore insert/read/review methods, BatchActivity state and button flow, ViberStructure and MessengerStructure parsing/overlap, all helper policies, setup/permissions/manifests, ImportPermissionPolicy, CherryImportAction, DirectEntryJournal, DirectEntryTextPolicy, DirectEntryBatchWriter, Quick Entry UI/ViewModel, and all related tests.
4. Trace exact call graph from user selecting Viber/Messenger to source launch, overlay capture, stop/review, chat identity confirmation, row inclusion, DirectEntryJournal acceptance, Quick Entry form, native preview, owner confirmation, Room transaction and receipt recovery.
5. Build a matrix for Viber vs Messenger: source package, title identity, message row selection, media/link exclusion, timestamp rules, overlap matching, repeated identical text, uncertain candidate, manual review, journal acknowledgement, and save.
6. Confirm the actual Build 20 merged manifest, package ID, service declaration, permission state, and source code availability. Resolve the AI Preview allowlist mismatch by design, not by guess.
7. Record all findings as verified / partial / unknown. No implementation yet.

### Phase B — implementation plan checkpoint

Prepare a narrow additive plan that:
- Reuses existing capture and review APIs.
- Preserves all manual Import behavior and permissions.
- Adds only the minimum AI task orchestration needed for explicit source/chat/scope selection, progress, cancellation, and validated capture results.
- Does not send raw chat dumps to the cloud.
- Uses source-specific review evidence and native parser.
- Requires a phone-local immutable review and owner confirmation.
- Preserves atomic/idempotent receipts and retry recovery.
- Has a rollback path and targeted/full regression list.

Commit the plan first on the approved feature branch.

### Phase C — staged implementation and tests

Implement one small slice at a time. Test with disposable Viber and Messenger fixtures:
- Wrong or same-name chat.
- Missing/changed title.
- Viber missing-title case.
- Mixed date/session.
- Repeated identical text that represents two independent bets.
- True overlap across adjacent captures.
- Cross-chat/cross-source/cross-draw separation.
- Clipped rows and overlapping windows.
- Unsupported media, links, attachment labels and malformed amounts.
- Unrecognized node, alias, unlinked capture and uncertain overlap acknowledgement.
- Limit/closed-day/closed-number refusal.
- Permission loss, screen lock, app/window change, screen-off, service disconnect.
- Stop/cancel mid-capture and process interruption.
- Retry/recovery without duplicate commit.
- Existing manual Viber and Messenger Import regression.
- Existing Quick Entry parser, preview, save, edit/delete and all prior v1–v14 AI protocol regression.

Do not use real customer records or actual private chats as CI fixtures. Phone acceptance must compare real capture output with owner-selected expected source records for both apps; mocked provider tests are not proof of capture accuracy.

### Phase D — acceptance and rollout

- Run targeted tests, full Android tests/lint/APK, Gateway, B0 and Hybrid CI at the exact candidate SHA.
- Inspect test counts, failures/skips, APK package/signature, manifest permissions and artifacts.
- Do not deploy Worker or merge to production as a side effect of a documentation or CI success.
- Schedule owner-controlled phone acceptance on disposable data. Verify capture, identity, overlap, review, cancellation, native confirmation, receipt, and unchanged manual Import.
- Only report Smart Import complete after real end-to-end evidence and owner acceptance.

## 10. Deployment and quota status — do not guess

The current governing register records a Dev v28 rollout receipt on 2026-12-16, with five paired-device capacity, preserved existing pairings, and the previous runtime retained. A later conversation note indicates v29 may have become active and v28 may now be the rollback. This handover audit did not perform a live Cloudflare Worker readback, so the exact active deployment/version/flags are **unverified here**.

Before any deployment-related work:
- Read the current Worker deployment/version and live feature flags using the authorized Cloudflare account.
- Confirm the current rollback version, bindings, Durable Object namespace, secrets/bindings and device pairings without exposing credentials.
- Preserve all existing pairings, quota counters and data.
- Do not redeploy or rotate credentials merely to “refresh” the environment.
- Free-only account policy remains binding; no paid plan/upgrade.

## 11. Current blockers and not-yet-accepted work

- Smart Import: approved design, not implemented.
- Full Import source audit: incomplete; D1 notes explicitly list gaps.
- Build 20 AI Preview package is not in the direct Import allowlist.
- v14 directory profile: offline CI passed; physical device acceptance remains.
- Full AI integrated phone acceptance across chat, memory, reads, calculations, actions and both providers remains.
- Live Gemma/Groq tool adherence, Burmese quality, quota/token cost, real latency, and semantic accuracy must not be inferred from mock CI.
- Current Worker version/flags conflict between repository record and later conversation note; verify live before any rollout.
- Full capability coverage and final Living UI/Settings Diagnostics acceptance remain open.

## 12. Done / not done reporting format

For every next checkpoint, report:
- Branch + exact HEAD SHA.
- Master Plan sections and governing decision IDs used.
- Files changed and why.
- Protected files/flows left untouched.
- Implementation status (not started / in progress / blocked / passed).
- Exact CI run IDs, test counts, failures, skips, APK/package/artifact evidence.
- Whether evidence is offline, mocked, deployed, live-device, or owner-accepted.
- Remaining blockers and next single step.

Never report a design as implementation, a test fixture as a real user workflow, a complete stream as correct answer, a preview as saved data, a tap as a receipt, or a successful CI as physical acceptance.

---
End of handover. After the §19.7 foundation increment, resume Phase A of §9: complete the read-only audit of the existing Viber/Messenger Import pipeline and resolve the AI Preview package/permission boundary before proposing any code change.
