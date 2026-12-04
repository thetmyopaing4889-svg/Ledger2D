# Cherry Direct Import — Viber + Messenger Overlap Repair Plan
Date: 2026-12-03

## Baseline and scope

- Work only on `feature/cherry-messenger-repair-from-43bb5e-20261203`, based on `5e937a2ec9545867cbc086c6b2da54f57478296e`.
- Do not merge to or modify `main`.
- Scope: debug Direct Import preview, Viber and Messenger capture parsing, overlap resolution, review UI, and the tests needed for those paths.
- Do not change Research workspace, Better Data, 2D Analysis, OCR (still removed), SET/live result flow, capture permissions, overlay lifecycle, or the existing explicit-tap-only content access policy.

## Evidence from the current implementation and the two device screenshots

### Viber

- The supplied Viber review screen shows the same visible message body twice. One row has no displayed time; the other shows `12:07 PM`.
- `ViberStructure.Message.same()` requires non-empty, equal timestamps and equal message text.
- `ViberStructure.parse()` currently associates a timestamp only when it is found under the same immediate parent path as exactly one `textMessageView`.
- `ViberStructure.singleEvidence()` therefore cannot identify a boundary overlap when one capture has no timestamp for that row.
- `ViberReviewOverlapPipelineTest.tc4MissingTimestampDoesNotCreateFalseSingleMatch()` currently expects the duplicate to remain as two rows. That test encodes the observed failure mode and must be replaced with safer expected behavior.

### Messenger

- The supplied Messenger review screen shows `CHERRY_TEST_C / 78.90 / 1000 + 2000` twice.
- `MessengerStructure.offset()` can align multi-row overlaps, but requires at least two unique shared message anchors.
- `MessengerStructure.singleOffset()` currently requires the same child-index path, view ID, parent ID, and near-identical screen bounds. These are layout clues, not guaranteed message identities; paths and screen coordinates can change after scrolling or view recycling.
- `CaptureService.collectMessenger()` currently retains the recognised message wrapper, media markers, and composer, but does not retain a structured timestamp hint or optional AccessibilityNodeInfo unique ID for each message.
- Existing single-row tests use the same path and same bounds. The test suite does not adequately cover a one-row overlap after a real scroll with changed path/bounds.

## Online research findings and engineering constraints

1. Android's `AccessibilityNodeInfo.getUniqueId()` exists from API 33, may return null, and is useful across layout refresh only when the source app supplies the same unique ID for the replacement node.
2. `getViewIdResourceName()` reports the source View's resource name. It is not a per-message ID. The service already requests `FLAG_REPORT_VIEW_IDS`.
3. `getBoundsInScreen()` returns screen coordinates. It is useful for geometry/translation checks, not as a persistent message identity.
4. RecyclerView stable IDs exist only when the source adapter publishes unique item IDs. A third-party app's adapter does not guarantee that an external AccessibilityService can obtain such IDs.
5. Android `TYPE_VIEW_SCROLLED` events may expose scroll delta/offset and visible item indices. The platform documentation notes that these events are not guaranteed to be sent directly, so treat them as optional supporting evidence, never as the sole proof of message identity.
6. Messenger's exposed accessibility tree can vary by app version. Actual-device diagnostics are required; synthetic tests alone are insufficient.

## Non-negotiable correctness rules

- Raw captured accessibility snapshots remain immutable and recoverable. Review output is derived data.
- Never merge or delete a message using body-text equality alone.
- Never treat child-index path, resource ID, parent ID, or absolute screen bounds alone as a stable message ID.
- A true separate message with the same sender/body must not be silently deleted.
- If identity evidence is insufficient, preserve the raw source and expose a reversible review decision; do not pretend the match is certain.
- Normal review UI has no per-message checkbox, no repeated yellow warning paragraphs, and no repeated chat-name confirmation. Keep one final confirmation. Rare ambiguous rows use the existing per-row overflow menu for a one-tap include/restore decision.
- Do not show the old `ချန်ထားသောစာ` wording in the normal UI.

