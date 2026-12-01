# Cherry Import — Viber review filter plan
Baseline: Build 2028, f5c85b39920c1f0b9ed15a84bb749c3fed7ef9b4.
Scope: demo/debug Viber review only. Do not change main branch, Research, overlay/permission, accessibility collection, Messenger, database schema, source message structure or transfer rules.

## Phase 1: generic number-presence filter
Keep the existing media/link guard and Viber message parsing/scroll overlap intact. Apply a lightweight number-presence check only to recognized review text after overlap resolution. English 0–9 and Myanmar ၀–၉ count. Do not alter source text or timestamps. On a freshly generated review, text without either digit set is unchecked and stays available through the existing excluded-review control. Manual review and confirmation remain required. Preserve existing cached reviews and user edits; do not reset the DB or reprocess old batches. No new access or capture capability, external services, OCR, or automatic sending.

## Phase 2: format policy
A number is not proof of relevance. Exact permitted formats and counterexamples are not yet specified; do not invent domain-specific matching rules. A later, separately agreed user-defined format policy may operate on explicitly selected text. Number-bearing phone numbers, dates and ordinary sentences can still match phase 1.

## Verification
Synthetic tests for ASCII and Myanmar digits, blank/plain text, mixed scripts, original content preservation, media lock regression and duplicate/ordering behavior. Confirm current CI and demo APK status; actual device behavior and timing require a device. Target: filter-only 1,000 synthetic texts under 1 second on the target phone; no measured performance claim until benchmarked. No production release or main merge.

## Approved follow-up — Build 2030 baseline
Preserve Viber structure and existing manual review. No allowlist. Use a conservative general-purpose review filter with separate number, format and blacklist reasons. Normalize Myanmar digits only in a temporary comparison string; never change the original. Format: only a complete, unambiguous ISO calendar date or 12-hour clock with AM/PM (optional explicit date/time label). Blacklist: only a complete, explicitly labeled phone/contact number, account number or OTP/verification code. Unlabeled numbers, mixed content, unfamiliar formats and multiline text stay available by default. These are review defaults, not deletion or transfer restrictions. Do not add domain-specific transaction recognition, capture capability, automatic transmission, or parser changes.
Keep the existing excluded-review recovery and confirmation. No database migration or cached-review reset. Test synthetic examples including mixed messages and original preservation, plus a repeatable host-only filter benchmark; target-phone timing and full Android UI/CI are separate. No intermediate APK request to the user. No claim of universal correctness.
