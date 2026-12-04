# Cherry flexible Input Box parser and two-source Import — 2026-12-04

Baseline: approved debug Build 2067, aabc0f8254652dceec2b12265511a3b680dac923. Continue on feature/cherry-messenger-repair-from-43bb5e-20261203, never main.

## Scope and acceptance
- Preserve all 14 existing QuickFormat identities, manual/reverse semantics (including doubled amounts for 11R), source text, per-message draft identity, capture/review engines, date/session and all-or-nothing ledger validation.
- Normalize Myanmar and Unicode decimal digits, whitespace and common fullwidth punctuation for parsing only. Accept mixed separators, comma lists with a common price, unambiguous independent priced clauses, mixed format groups with a common price, and same-line independently priced formats. Preserve existing tests and avoid guesses where more than one materially distinct interpretation is possible.
- Recognize aliases ပိတ်, ထိပ်စီး, ညီအစ်ကို and existing aliases; longest full token first (အခွေပူး before အပူး/ပူး, ပါဝါ before ပါ). Explicit စုံပူး/မပူး are even/odd doubles; အပူးစုံ/ပူးစုံ interpreted as all doubles (explicitly document this convention, subject to user confirmation; if uncertain, reject rather than silently guess). Do not introduce enum changes for subgroups.
- Accept positive exact integer kyat amounts, grouping commas, K/ထောင် suffix including exact decimal thousands, Burmese တစ်ထောင်, multiplication separator ×, explicit positive sum notation. Reject negative, zero, fraction-of-kyat, overflow and malformed input. Existing plain numeric group syntax retains its meaning.
- Multiple format groups: each explicitly listed group contributes its own amount; overlaps add, not silently deduplicate. This is consistent with existing cross-line aggregation. Reject ambiguous syntax and unsupported wording.
- Recognized declared total is a checksum; disagreement blocks confirmation and highlights total line. Never turn unrelated text into a stake or silently discard unrecognized content.
- Report invalid original physical line numbers in DirectBatchPreview and highlight only those lines in Input Box while preserving original text and cursor offsets. No partial saving; reparse inside transaction.
- Import header: remove More, other app menu/list and related unused state; retain Viber and Messenger readiness, animations, explicit capture, resume and setup.
- Regression: new parser tests cover user examples, legacy syntax, ambiguities, invalid amounts, totals and aliases. Verify debug APK/CI before device acceptance. Existing release gate unchanged. No Research/Better Data or capture engine changes.

