# Cherry 3D button consistency — master plan (2026-12-11)

Baseline: successful Build 2190, 6a3d069296820481753b8ebfccaca92826bc4b39. New isolated UI demo branch: fix/cherry-3d-buttons-from-2190-20261211. Never merge automatically. Preserve main, stable release, and Build 2176 backup.

## Approved visual target
Use the profile Save ruby gradient as the reference. Primary actions ruby 3D; secondary/cancel pearl pink 3D with matching elevation, shape, typography and press response. Main action target 54dp height, 27dp radius; compact/dialog actions scale appropriately with minimum accessible touch targets. Avoid conspicuous white outlines. Selection chips use a compact related design with unmistakable selected state. Disabled and saving states remain readable and noninteractive. Respect reduced-motion settings, use one haptic per actual click, not on canceled touches. Clip press indications to the actual rounded shape. Do not force text links, icon actions, tabs, numeric cells or cards into large buttons.

## Delivery mode (user-approved 2026-12-11)
No intermediate demo APKs or per-section CI builds. Implement all approved UI-only batches on one isolated final-candidate branch, then run one combined Debug + signed Release CI build and regression suite. Provide both final APKs together only after all gates pass. Do not promote to main until the combined result is accepted.

## Ordered scope
1. Common action surface and shared wrappers; profile Save/Cancel and entry Confirm. Preserve callbacks, enabled/saving states, layout weights, keyboard and FAB clearance.
2. Selection screens, ledger entry and review dialogs. Preserve date/session selection, validation, save/delete and navigation.
3. Statements, commissions and voucher controls only; no JPEG rendering or money calculations.
4. Result hub card press artifact, holiday button and settings/backup actions. Preserve result and closure behavior.
5. Analysis and Better Data standalone action controls only; exclude Research workspace, accepted frames, indicators and formula/data logic.
6. Audit any remaining user-visible controls; review Home and Import UI without changing approved layout, permissions, capture or merge behavior. No privilege changes.

## Gates
Each batch must compile, run debug unit tests and lint, and produce a demo APK only for review. Check source diff for accidental changes to data, schema, calculations, navigation, permissions, signing, or approved features. Do not deploy or promote release until device visual and functional review and a separate release readiness review. Test disabled/loading, haptics, long Burmese and English labels, keyboard, narrow screens, confirm/cancel hierarchy, square-ripple reproduction, and accessibility. Keep database/backup compatibility work separate. Record failures and incomplete scope honestly.

## Audit evidence
FinalPremiumSelectionButton uses a .85 alpha white stroke, causing holiday button rim; PremiumSelectionButton and CherryManagementPrimaryButton use flat PrimaryDeep fill; CherryProfileFormUi uses separate flat Cancel and glossy Save; BetEntryConfirmButton duplicates Save styling. ResultViewCard layers clickable ElevatedCard over a clipped custom glass surface; exact pressed artifact requires device verification. Default Material dialogs and selection controls remain across reports/settings/analysis.

No application logic or data changes authorized by this plan.

## Batch 1 regression follow-up
Build 2191: 1375 tests, 2 failed. Both failing assertions expected the ruby gradient / old shadow to be inline in the caller, which now delegates to Cherry3DActionButton. Verified the entire BettingScreen block and all BetEntryControls code before BetEntryConfirmButton match baseline 2190 byte-for-byte. Retain all existing scope, preview, validation, callback, photo, keyboard and FAB assertions. Update only the obsolete presentation assertions to follow the shared surface, and add explicit delegation, height, loading, single-gradient, secondary style, transparent-container and enabled guards. No production code change in this follow-up. Re-run CI; device validation remains open.

## Combined candidate verification
All accumulated 3D UI changes are checked on the isolated candidate branch. Run debug and release compilation, unit tests and lint together. Artifact publication and release signing are withheld pending separate release readiness and consent-flow review; no intermediate demo distribution. Device visual review and actual update/restore remain unverified. Keep stable branches unchanged.

## Combined build 2193 regression follow-up
Debug unit tests compiled and ran: 1375 total, 2 source-contract failures. The limit-removal trigger changed from TextButton to Cherry3DCompactSecondaryButton; the three gallery-export early-return labels changed from return@Button to return@Cherry3DActionButton. Compared with stable 2190: the limit trigger and gallery permission/duplicate-export guards retain their original callbacks and logic after normalizing component names. Update only the two stale assertions; add explicit confirm/cancel, enabled and permission-order checks. No production source change. Release verification was skipped by CI after debug failure. Re-run combined verification; no signing or publication in this gate.

## Update readiness after successful combined build 2194
Build 2194 passed both variants' unit tests, lint and assembly. Set the Android versionCode from GITHUB_RUN_NUMBER, with an explicit CHERRY_VERSION_CODE override (for a local release builder, choose a value higher than the last distributed APK; local development default remains 1). Keep application IDs, version name, signing configuration, database schemas, and all runtime source unchanged. Re-run combined verification for the metadata change. The currently distributed signed 2190 has versionCode 1. APK publication and signing remain gated: the inherited import implementation uses privileged secure-settings writes to re-enable Accessibility, so normal Android Settings-based user consent must be reviewed before distribution. Do not modify that approved workflow silently; no main promotion. Device upgrade and backup/restore checks remain open.


## Release APK test gate (candidate from #2195)
Before producing a signed release APK, remove the duplicate haptic wrapper in the two Commission Review date-navigation icon actions; Cherry3DIconButton already owns finalPremiumFeedback. Add a contract assertion for one haptic owner. Assert Weekly Result close uses FinalPremiumSelectionButton and the shared primary button rim is cherry pink/red rather than white. The dedicated release branch is release/cherry-final-candidate-from-2195-20261211. It must fail if the four personal signing secrets are absent, verify APK signature with apksigner, compare SHA-256 signer certificate against the installed #2190 release certificate (56B42A9D55455CCC2A37E5CED3C29234AD6BD6366CCE726415A8D5DEA81A72B7), verify release package com.myanmar.ledger2d, non-debuggable release, increasing CI versionCode, WRITE_SECURE_SETTINGS permission, and the parallel debug package/version. Upload both APKs only after this gate. Do not promote to main or replace the stable release branch. Device UI, import, update and backup/restore tests remain required before final approval.
