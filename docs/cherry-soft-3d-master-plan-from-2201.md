# Cherry Soft 3D compact UI — master plan
Baseline: Build 2201 success, d12bc7258804b1412fe0b2f317037c272931b667. Isolated branch release/cherry-soft-3d-from-2201-20261211; no main merge or overwrite of baseline. User confirmed Import and permissions on signed 2201.
## Scope
- Remove conspicuous white outlines and near-white highlight bands from action buttons, including custom scope reselect and Input Box numeric tabs. Preserve semantic colors, gradients, gentle depth, haptics and press motion; distinguish disabled/selected states.
- Main action visual height around 46–48dp; compact/dialog 34–38dp, small action 30–34dp where space permits; icon visual 32–36dp. Target 48dp touch area where feasible, retain flexible measurement for Myanmar labels and font scaling. Preserve existing long labels and layout weights.
- Audit profile forms, quick entry, ledger, vouchers, statements, reports, commission, settings, weekly result, Live, Analysis and Better Data. Keep approved cards, decorative artwork and category layouts unless a control specifically needs correction. Research workspace is read-only/excluded. Import Java UI and capture/permission flows are protected, including the existing cherry orb.
- Do not modify database, parser, business calculations, result/live logic, backup, permissions, app IDs, signing key, or callbacks. Do not change global theme typography.
## Verification
- Review diff against pinned baseline; source-contract tests should preserve behavioral assertions, update only obsolete visual expectations and add presentation regression assertions.
- One combined CI run: debug and release tests, lint, APK assembly, exact existing signing fingerprint, package/version and permission identity gates, both artifacts. Extend CI branch selection and existing identity gate to this exact branch, without changing signing or permissions.
- Real device checks still required for white rims, press state, disabled, Burmese labels, font scaling, narrow display, dialog layout, numeric tab status, upgrade retaining data, Import and permission regression. No main promotion or claim of device verification before user test.
