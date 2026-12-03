# Messenger review and handoff repair — 2026-12-03

## Baseline and scope
- Base repository: `thetmyopaing4889-svg/Ledger2D`
- Base branch: `feature/cherry-direct-import-from-build1985-20261128`
- Base commit: `43bb5e1a854da1258d2b6d18bd90d409acb397d1`
- Base CI: Android CI run `47058758122` succeeded, including unit tests, lint, debug APK and release APK verification.
- Work branch: `feature/cherry-messenger-repair-from-43bb5e-20261203`
- Messenger-only review, handoff and parser regression work. Do not edit `main`, release behavior, Viber capture/review, OCR, Research, SET/LIVE, dashboards, permissions, overlay lifecycle, or database schema. Do not merge or claim combined acceptance; Viber + Messenger combined device testing is a later user-requested step.

## Evidence limits
- The latest Messenger device evidence records one thread header, one composer, three observed message wrappers and three synthetic test bodies in order, among 188 visible nodes. Stable Messenger resource IDs were not observed.
- This is evidence for the tested layout only. It does not prove arbitrary Messenger layouts, media/attachment captions, message timestamps, cross-snapshot chronology, or stable chat identity.
- Preserve the conservative app-specific wrapper parser and fail-closed behavior. Do not invent resource IDs, infer missing message boundaries, read hidden windows, add privileges, or automatically deduplicate by text.
- Chat title is display text, not a unique identity. User must compare the original Messenger chat and explicitly confirm the batch.

## Changes
1. **Single-snapshot review:** When one explicit capture produces only validated Messenger text-wrapper candidates, include those candidates by default. Keep per-row manual exclusion/edit/split/merge controls so the user can correct an exceptional row. Preserve each message body and its line breaks exactly.
2. **Multiple-snapshot review:** When a batch contains more than one explicit capture, leave rows unselected by default. Keep capture number and unlinked-order warnings. Identical text across snapshots is only a possible repeat; do not delete or merge it automatically. Identical text within one snapshot remains two independent messages.
3. **Acknowledgement gate:** Require a fresh explicit acknowledgement before transferring any multi-snapshot Messenger batch. The acknowledgement must cover original-chat identity, capture order and possible repeated text. If the reviewed rows or batch change after acknowledgement, require review again. The existing Viber acknowledgement behavior must remain unchanged.
4. **Text and parser handoff:** Keep the shared text-only guard for links, forwarded/share labels and media/attachment content. Do not truncate mixed text/link messages. Preserve ordinary numeric punctuation, Burmese/English digits, multiline bodies and ordinary sentences that merely mention media.
5. **Input/Preview checks:** Imported Messenger messages remain separate draft records. Existing `BetEngine.smartExpand()` handles each message's formats; the aggregate Preview and `SessionScopedLimitValidator` continue to enforce closed numbers and agent/customer limits. No line/space-based splitting of one message into multiple records.

## Regression tests
- Messenger structure: single snapshot defaults to included; same-snapshot identical bodies remain separate; multi-snapshot rows remain unselected, retain capture numbers and repeat/order warnings; chat-title mismatch remains rejected.
- Review gate: multi-snapshot Messenger requires acknowledgement; one clean snapshot does not; acknowledgement never bypasses an empty selection or invalid batch.
- Journal: Messenger handoff preserves Burmese/English numeric text and format strings, while links and media/attachment candidates remain blocked.
- Preview/ledger: Messenger-origin drafts use the existing smart format parser; closed-number and aggregate-limit checks block confirmation without partial writes.
- Existing Viber, permission, overlay, lifecycle, release-manifest and Research tests remain unchanged and must continue passing.

## Acceptance
- Android CI unit tests, lint, debug APK and release verification must pass.
- CI success is not physical-device acceptance.
- On-device Messenger test remains required: one capture with multiple visible text messages; compare every body with the original chat; confirm chat identity; verify the Input Box keeps one message per numbered draft and that formats/preview/closed numbers behave correctly.
- A second on-device case with multiple captures must verify unselected defaults, snapshot warnings, possible-repeat warnings, manual selection and acknowledgement. No text-only automatic deletion.
- Only after Messenger device checks should the user run the combined Viber + Messenger regression test. No production merge or release claim before the user's acceptance.
