# Cherry stable release migration — 2026-12-10
Baseline: build #2176, commit 5d204cbf22c37ec93fc562accac709fa31b57d76, tree 070f0dea526f692ebaab3a0579375ec91804ae75.
Backup: backup/stable-build-2176-20261210. Main and the approved feature branch must not be modified.
Goal: preserve every approved user-facing behavior, including user-initiated Viber/Messenger capture, while making a separately installable, non-debuggable release candidate.
1. Inventory debug/release source sets, manifests, dependencies, feature gates, app identity, backup/restore and signing. Distinguish real features from developer probes and diagnostics.
2. Share only approved user-facing import code/resources across variants; preserve explicit user gestures, Android consent, permissions, target-app scope and recovery guards. Do not ship developer-only probes, expand capture scope or bypass Android restrictions. If a behavior cannot safely work in release, record the blocker rather than silently removing it.
3. Keep original debug behavior, source assets, database, live, research, analysis and engine unchanged. Test baseline parity; changes restricted to release integration.
4. CI on this new branch: debug regression tests, release tests and lint, release APK, package/manifest checks and parity tests. No public keys or passwords in git, build logs or artifacts. Release signing requires a durable user-controlled key; absent secure credentials, produce unsigned candidate only.
5. Physical phone acceptance: fresh install alongside debug, verify every screen, permission/setup/recovery, capture, parser, result and backup/restore. Test upgrade using identical signing identity. Do not uninstall debug or promote main before explicit user approval.
