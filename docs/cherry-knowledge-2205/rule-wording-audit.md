# Reader wording provenance and first section engine audit — Build 2205

Status: D1 offline documentation. Immutable baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255. No actual history, personal records, forecasts, new tests or engine changes. This pass compares source wording and software boundaries; no claim of predictive validity.

Sources: [two_d_rules_reader.json](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/assets/two_d_rules_reader.json) (blob 49c681848f9f1bc8caf277c7b2d7416379c69986), [two_d_rules_source.txt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/assets/two_d_rules_source.txt) (blob cb0ff6e63b666acebfa185aed15132507d9ec185), [CherryBetterDataEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/domain/CherryBetterDataEngine.kt), [CherryRuleSources.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryRuleSources.kt), [CherryLibrarySourceEvidence.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryLibrarySourceEvidence.kt), [CherryBetterDataEngineTest.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/test/java/com/myanmar/ledger2d/core/domain/CherryBetterDataEngineTest.kt).

## All canonical text provenance
Compared each reader text against its corresponding original section after NFC normalization and whitespace collapse, preserving all non-whitespace characters. This is contiguous text containment, not a semantic equivalence or table-cell audit. 71 of the 75 original-section reader text fields are contained in their corresponding original sections. 23 added section-10 rules have no corresponding section in the legacy text asset; the reader and existing editorial image-reference layer are evidence of their inclusion, not independently verified original image provenance.

| Source section | Canonical rows | Text contained |
|---|---:|---:|
| 1 | 7 | 6 |
| 2 | 1 | 0 |
| 3 | 12 | 12 |
| 4 | 3 | 2 |
| 5 | 8 | 8 |
| 6 | 26 | 26 |
| 8 | 15 | 15 |
| 9 | 3 | 2 |
| Total original sections | 75 | 71 |

Four exceptions were individually inspected, not silently treated as defects:
- cherry-004 combines two original reference-related bullets into one reader paragraph; not verbatim as one contiguous original passage.
- cherry-008 adds an editorial introduction to the section-2 table; body containment is not the appropriate table verification method.
- cherry-021 introduces a two-part table. The original section heading includes a time qualification not repeated in the reader introduction; preserve the distinction and defer complete table/time parity review.
- cherry-090 is an editorial table introduction corresponding to the section-9 heading. Cell-level parity and scope remain open.
No source text or examples rewritten. All 98 statuses recorded in [the canonical register](rule-audit-register.md).

## First section: seven canonical entries
Inspected the actual engine branch around lines 540–643 and source-reference declarations, rather than inferring behavior from mapping names. This table describes provenance and interpretation limits only; it is not an execution guide or outcome recommendation.

| Canonical ID | Source/engine audit finding |
|---|---|
| cherry-001 | Original wording retained; current mapped branch inspected. Original text uses successive fallback wording; engine groups the components into one current evidence record. Do not assert staged fallback parity. |
| cherry-002 | Original wording retained; current branch inspected. The implementation explicitly interprets return evidence using its current-week prior records; that time interpretation is an implementation choice, not explicitly stated in the short original sentence. |
| cherry-003 | Original wording retained; mapped current branch inspected. Source term is broader prose while code supplies a specific condition and current-week evidence. Owner wording/time equivalence remains open. |
| cherry-004 | Combined reader wording; mapped reference branch inspected. Reference input is separate from official results; existing morning-only gate and valid-input requirement. |
| cherry-005 | Original wording retained; revised current reference branch inspected. Revised ID is separate from legacy evidence; current branch uses current-week return evidence. Do not pool old and new score histories. |
| cherry-006 | Descriptive definition retained; no component mapping. Not evidence of an independently scored executable rule. |
| cherry-007 | Descriptive wording retained; no component mapping. Not evidence of an independently scored executable rule. |

Common current-day branch boundary: the first three mapped entries use the previous calendar day's complete confirmed sessions in the same week, with no stale-day substitution or Friday-to-Monday rollover. Source wording does not specify every one of these boundaries. The reference branches are separately morning-gated. These observations are not a full predicate/output audit or an authorization to reproduce the engine.
Selected existing test evidence: inputs930OnlyActivateForMorning asserts morning reference inclusion and evening exclusion for the mapped reference ID. No new execution. Full individual fixtures and owner clarification review remain needed.

## Remaining audit
Section 1: all seven reviewed for textual provenance and mapped branch or descriptive status; complete semantic and test parity still open. Other 91 entries: structural map and text provenance status recorded, but no claim that engine bodies/time scope have been individually verified. Next: other sections, table-cell parity, owner-approved clarifications and added image provenance. No runtime publication or changes to original app.


## Follow-up review
See [sections 2–4 audit](rule-audit-sections-2-4.md) for 16 additional branch/disposition reviews and 90 original table-body cells. Cumulative 23 of 98 entries reviewed at this limited level. The earlier remaining-work statement describes its original checkpoint; full semantic and fixture parity remain open.


## Further follow-up
See [sections 5–6 audit](rule-audit-sections-5-6.md): 34 additional branch/disposition reviews and one table (20 body cells). Cumulative 57/98 at this limited audit level. Full semantic, owner and test parity remains open.


## Final first-pass rule disposition checkpoint
See [sections 8–10 audit](rule-audit-sections-8-10.md): remaining 41 entries and 40 table body cells. Cumulative 98/98 limited review, 150 table body cells across five tables. Full semantic, source-image, owner and fixture parity remain open.
