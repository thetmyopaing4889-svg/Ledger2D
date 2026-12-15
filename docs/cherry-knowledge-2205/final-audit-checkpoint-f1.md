# D1 final audit — checkpoint F1: source tree, resource provenance and remaining acceptance gates

Date: 2026-12-15. Immutable Build 2205 4d17d85097f3f14f0f2f368e1b1e9076797b3255; audited documentation head 56ba6d83253249a5eba4221550e99496770e225f. Governing Master Plan §10. Offline documentation verification, not runtime retrieval manifest approval. No actual device data, provider call, build, test run, code or permission changes.

## Independent structural checks

- Both recursive Git trees returned non-truncated: 712 baseline blobs and 858 audited-head blobs. Compared all blob paths/SHAs: no differences outside docs/, experiments/, tools/ and .github/. This is source-tree protection evidence, not a signed APK/device regression result.
- Parsed both Kotlin/Java inventory files and independently joined against the baseline tree: 512 inventory rows, 512 unique paths, 512 actual app/src Kotlin/Java blobs. Zero missing paths, zero incorrect blob SHAs. Prior relevant-excerpt status is not full body/test execution.
- Retrieved all 51 Markdown files in this corpus at the audited head (12+12+12+12+3). Checked Markdown inline link path targets: 754 immutable baseline blob links and 132 relative repository links, including parent-directory paths. Zero missing file targets. 85 anchors encountered; line ranges/heading anchor validity and claim-level source semantics were not exhaustively verified. Counts refer to link occurrences, not unique sources. This checkpoint adds a new report after that snapshot.

## Resource and configuration review

37 baseline paths selected under app/src variant res/assets/manifests plus app/schemas, app/build.gradle.kts and app/proguard-rules.pro. This is the defined resource/config scope, not the entire build/dependency tree. Includes 22 res, 8 assets, 3 manifests, 2 schema files, 2 build/proguard files. Binary assets are metadata-only, not rendered or inspected. Prior rule assets were audited separately; history seed parsed only for structure and row count. Source inventory is not a model-facing allowlist.

| Baseline path | Blob SHA | Inspection level |
|---|---|---|
| `app/build.gradle.kts` | `2f754de998630587aa0d9acc1c25eea92e5caadf` | Selected text excerpt |
| `app/proguard-rules.pro` | `aa15114459b56853f06b4b35d8f0b5deada48cd2` | Text/structure reviewed |
| `app/schemas/com.myanmar.ledger2d.core.database.LedgerDatabase/1.json` | `bc787a3dc190d5dfa017f7a250c48edf92377113` | Text/structure reviewed |
| `app/schemas/com.myanmar.ledger2d.core.database.LedgerDatabase/5.json` | `031a5f644713f725f10630db3b1ed5b6acad521d` | Text/structure reviewed |
| `app/src/debug/AndroidManifest.xml` | `81d14823f12cf600f52c1d981af4ef267d00ee4c` | Text/structure reviewed |
| `app/src/debug/res/values/direct_capture_strings.xml` | `e07a9d68f81ac5d0d91ed73dfe6e54aefcf1b155` | Text/structure reviewed |
| `app/src/debug/res/xml/direct_capture_service.xml` | `3e7d22cf436f8d73cafcbb982b15969ce17f9045` | Text/structure reviewed |
| `app/src/main/AndroidManifest.xml` | `178dc20116a7ded7807cb1608d2271bec0165def` | Text/structure reviewed |
| `app/src/main/assets/font-licenses/OFL-NotoSansMyanmar.txt` | `c94c47416f38b8ddec9f3fbc9e0241998d7823dc` | Selected text excerpt |
| `app/src/main/assets/history_seed.json` | `aa1303eaea64633e6f6e786b78ad9dba2d09a1bf` | Parsed shape/count only |
| `app/src/main/assets/two_d_rules_reader.json` | `49c681848f9f1bc8caf277c7b2d7416379c69986` | Prior reader audit; tree verified |
| `app/src/main/assets/two_d_rules_source.txt` | `cb0ff6e63b666acebfa185aed15132507d9ec185` | Prior reader audit; tree verified |
| `app/src/main/assets/voucher/background.webp` | `cf28bc65f01b76d76a09561f4808b542f236b6af` | Binary path/blob only |
| `app/src/main/assets/voucher/footer.webp` | `3b673b39760fe1daa803d299159701b82b2a1f8d` | Binary path/blob only |
| `app/src/main/assets/voucher/header.webp` | `a85bd0c86e04b1b623936f6cfc76d54d58dee1f3` | Binary path/blob only |
| `app/src/main/assets/voucher/watermark.png` | `550c4cae393157474f75de2172d6d849346cc9c9` | Binary path/blob only |
| `app/src/main/res/drawable-nodpi/cherry_header_art.png` | `9e61ae56387490b261fcb6b1b7a850d1ca572d81` | Binary path/blob only |
| `app/src/main/res/drawable-nodpi/ledger_app_icon.png` | `d3be562dffdf3f754e5840db15e1aa26089da2f5` | Binary path/blob only |
| `app/src/main/res/drawable-nodpi/welcome_premium_poster.png` | `cca18b6bd3534e910b20b152e02a8829bd2cd58a` | Binary path/blob only |
| `app/src/main/res/drawable/bg_live_wave.jpg` | `8b5aefbdca82b3a6ee48894613eb3be7665c19e8` | Binary path/blob only |
| `app/src/main/res/drawable/btn_cherry_orb.jpg` | `1ba8395c892d0dbe634d6bd1f9d174e96bff5fec` | Binary path/blob only |
| `app/src/main/res/drawable/ic_cherry_mark.xml` | `f6099e94b6a4c5401372eb42849b24eb1f291d00` | Text/structure reviewed |
| `app/src/main/res/drawable/ic_launcher_background.xml` | `2f72b2a651cae914a0442c5a669d9df9993c6cea` | Text/structure reviewed |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | `6718432a79e30eaab6f2f82fc74cafba98596630` | Text/structure reviewed |
| `app/src/main/res/drawable/ic_launcher_monochrome.xml` | `3b419610846fdae18ee6866d9785fb5c860a57b5` | Text/structure reviewed |
| `app/src/main/res/font/noto_sans_myanmar_ui_bold.ttf` | `3dffe917cd046a5185a34102eb86a44abf92b587` | Binary path/blob only |
| `app/src/main/res/font/noto_sans_myanmar_ui_medium.ttf` | `4dfd83277edb11c81f7e6341414f27f64ef97424` | Binary path/blob only |
| `app/src/main/res/font/noto_sans_myanmar_ui_regular.ttf` | `2ee0e8614658c9e926cc6cb2df23ea2b1abecb3a` | Binary path/blob only |
| `app/src/main/res/font/noto_sans_myanmar_ui_semi_bold.ttf` | `f6409cf03c777e9170fa2a6748a49d2df69dacd4` | Binary path/blob only |
| `app/src/main/res/font/noto_sans_myanmar_variable.ttf` | `a7af8e405d24076f2930c0840523110b3236560b` | Binary path/blob only |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | `aec3bc6d20c333d94ff78175b4fb0c04a4cf7b21` | Text/structure reviewed |
| `app/src/main/res/values/strings.xml` | `ba122b5ef3834b0f0ec0907209b8d83669263c85` | Text/structure reviewed |
| `app/src/main/res/values/themes.xml` | `635c331f1ea471b980120e591af4603a815bcd75` | Text/structure reviewed |
| `app/src/main/res/xml/data_extraction_rules.xml` | `83f1a35b79ff266ffce8aaeb00683fdc076d7bdd` | Text/structure reviewed |
| `app/src/release/AndroidManifest.xml` | `03cf1dcea94fe21f5b6dbbe4fd07da9c54cfc1da` | Text/structure reviewed |
| `app/src/release/res/values/direct_capture_strings.xml` | `b1afab32be9168393c235b9189399a10ab16367b` | Text/structure reviewed |
| `app/src/release/res/xml/direct_capture_service.xml` | `24f9bd0ed601c38559eefe406043828424050079` | Text/structure reviewed |