## Planned implementation

### A. Capture evidence (shared capture service)

- Keep reading chat content only after the user's explicit Cherry overlay tap. Do not traverse the accessibility tree from accessibility events.
- Add optional `getUniqueId()` capture behind an API 33+ guard. Store it only when non-empty; never assume it exists.
- Retain bounded, package-scoped message metadata needed for reconciliation: sender when exposed, message body, parsed time hint when exposed, message direction/row type when reliably exposed, view/resource ID, parent ID/class, row/container path, bounds, class, and optional unique ID.
- Add optional scroll-event metadata while a capture session is armed: package, event class, event time, scroll delta/offset, max offset, and from/to visible item indices. Do not read event text or query the event source tree. Cap the history and use it only as supporting direction/translation evidence.
- Keep raw chat text out of diagnostics. Diagnostics should report counts, metadata availability, and salted/hash-based message fingerprints only; no raw chat names or message bodies.

### B. Viber parser

- Rework timestamp association to find the nearest common message-row ancestor, not only the immediate parent. Accept a timestamp only when exactly one eligible message row and one valid timestamp belong to that row.
- Capture optional unique node IDs and any reliable incoming/outgoing or sender evidence available in the real Viber tree. Do not invent sender/direction when the app does not expose it.
- Keep media rows in the raw alignment timeline while excluding them from the final text payload, as the current design intends.
- Replace the current missing-timestamp test with cases for:
  - same message where one capture exposes the timestamp and the other does not;
  - nested timestamp nodes under the message row;
  - a stable unique ID available on both captures;
  - same body from the same sender at different times;
  - two genuinely separate identical messages;
  - missing timestamp and missing unique ID (must remain an ambiguous, reversible candidate, not an automatic destructive merge).

### C. Messenger parser

- Extend the explicit-tap tree walk to retain timestamp-like sibling/row metadata within the already verified chat pane. Mark metadata nodes separately so they never become message rows.
- Attach a time hint only to a uniquely identified message row/container.
- Capture optional unique IDs and row/container evidence; keep the existing verified chat-title/composer scope checks and media/link exclusions.
- Replace `singleOffset()`'s path-and-absolute-bounds identity rule. Path and bounds may validate layout geometry, but cannot establish identity.
- Preserve the current multi-row ordered overlap strategy where it is supported, while using relative vertical translation as geometry evidence rather than a message ID.

### D. Shared overlap resolver

Use a confidence ladder:

1. **Exact repeated snapshot:** if chat identity and the entire canonical ordered message snapshot are identical, treat the second capture as a repeated view of the same visible messages.
2. **Multi-row overlap:** align two or more unique shared message anchors in the same order. Validate the scroll/geometry translation and the edge relationship before merging.
3. **Single-row overlap with strong identity:** merge only when the same non-empty source unique ID is present on both captures, or when sender + body + normalized timestamp + boundary position are all unique and consistent with the observed scroll direction.
4. **One side missing timestamp:** allow a merge only if a stable unique ID or equally strong independent identity evidence proves it is the same message.
5. **No stable ID/time and only one matching body:** mark as ambiguous. Keep the raw row. Exclude the uncertain second copy from the default transfer preview only as a reversible pending decision; expose `⋮ > ပြန်ထည့်မည်` for the rare case where it is a genuinely separate message. Do not silently delete it.
6. **Repeated text inside one snapshot or repeated text at different timestamps:** preserve every genuine occurrence.

For every merged overlap, retain provenance linking the hidden source row to the kept source row. Never mutate the raw capture payload.

### E. Review UI and final handoff

- Remove per-row checkboxes and repeated warning text.
- Keep the source chat title visible and confirm chat identity once.
- Show the normal included messages in the first view. If ambiguous overlaps exist, show one compact aggregate status, not a warning on every message.
- Use the existing `⋮` row menu to edit, exclude, or restore an ambiguous row. Keep media/link exclusions locked.
- Keep one final `အတည်ပြုမည်` action. Only show a single consolidated acknowledgement when unresolved ambiguity remains.
- Preserve the original body and source reference through edit, split, merge, reorder, and restore actions.

