# Viber review regression audit — 2026-12-02
## Scope and baseline
Read-only source audit completed against Build 2032 (50ad5b3b2e41a42a5d71e1fbd130fdc8eada7088). Standalone Test 15 (5e49ae63) and Build 2009 (8da231a06) have identical ViberStructure blob 4524942eec1cbf3994c958052ad13036eb90fb5e. Build 2028 and 2032 share cd962c7021fd98fe6501203a752c0992341a0b2b. Preserve all existing user edits, permission boundaries, manual confirmation, and production/main/Research. No new collection capability, private chat exports, automatic processing of third-party messages, or parser changes.

## Findings
- Existing overlap algorithm is unchanged; it intentionally declines single-message or ambiguous matches. Media classification and description-only input changed before overlap, so old tests alone do not prove equivalent behavior.
- The user's screenshot establishes a repeated-looking row and an uncertain-order warning, but does not establish stable identity or exact root cause.
- Number/format/blacklist review defaults run after overlap in ViberReview; no direct change to overlap.
- Missing timestamp is not proof of incomplete text. Never infer a timestamp or automatically discard a distinct message solely because body and displayed time coincide.
- Current BatchActivity counts uncertain rows but confirm enablement does not require uncertainty to be resolved. This differs from the original master plan's explicit review gate. Pending review must remain recoverable; require intentional review rather than silently choosing ambiguous items.
- No device measurement or claim of full mixed-media correctness.

## Test-only checkpoint
Synthetic, self-contained dummy records only: preserve distinct identical messages, preserve uncertain rows and missing timestamps without invention, and retain review choices without silent deletion. Existing clean fixture stays unchanged. Use CI for the unit-test checkpoint; device acceptance is separate. No live chat access or transmission in tests. Do not change app runtime or expand capture/collection in this checkpoint.