- Main manifest: INTERNET, legacy storage through API 28, launcher activity, LedgerApplication, platform backup disabled, database excluded in extraction rules. Debug and release manifest/resource overlays preserve existing explicit local capture setup/service declarations; release package visibility and accessibility XML restrict source package list to Viber/Messenger, debug declarations contain broader package list. Debug description mentions Viber alone while debug XML includes other packages; this is a description/config discrepancy, not proof of actual supported runtime source or permission grant. Release description names both. No AI use of these privileges and no manifest edits. Merged manifest, actual granted permissions and APK verification remain separate.
- Gradle excerpt: namespace/base package com.myanmar.ledger2d, debug suffix .messengerevidence, compile/target 35/min 26, release includes shared cherrydirectcapture directory and corresponding testRelease sources, not all debug code. Existing optional personal release signing and version policy unchanged. No signing material accessed. No build performed.
- Schema files committed at baseline are v1 (9 entity tables) and v5 (13), not a complete 1–14 exported schema history. Current Room v14 is established by source in earlier checkpoint; do not claim all-version schema fixture parity. No migration was executed here.
- history_seed.json parses as array of 959 objects; date, AM/PM result and SET/value, Modern/Internet reference fields. Count is not complete confirmed draw count or authenticity verification. Runtime source/authority and missing data policies remain in earlier LIVE/History chapters. No new analysis or forecasts.
- Text resource app name Cherry 2D Ledger; launcher adaptive icon references ledger_app_icon bitmap rather than assuming vector foreground is active. Theme, cherry artwork, voucher files and font license metadata do not prove rendered UI or actual font usage; no image or font bytes downloaded. Proguard file contains annotation attribute rule; not an APK obfuscation audit.

## Explicit acceptance blockers — consolidate, do not waive

| Item | Status / next evidence |
|---|---|
| Source references | File paths and all 512 source blobs independently matched; remaining line/heading anchors and full claim/body/call-site verification are not certified. |
| UI and resources | Text/config reviewed at recorded levels, binary assets and merged/packaged artifacts not visually verified. Confirm actual alternate Burmese label for MANUAL/အထူး. |
| Financial semantics | C1 recorded vs current ownership and report scopes; Agent Report and Agent Digit Totals stored commission fields not true rebate-adjusted net; settlement invalidation callers remain unresolved. No financial code correction approved. |
| Rules / terminology | 98 first-pass dispositions, 20 unmapped, 23 added source-image provenance open; prior duration/branch/row differences require owner review. No whole-rule score or future outcome claim. |
| Backup and recovery | Schema-compatible archive only, draft/Gallery distinctions, no new device restore/migration test; future credential exclusion design still required. |
| Four-layer AI | E1 design classification only; no source storage/index choice, executable native tool allowlist, scoped DB/egress or runtime integration. |
| Gate acceptance | D1 owner review/acceptance and cloud C2 residual evidence/temporary access disposition unresolved; D2–D4 separate approved design and implementation required. |

Do not label D1 complete, all tests passed or app/runtime ready. The existing 249/249 historical gateway CI receipt is not a new product test. Next checkpoint should resolve/verifiably narrow remaining source/anchor and owner-decision issues and prepare an explicit acceptance handoff rather than continue adding unbounded duplicate documents. Preserve all approved native behavior.
