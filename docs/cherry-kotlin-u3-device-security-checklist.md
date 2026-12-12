# U3 — Security and physical-device rehearsal checklist

## Scope and safety
- Non-AI Kotlin 2.3.21 / AGP 8.13.2 candidate based on the protected 2204 baseline.
- The app has not yet been put into real use; use synthetic test records only.
- Never uninstall the existing Cherry app, clear its data, downgrade it, or overwrite its package during QA.
- Do not paste a pairing code, keystore password, or private key into chat, logs, screenshots, or repository files.
- U3 is not accepted by CI alone. Both phones and owner review are required.

## Static security findings reviewed
- SmartSetupService and SmartSetupReply are in the isolated `:setup` process and are non-exported in both debug and release manifests.
- CaptureService is exported only as required for Android AccessibilityService and is protected by BIND_ACCESSIBILITY_SERVICE.
- WRITE_SECURE_SETTINGS is absent from the main manifest and declared only in debug/release variants; it is a protected permission, not a normal runtime permission.
- Smart Setup requires an explicit foreground confirmation and uses a private notification RemoteInput.
- Pair/connect are hard-coded to 127.0.0.1. Six-digit code and optional numeric ports are strictly validated.
- Shell command is fixed to grant WRITE_SECURE_SETTINGS to the current allow-listed Cherry package; no general-purpose shell input exists.
- A 2048-bit ephemeral RSA key/certificate is generated in the setup process. Setup status storage accepts only uppercase stage identifiers; raw code, ports and shell output are not persisted.
- Success is based on checking Android's actual WRITE_SECURE_SETTINGS state, not pairing or shell output alone.
- Residual risk: libadb-android 3.1.1 has an all-accepting X509TrustManager. The pairing PAKE uses TLS exporter material, but the subsequent ADB TLS connection does not pin the server certificate. Loopback-only use and the fixed command narrow exposure but do not remove all local-process spoofing/DoS risk. Do not suppress this warning or patch the dependency without a separate tested design.

## Device A — Redmi Note 14 Pro+
1. Install only the specifically identified QA build after confirming its package name and signing compatibility. If Android reports a signature conflict, stop; do not uninstall the existing app.
2. Verify first launch, Burmese font/layout, navigation, Home, Ledger, Voucher, Analysis, Better Data and Research.
3. Verify Smart Setup consent dialog; cancel path; wrong pairing code; timeout; successful pairing; actual permission status; restart app; confirm permission remains accurate.
4. After success, turn Wireless Debugging off and Forget the Cherry pairing entry. Confirm the granted Android permission is still reported correctly and capture does not silently re-enable itself.
5. Verify Accessibility Settings fallback and explicit permission recovery. Confirm unrelated enabled accessibility services remain unchanged.
6. Start capture from Viber: one movable cherry overlay, tap captures, Stop returns to Review, chat grouping and duplicate rules remain correct.
7. Repeat with Messenger. Confirm different chats are never merged and same-chat overlap is deduplicated.
8. Screen off during capture: session must disarm. Relaunch app/recent-task clear: no stale overlay or phantom active session.
9. Verify parser examples, Preview/Confirm/Save, backup/restore with synthetic records, off-day/result display, weekly summary and rule success marks.
10. Observe cold launch, navigation, capture, parser and formula search for crashes, ANRs, memory pressure, heat and battery drain.

## Device B — Redmi Note 17 Pro
Repeat all Device A checks. Pay special attention to RAM pressure, background process reclaim, overlay persistence, notification permission, HyperOS Wireless Debugging and USB debugging (Security settings) requirements.

## Signed update rehearsal — separate gate
- Do not use the unsigned release APK from U1/U2.
- Build from an explicitly named release candidate branch using the existing personal release signing workflow.
- Verify package `com.myanmar.ledger2d`, increasing versionCode, non-debuggable release, and the already-approved certificate SHA-256 before install.
- Only install as an in-place update when package and certificate both match. Never uninstall or clear data to make installation pass.
- Keep debug QA package separate from the production release package.

## Acceptance record
For each phone record: device/OS build, APK SHA-256, package/versionCode, signing certificate (public fingerprint only), test step, pass/fail, screenshot/log with secrets redacted, and any issue.
Acceptance requires all critical flows to pass on both phones, no crash/ANR, no false permission-success state, no unrelated accessibility setting change, no unexpected network destination, and owner approval. Any untested item remains open; do not mark U3 complete from CI.
