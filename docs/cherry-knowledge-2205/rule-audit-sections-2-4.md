# Rule audit: sections 2–4 — Build 2205

Status: D1 offline documentary review. Immutable baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255. Source reader, original text, mapped implementation branches and selected existing test names inspected. No runtime execution, private history access, new scoring, prediction, or app changes. Findings are source/implementation differences for owner review, not proposed fixes or a formula execution guide.

Sources: [two_d_rules_reader.json](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/assets/two_d_rules_reader.json), [two_d_rules_source.txt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/assets/two_d_rules_source.txt), [CherryBetterDataEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/domain/CherryBetterDataEngine.kt), [CherryLibrarySourceEvidence.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryLibrarySourceEvidence.kt), [CherryBetterDataEngineTest.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/test/java/com/myanmar/ledger2d/core/domain/CherryBetterDataEngineTest.kt). Engine excerpts: lines 313–353 (native tables), 367–486 (input and current branch), 494–505 (eligible slots), 551–568 (scoped born), 645–758 (return and weekly branches).

## Reader table cell provenance
For each table, flattened body cells were compared in order with contiguous original source lines after trimming indentation/outer whitespace, without changing internal text. Headers were excluded because reader uses shorter editorial headings.
| Canonical ID | Body rows | Body cells | Exact contiguous source lines |
|---|---:|---:|---|
| cherry-008 | 10 | 60 | 28–87 |
| cherry-021 | 10 | 30 | 114–143 |
All 90 body cells match under that comparison. This does not certify that the engine interprets every cell identically, that source percentages are validated, or that header qualifications survive projection.

## Individual branch/disposition review
| Canonical ID | Documentary finding |
|---|---|
| cherry-008 | Table provenance established. Mapped components have distinct current, exclusion and born evidence paths. Previous-week absence/return branch requires complete expected history; the limited-session component uses its own scheduled-slot boundary. Do not generalize one component's duration to all six columns. Source headers and claims about frequency are not measured evidence. Full component output parity remains open. |
| cherry-009 | Mapped immediate-prior current branch inspected. Native arithmetic group implementation is distinct from a generic named-group dictionary. Source does not specify all current-scope boundaries. |
| cherry-010 | Mapped born branch inspected; current-week origin, week-end scope and existing stop-on-observed-hit policy. |
| cherry-011 | Mapped born branch inspected; same week scope, distinct named/direct group interpretation. |
| cherry-012 | Mapped born branch inspected; shares evidence family with 016, not independent specificity credit. |
| cherry-013 | Mapped born branch inspected; week scope and existing stop policy. |
| cherry-014 | Mapped born branch inspected; week scope, literal listed trigger treatment. |
| cherry-015 | Mapped born branch inspected; week scope, direct named-group interpretation. |
| cherry-016 | Mapped born branch inspected; shares family with 012. |
| cherry-017 | Two mapped born components inspected; native arithmetic-break expansion is broader than literal examples in source. Keep separate evidence identities. |
| cherry-018 | Original wording contained in source; no canonical component mapping in inspected map. Do not equate this with proof of absence of any similar native behavior or a recorded miss. |
| cherry-019 | Mapped weekly-watch branch inspected. Distinct observed coverage, not a triggered birth score. Engine comment uses fixed additional distinct-hit completion; source expresses alternative follow-up counts. This is a semantic difference to review; not a recommendation about stakes. |
| cherry-020 | Mapped weekly-watch branch inspected. Source evidence presentation treats coverage separately from binary rule success. Do not turn incomplete coverage into per-draw losses. |
| cherry-021 | Both table projections and mapped born branches inspected. Reader preserves original body cells; source heading uses five days, inspected engine uses current-week end. Native wheel constant for the 77 row differs from reader/source; the 44 born constant also does not contain every explicitly reversed pair indicated in the source row (including the reverse of one listed power pair). Keep reader, implementation and prior owner clarification separate until resolved. No changes made. |
| cherry-022 | Original wording contains a two-day horizon; no canonical component mapping in inspected map. No independently verified native implementation inferred. |
| cherry-023 | Mapped born branch inspected; separate source card shares family with corresponding 021 parent. Implementation week-end scope is more specific than original qualitative timing. |

Common caveats: strict history normalization and immediate-prior requirement are separate from current-week born/watch behavior. Week-scoped born instances freeze eligible scheduled open slots and stop according to existing scopedBorn policy; a missing result is not proof of a failed lifetime. Named group literals and complete arithmetic groups are not interchangeable. No duplication of engine rules into AI runtime.

## Existing test-source evidence
Selected existing test names include bornRuleIsRemovedAfterObservedMatchingHit, bornWheelExpiresAtEndOfOriginWeek, futureDrawsAreNeverReadAsInputs and newSourceTwoCalendarDaysAndReviewedWeeklyRulesExpireAcrossWeekend. These are inspected source declarations, not executed tests or exhaustive verification of the 16 records. Dedicated table-to-engine parity fixtures and owner clarification cross-check remain open.

## Progress
16 additional canonical entries reviewed at mapped-branch/disposition level (14 mapped and 2 unmapped); cumulative 23/98 including the previous seven. Full semantic, fixture and owner parity is not complete. Table-cell comparison verified only these two tables; remaining three tables and sections 5, 6, 8, 9, 10 remain to review. No original code, source asset, data, runtime or permission change.
