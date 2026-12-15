# Myanmar domain glossary — source-grounded first pass

Status: D1 offline draft; terminology only, not a new execution engine or published AI skill. Baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255. Source-backed meanings from existing app; regional usage and owner-specific shorthand are not assumed. See [parser](myanmar-2d-parser.md), [database context](database-context.md), [workflow](app-workflows.md), [financial core](financial-core.md), [history recovery](history-recovery.md), [rule register](rule-audit-register.md). The reader asset and original text are different provenance layers, not a verified predictive reference.

| Term | Meaning in the existing software / disambiguation |
|---|---|
| ဒိုင် / Agent | Recorded agent identity; saved entries may retain historical ownership; display name is not a unique ID. |
| ထိုးသား / Customer | Customer identity within agent scope; all customers is an aggregate, not an individual. |
| အကြိမ် / ပွဲ | Draw session (morning or evening) in a specific date; not interchangeable with day or week. |
| မနက် / ညနေ | MORNING / EVENING native session; selected working date/session and LIVE clock are separate. |
| ထီပေါက်စဉ် / ပေါက်ဂဏန်း | Existing result view / saved result; distinguish LIVE display, temporary, confirmed and stored winner. |
| အတိတ်ရလဒ်များ | Historical result archive and update; not current LIVE polling or a reset. |
| ပိတ်ရက် / OFF | Owner-defined closure and externally observed OFF have separate records and authority; missing result is neither. |
| ပိတ်ဂဏန်း | Existing number acceptance restriction in agent scope; not a historical absence or an exclusion claim in analysis. |
| ကန့်သတ်ပမာဏ / Limit | Native amount restriction scoped by owner/date/session; not a payout or commission. |
| ထိုးကြေး / စုစုပေါင်းထိုးကြေး | Recorded stake and aggregate stake; preserve native scope and exact amount. |
| ပေါက်ကြေး | Native winning payout calculated from saved rate and confirmed result; pending is not a genuine zero. |
| ကော်မရှင် | Commission; distinguish saved gross, confirmed rebate and net. Historical report field names are not sufficient proof of net-rebate semantics. |
| စာရင်းရှင်းတမ်း | Settlement statement; customer and agent sign conventions differ; not ordinary voucher. |
| အကွက် / ဂဏန်းတွဲ | Existing pair/entry/display terminology; a pair identity is not the number of recorded entries or the amount. |
| ထိပ် / နောက်ပိတ် | Tens position / ones position, respectively, in parser and analysis terminology. Context matters: ပိတ် alone may also refer to closure. |
| အပူး / အခွေပူး | Separate native format names; do not merge or infer input support by similarity. See parser source. |
| စုံ / မ | Even / odd digit, zero even; position order preserved for pair parity. |
| ပါဝါ / နက္ခတ် / ညီအစ်ကို | Named native group labels from TwoDigitGroups; categories may overlap. Do not make exclusive category assumptions. |
| R / ပြန် | Explicit native reverse operator in parser context; a return label in a reader rule is not automatically a parser instruction. |
| အထူး (Special) | Visible label of the MANUAL chip in [BetEntryControls.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/BetEntryControls.kt#L34-L65), called by both legacy entry/edit and Direct Quick Entry in [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1392-L1392) and [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1607-L1607). Internal enum remains MANUAL with original label လက်ဖြင့် in [BetEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/domain/BetEngine.kt#L5-L14). UI-only label, not a separate parser or a universal synonym for special limits/rules. |
| ပတ်သီး / တည်ဘော / အပြီးခွေ / ဘရိတ် | Present in reader/source vocabulary; exact parser, group or source-column meaning depends on context. Do not invent synonym or implement separate calculation. |
| လုံးပိုင် / ဝမ်းချိန်း / ဘရိတ် | LONE / WAM / BREAK discovery category labels. Historical fit is not confirmed future result. |
| လက်ရှိမူ / မွေးမူ | Current and born evidence categories in Better Data; separate timing and evidence semantics. |
| အသေမူ / အသေတွဲ | Existing exclusion-related reader terminology; no guarantee of impossible result. Distinguish from owner-set closed number. |
| ပျောက်ဂဏန်း | Historical absence terminology in Analysis; incomplete records cannot prove absence. |
| အောင်ချက် / အောင်ခဲ့သောမူများ | Recorded eligible evidence counts and derived shelf; absence of score is not failure. Distinguish DRAW/BIRTH/WEEK/CUT units, raw vs offered. |
| Formula / Champion | Historical formula terminology; current V3 and retained older Champion components must not be conflated. |

## Unknown or ambiguous language
Use the existing UI label and native scope. If a colloquial phrase may mean a profile, format, result or rule, do not guess. Preserve the user's raw wording; ask a concise contextual question or use a later approved read-only native resolver. Do not invent regional aliases, source examples, time horizons, or historical scores. No independent calculation, automatic write, or permission escalation. No claims of guaranteed outcomes.

## Provenance
Parser and group semantics: [BetEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/domain/BetEngine.kt), [TwoDigitGroups.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/domain/TwoDigitGroups.kt). Reader terminology: [two_d_rules_reader.json](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/assets/two_d_rules_reader.json), [two_d_rules_source.txt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/assets/two_d_rules_source.txt), [TwoDReaderCatalog.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/TwoDReaderCatalog.kt). Existing financial and result distinctions: prior source-linked library chapters listed above. All meanings are scoped to this application; owner glossary review remains pending. This pass adds a concise terminology index and structural mapping audit, not full per-rule verification.
