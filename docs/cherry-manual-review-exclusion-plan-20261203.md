# Reversible manual review exclusion — 2026-12-03
Baseline: green Build 2038 (a277c39b56685b5eef2b8b29b0e38b72add0ad01). The reported automatic overlap issue is not resolved; screenshot comparison cannot establish underlying message identity. No new capture, automatic matching, betting-specific processing, permission, Messenger, parser, filter, schema, or Research changes.
- On an existing Viber review row already flagged as uncertain and selected, expose the existing manual exclusion action directly. The user must explicitly choose it; retain the original row, text, metadata, and other rows.
- Excluded records remain available under the existing excluded-review control; the existing restore action remains. Keep current confirmation guard, media lock, and source snapshot verification.
- Preserve scroll location as far as possible after a manual exclusion. Do not add any new automatic exclusion or deduplication rule. Do not modify normal selected rows or other apps.
- Synthetic tests check that selecting a row to exclude does not mutate another identical-looking row or original content, and that locked rows cannot be restored by the shared manual selection action.
- Verify diff and CI. Device interaction and actual overlap root cause remain unverified.
