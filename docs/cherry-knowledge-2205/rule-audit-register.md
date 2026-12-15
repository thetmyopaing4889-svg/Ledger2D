# Canonical reader rule audit register — Build 2205

Status: D1 offline inventory and source-map audit. Immutable baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255. Sources [two_d_rules_reader.json](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/assets/two_d_rules_reader.json), [two_d_rules_source.txt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/assets/two_d_rules_source.txt), [CherryLibrarySourceEvidence.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryLibrarySourceEvidence.kt), [CherryLibrarySuccessBridge.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryLibrarySuccessBridge.kt). Reader asset blob 49c681848f9f1bc8caf277c7b2d7416379c69986; original source asset blob cb0ff6e63b666acebfa185aed15132507d9ec185. No actual scoring, personal data, formula generation or runtime publication. Individual textual/temporal/engine behavioral parity remains open.

## Verified structural facts
98 unique canonical IDs; 75 records in original sections 1,2,3,4,5,6,8,9, and 23 in added section 10. All 98 have nonempty text. All have an example array, but only 7 contain nonempty example lines; 91 are empty. Five tables have consistent row widths. Ten books, 107 presentation entries, all references resolve and all canonical IDs represented. Repeated entry projections are intentional (including four entries of cherry-008 in category-follow); they are not extra canonical rules. Original source text has sections 1,2,3,4,5,6,8,9, not section 10. Added records require separate owner-source provenance review.
Raw/component source map has 79 keys representing 78 canonical IDs, including two separate projections for cherry-021. 20 canonical IDs lack a raw/component mapping in the inspected map. Current direct offered bridge covers 18 canonical IDs. Legacy direct bridge plus its explicit double-table mappings are separate; presence does not mean a current score. Mapping is not evidence that every portion of source text is executable, that a recorded score exists, or that a rule is accurate. No mapped score may be synthesized for unsupported text.

