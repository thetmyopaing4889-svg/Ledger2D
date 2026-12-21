# Cherry AI and Build 2205

## What will an owner install?

After acceptance, the intended upgrade is a newer build of the full Ledger2D app. The integration branch already descends from Build 2205. It contains the original workflows, the Cherry AI code and a separate preview entry point. An APK is a build output. Combining two installed APKs is unnecessary.

| Build | Android application ID | Purpose |
| --- | --- | --- |
| 2205 release | `com.myanmar.ledger2d` | Original personal installation and ledger |
| 2205 debug | `com.myanmar.ledger2d.messengerevidence` | Separate test installation |
| Cherry preview | `com.myanmar.ledger2d.cherryailite` | Isolated full-app tests with AI enabled |
| Future accepted release | `com.myanmar.ledger2d` | In-place upgrade, subject to verification below |

The preview has independent app-private storage. It cannot silently read or replace the original database. Test the preview with synthetic data. Do not uninstall an existing build to resolve a certificate mismatch.

## Verified evidence · 2026-12-21

- [Build 2205](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/48998151373) used commit `4d17d85097f3f14f0f2f368e1b1e9076797b3255`. GitHub identified it as the merge base of [the first UI candidate](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/25e3e2d95ba471e52abdfcbea76d206da83b636c). The comparison listed only 300 changed paths. A separate comparison of both complete recursive file trees at 2205 and `fea2784cfe945edc5ecf2d3211c25474f296cf5b` found 93 changed paths under app, including 72 additions and no deletions. Of 69 paths in the main source set, 55 are new Cherry AI files.
- The app manifests, resources, release-specific source set and LedgerDatabase definition match 2205. The DAO and rebate queries, audit receipt lookups, direct entry writer and reviewed export paths changed. Validate the behavior on a disposable upgrade fixture. Matching schema files alone do not establish data preservation.
- The original release artifact ZIP passed the GitHub digest and CRC checks. Its APK SHA-256 is `bca99da9056637d9cdaedbb9cb761563fe011068daf36790a278850cd7892934`. The extracted v2 signer certificate SHA-256 is `56b42a9d55455ccc2a37e5ced3c29234ad6bd6366cce726415a8d5dea81a72b7`, matching the pinned check in the existing Android workflow. This is public certificate metadata. No release key was accessed. The installed APK on the owner's phone has not been inspected.
- In app/build.gradle.kts, release still sets CHERRY_AI_PREVIEW to false. LedgerNav guards both Home access and the route. The preview workflow performs a Worker dry run. Building the APK does not deploy a compatible Gateway.

## Before promoting an accepted build

1. Complete the remaining owner-defined Smart Import design separately, reconcile all intervening changes, and record which candidate the owner actually accepted. Preserve the pinned 2205 source and the tested preview.
2. Use an authorized matching Dev Gateway for consolidated device acceptance with synthetic data. Exercise both providers, Burmese corrections, missing or duplicate identities, unavailable and zero results, owner confirmation, cancellation, restarts, JPEG permission denial, partial export and receipt recovery. Verify quota observations separately from usage.
3. Make a reviewed production change separating feature availability from temporary preview diagnostics. Remove preview-only troubleshooting UI after acceptance. Keep the existing release application ID, approved provider policy, native confirmation and original data protections.
4. On a disposable test installation, verify the original package, version and certificate, prepare representative ledger data and a restorable backup, then test an in-place signed update. Use the same personal release signer and a version code greater than the installed version and 2205. Compare IDs, entries, rates, unsettled draws, commissions, saved winners, photos, backup restoration and generated reports before and after. Stop on any mismatch.
5. Record the tested APK digest, signer, accepted changes and recovery procedure before the owner authorizes distribution. Do not copy a preview data directory, reset signing, clear data or rely on a downgrade as recovery.