### F. Cache and data safety

- Keep raw captures and current user edits intact.
- Version the derived review engine/cache so new captures use the new resolver and stale derived reviews cannot silently bypass it.
- Do not blanket-clear Viber review data. Any required migration must preserve source keys, edited bodies, explicit user include/exclude choices, and manual ordering where they can be mapped safely.
- If a legacy manual decision cannot be mapped with confidence, retain the old review unchanged and require a fresh capture/review rather than discard user work.
- Add migration tests for the current database version 6 and all supported upgrade paths before changing the schema or cache policy.

## Regression and device test matrix

1. Same screen captured twice without scrolling.
2. Forward scroll with two or more overlapping rows.
3. Backward scroll with two or more overlapping rows.
4. Forward and backward scroll with exactly one shared boundary row.
5. One-row overlap with timestamps on both sides.
6. One-row overlap with timestamp missing on one side but the same non-empty unique ID.
7. One-row overlap with no timestamp and no unique ID: ambiguous, reversible, and not silently lost.
8. Same sender/body with different timestamps: keep both.
9. Same sender/body repeated twice in one screenshot: keep both.
10. Same sender/body/time repeated as two genuine messages: do not auto-delete without independent identity evidence.
11. Media/link rows remain excluded but can still anchor sequence alignment.
12. Chat-title mismatch or ambiguous chat scope: reject the batch.
13. Three or more captures with forward/backward scrolling and repeated screens.
14. Scroll event unavailable, zero delta, fast scroll, and changed viewport.
15. Messenger fixture reproducing the supplied `CHERRY_TEST_C` duplicate.
16. Viber fixture reproducing the supplied message with a timestamp on only one capture.
17. Cache migration and manual edit/restore preservation.

### Device validation procedure

- Use clearly fake test messages only (for example CHERRY_TEST_A/B/C and equivalent Viber test messages).
- For each app, capture the same screen twice, scroll by one message and capture, scroll several messages and capture, then scroll backward and capture.
- Include two distinct messages with exactly the same body to prove that the resolver does not collapse genuine repeats.
- Compare captured raw message fingerprints/counts against the final preview and imported draft count.
- Verify the actual installed Viber and Messenger versions on the user's device. Do not mark Ready based only on Robolectric/synthetic tests.
- Diagnostics remain on-device and redacted; never upload full private chat content automatically.

## Acceptance criteria

- The supplied Viber and Messenger duplicate scenarios are represented by regression tests.
- Forward/backward one-row overlap is resolved when strong identity evidence exists.
- Ambiguous one-row overlap is recoverable and never silently destroyed.
- Distinct repeated messages remain intact.
- Chat scope, media/link exclusion, ordering, source provenance, and manual edits remain correct.
- No checkbox or repeated yellow warning UI returns.
- All unit tests, lint, debug APK build, migration tests, and physical-device checks pass.
- Only then declare the import path Ready.

## Stop/go limitation

A third-party app may expose neither a stable message ID nor a timestamp for a message. In that case, no external AccessibilityService can prove that two identical single-row observations are the same message from text alone. The safe fallback is a reversible ambiguous decision, not a false claim of perfect automatic deduplication.


## 2026-12-04 addendum — Messenger multi-row overlap failure

### New device evidence
- The latest Build 2060 Messenger review screenshot shows seven rows where the source chat shows the sequence `A, B, C, D, E` but the review contains `A, B, C, B, C, D, E`. The two-row `B, C` overlap is not being linked.
- Re-reading `MessengerStructure.offset()` identifies a concrete failure gate: even when two ordered, unique sender/body anchors match, the resolver rejects the overlap if either row's left/right bounds or height differ by more than 4 px, or if the two rows' vertical translations differ by more than 4 px. Screen bounds are layout geometry and can change with scrolling, viewport changes, text wrapping, and row re-layout; they are not message identity.
- When this strong multi-row match is rejected, `singleOffset()` intentionally refuses to downgrade an already-detected multi-row sequence, so the batch falls through to `start == null` and appends the entire next snapshot. This explains the observed duplicate pair as a concrete code path, though the precise pixel delta on the user's device is not recorded.