## Individual register
| ID | Reader title | Section | Example present | Table | Raw/component map | Current direct offered map | Legacy bridge map | Wording/time/engine parity |
|---|---|---|---|---|---|---|---|---|
| cherry-001 | ထိပ်တူ / ပိတ်တူမူ | 1 | Yes | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see audit |
| cherry-002 | ဘရိတ်တူမူ | 1 | Yes | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see audit |
| cherry-003 | ဘေးတစ်စောင်း ဘရိတ်တူမူ | 1 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see audit |
| cherry-004 | Modern / Internet ထိပ်တူ၊ ပိတ်တူမူ | 1 | No | — | Present | Present | Present | Editorial/table introduction; see audit; Mapped branch inspected; see audit |
| cherry-005 | Modern / Internet ဘရိတ်တူမူ | 1 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see audit |
| cherry-006 | အလယ်သတ်ကွင်း အဓိပ္ပာယ် | 1 | No | — | Not mapped | Not mapped | Not mapped | Text found in original section; No mapped component; descriptive |
| cherry-007 | အလယ်အထက်/အောက် ဘရိတ်တူလက္ခဏာ | 1 | No | — | Not mapped | Not mapped | Not mapped | Text found in original section; No mapped component; descriptive |
| cherry-008 | ဂဏန်း 0–9 အလိုက် ဇယား | 2 | Yes | 10×6 | Present | Not mapped | Not mapped | Editorial/table introduction; see audit; Mapped branch inspected; see sections 2–4 audit |
| cherry-009 | ပါဝါထဲမှ (16 - 94 - 83) ကျခဲ့ပါက | 3 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-010 | ပါဝါထဲမှ (50 - 27) ကျခဲ့ပါက | 3 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-011 | ညီအစ်ကိုထဲမှ (12 - 65 - 32) ကျခဲ့ပါက | 3 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-012 | ညီအစ်ကိုထဲမှ (34 - 45 - 67 - 78 - 89) ကျခဲ့ပါက | 3 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-013 | နက္ခတ်ထဲမှ (35 - 81) ကျခဲ့ပါက | 3 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-014 | အပူးအလိုက် | 3 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-015 | ညီအစ်ကိုအလိုက် | 3 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-016 | နက္ခတ်အလိုက် | 3 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-017 | ၉ ဘရိတ် နှင့် ၇ ဘရိတ် အလိုက် | 3 | Yes | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-018 | နောက်ဆက်တွဲ အလိုက်ဂဏန်းများ | 3 | No | — | Not mapped | Not mapped | Not mapped | Text found in original section; No canonical component mapping; see sections 2–4 audit |
| cherry-019 | ၆ ကွက် ဆတိုးအုပ်စုမူ | 3 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-020 | အပတ်စဉ် အထွက်အများဆုံး ဂဏန်းများ | 3 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-021 | အပူး 00–99 အပြီးခွေနှင့် မွေးဂဏန်းဇယား | 4 | No | 10×3 | Two projections | Not mapped | Present | Editorial/table introduction; see audit; Mapped branch inspected; see sections 2–4 audit |
| cherry-022 | ခဲထွက်ရက် အလယ်ရက်နေ့တွင် အပူးဆင်းခဲ့လျှင် | 4 | No | — | Not mapped | Not mapped | Not mapped | Text found in original section; No canonical component mapping; see sections 2–4 audit |
| cherry-023 | အလယ်အပူးမူ (44 အပူးမူ) | 4 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 2–4 audit |
| cherry-024 | တနင်္လာနေ့ 1 နှစ်လုံး/သုံးလုံး မူ | 5 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-025 | တနင်္လာနေ့တွင် (9) လာပါက | 5 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-026 | တနင်္လာနေ့တွင် (3) လာပါက | 5 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-027 | တနင်္လာနေ့တွင် (5) လာပါက | 5 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-028 | တနင်္လာမနက် ဘရိတ်အလိုက်ဇယား | 5 | Yes | 10×2 | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-029 | ဗုဒ္ဓဟူးနေ့ ညနေထွက်ဂဏန်း အပူးဖြစ်ခဲ့လျှင် | 5 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-030 | သောကြာနေ့ (မနက် Or ညနေ) ပါဝါထွက်ခဲ့လျှင် | 5 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-031 | ပိတ်ရက်ရှိတဲ့ တစ်ပတ်အတွင်း (ရက်တိုအပတ်) | 5 | No | — | Not mapped | Not mapped | Not mapped | Text found in original section; No canonical component mapping; see sections 5–6 audit |
| cherry-032 | (01) / (01) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-033 | (04) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-034 | (06) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-035 | (07) / (70) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-036 | (09) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-037 | (10) R ထွက်လျှင် | 6 | No | — | Present | Present | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-038 | (12) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-039 | (14) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-040 | (17) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-041 | (23) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-042 | (27) / (27) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-043 | (43) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-044 | (49) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-045 | (54) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-046 | (57) R ထွက်လျှင် | 6 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-047 | (59) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-048 | (64) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-049 | (65) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-050 | (69) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-051 | 78 ထွက်လျှင် — ပါဝါပဒေသာမူ | 6 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-052 | (79) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-053 | (83) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-054 | (84) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-055 | (89) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-056 | (92) ထွက်လျှင် | 6 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-057 | (94) R ထွက်လျှင် | 6 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 5–6 audit |
| cherry-073 | နောက်ပိတ်အလိုက် အသေတွဲဇယား | 8 | No | 10×3 | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-074 | 00 အပူး နှင့် ၅ ဘရိတ်မူ | 8 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-075 | 0 နှင့် 1 သတိထားရန်အတွဲ | 8 | No | — | Not mapped | Not mapped | Not mapped | Text found in original section; No canonical component mapping; see sections 8–10 audit |
| cherry-076 | 80 R ထွက်လျှင် အပြီးခွေမူ | 8 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-077 | 67 R ထွက်လျှင် အပြီးခွေမူ | 8 | No | — | Present | Not mapped | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-078 | 0 ထွက်လျှင် ပတ်သီး/ပိတ်မူ | 8 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-079 | 74 (R) ထွက်လျှင် ပတ်သီး/ပိတ်မူ | 8 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-080 | 48 (R) ထွက်ပြီး ပတ်သီး/ပိတ်မူ | 8 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-081 | 71 (R) ထွက်ပြီး ပတ်သီး/ပိတ်မူ | 8 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-082 | 15 (R) ထွက်ပြီး ပတ်သီး/ပိတ်မူ | 8 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-083 | 88 ပူးထွက်ပြီး ပတ်သီး/ပိတ်မူ | 8 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-084 | 13 (R) ထွက်လျှင် ပတ်သီး/ပိတ်မူ | 8 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-085 | ညနေပိုင်း 4 ထိပ်မူ | 8 | No | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-086 | တနင်္လာမနက် 7 ထိပ်မူ | 8 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-087 | ကြာသပတေး/သောကြာ ထိပ်ပေါင်း ပါဝါတွဲမူ | 8 | No | — | Present | Not mapped | Not mapped | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-088 | တနင်္လာ–သောကြာ ပါဝါမူ | 9 | Yes | — | Not mapped | Not mapped | Not mapped | Text found in original section; No canonical component mapping; see sections 8–10 audit |
| cherry-089 | WaiLin 2D နေ့စဉ် တစ်လုံးပိုင်မူ | 9 | Yes | — | Present | Present | Present | Text found in original section; Mapped branch inspected; see sections 8–10 audit |
| cherry-090 | ဂဏန်း 1–5 တွဲဖက်ပတ်သီးမူ | 9 | No | 5×2 | Not mapped | Not mapped | Not mapped | Editorial/table introduction; see audit; No canonical component mapping; see sections 8–10 audit |
| new-mob-double | လူမိုက်ကြီးအပူး | 10 | No | — | Present | Not mapped | Present | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-mob-wheel | လူမိုက်အခွေ | 10 | No | — | Present | Not mapped | Not mapped | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-bk-50 | 5/0 ဘရိတ်ကြီးမူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-special-9072 | အလယ်နက္ခတ်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-special-3103 | အလယ်သီးအိုက်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-born-75 | 75 ပြန်ထွက်မူ | 10 | No | — | Present | Not mapped | Present | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-bk-0chain | 0 လက်နှင့် အလယ်ပူးဘရိတ်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-double-chain | အပူးထွက်ပြီး ပေါင်းခြင်းကပ်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-bk-evening7 | ညနေ 7 ပိတ်မူ | 10 | No | — | Present | Not mapped | Not mapped | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-bk-six | 6 ဘရိတ်အခွေမူ | 10 | No | — | Present | Present | Present | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-session-match | ည/မနက် ဘရိတ်တူနှင့် အလယ်ကွက်တူမူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-day-mon | တနင်္လာနေ့ဆက်စပ်မူ | 10 | No | — | Present | Not mapped | Not mapped | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-day-tue | အင်္ဂါနေ့ဆက်စပ်မူ | 10 | No | — | Present | Not mapped | Not mapped | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-day-wed | ဗုဒ္ဓဟူးနေ့ဆက်စပ်မူ | 10 | No | — | Present | Not mapped | Not mapped | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-day-thufri | ကြာသပတေး/သောကြာ ဆက်စပ်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-day-fri | သောကြာနေ့ဆက်စပ်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-bk-19r | 19R နောက် 1 ဘရိတ်မူ | 10 | No | — | Present | Not mapped | Present | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-born-50 | 50 နောက် 3/8 ထိပ်မူ | 10 | No | — | Present | Present | Present | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |
| new-groups-j | မြန်မာပါဝါ J မှ နက္ခတ်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-born-return1 | ပြန်ကျလက်နှင့် 1 ပိတ်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-special-967197 | 96R၊ 71R၊ 97R ဆက်စပ်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-special-khant | 2D Ko Khant ဆက်စပ်မူ | 10 | No | — | Not mapped | Not mapped | Not mapped | Added text; image provenance pending; No canonical component mapping; see sections 8–10 audit |
| new-groups-weekly | အပတ်စဉ်မပျောက်တတ်သည့် မူများ | 10 | No | — | Present | Not mapped | Not mapped | Added text; image provenance pending; Mapped branch inspected; see sections 8–10 audit |

## Next audit boundary
Review original-source wording and actual engine implementation, applicable time scope, evidence units/version, exact unsupported/partial behavior and fixture coverage separately. Do not infer equivalence by names or generate missing examples. Historical outcomes are descriptive, not guaranteed predictions. No app code changed.