### Revised implementation decision (Messenger multi-row only)
- For a multi-row overlap, use an ordered contiguous sequence of at least two unique shared anchors. Each anchor must match exact sender + body, be unique in each snapshot, and have compatible optional identity evidence: if both non-empty source unique IDs exist they must agree; if both normalized time hints exist they must agree.
- Keep candidate-offset uniqueness and `placement()` validation against the canonical timeline. If more than one offset fits, an anchor repeats within either snapshot, or optional stable identity evidence conflicts, do not auto-merge; preserve all source rows for reversible review.
- Remove absolute screen-bound, row-height, and per-row translation thresholds as hard rejection gates for this multi-row sequence match. Bounds may remain available as supporting diagnostics, but must not veto two or more otherwise unique ordered anchors.
- Keep the stricter single-row rule unchanged: one matching body without a shared non-empty unique ID or other strong identity evidence remains ambiguous and reversible, never silently deleted.
- Do not change `CaptureService`, Viber capture/review, the database schema/cache, permissions, overlay lifecycle, normal UI, or other workspaces in this focused Messenger patch.

### Required regression tests for this patch
1. Two-row `B,C` overlap joins `A,B,C` + `B,C,D,E` into five rows when screen positions shift by more than 4 px and row heights/relative translations change.
2. The same ordered two-row overlap still joins on backward scroll and on a return to an earlier screen with changed bounds.
3. If both captures provide non-empty but different unique IDs for a candidate anchor, preserve both snapshots and mark the later capture unlinked.
4. Existing repeated-body, same-snapshot duplicate, ambiguous alignment, single-row reversible overlap, media/link, chat-scope, and review-cache tests continue to pass.
5. Run `testDebugUnitTest lintDebug assembleDebug assembleRelease` on this feature branch. CI success is not physical-device acceptance; re-test the user's exact Messenger dummy chat before calling it fixed.

This addendum narrows and supersedes the previous geometry-translation requirement only for multi-row Messenger overlap. All safety and reversible-review rules above remain in force.


## 2026-12-04 UI addendum — shared source-chat identity card and quiet review

### User-confirmed requirements
- Remove the first-view `ထပ်နိုင်သောစာ ... ပြန်စစ်ရန်` warning/button. It makes users suspect the imported messages are duplicated even when the user will compare the visible review with the source chat themselves.
- Do not show duplicate-warning wording in the confirmation dialog either. Use neutral source-chat/order confirmation wording only when an acknowledgement is genuinely required for another safety reason.
- Display the source chat name inside a clearly highlighted cherry-coloured background card, not as plain text.
- Use exactly the same chat-name card design for Viber and Messenger. Both sources share `BatchActivity.review()`, so keep one shared implementation.
- Preserve the ability to inspect excluded rows without a warning banner: expose a neutral optional action in the overflow menu when excluded rows exist. Do not silently change row inclusion or delete source data as part of this UI-only adjustment.

### Scope / safety
- UI-only changes in `BatchActivity.java`.
- Do not alter Messenger overlap matching, Viber parsing/capture, message inclusion rules, database schema, permission flow, overlay, Main, Research, or Better Data.
- Keep Messenger's manual acknowledgement gate for genuinely unlinked captures and Viber's other non-overlap safety acknowledgement where applicable.
- Remove `BatchLogic.hasUnreviewedPossibleOverlap(rows)` as a reason to show the extra Viber duplicate acknowledgement; the neutral review remains user-verifiable.
- Regression-check that included rows and excluded rows remain unchanged, and both app sources render the same source-chat card.
