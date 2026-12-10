# Build 2160 integrity follow-up
Baseline: 49f9e0876ff5f6bd656e185775e4923c0d90c6c5, CI #2160 passed debug/release, lint and unit tests.
Branch: feature/cherry-messenger-repair-from-43bb5e-20261203. Never modify main. Extends approved 2153 plan.

- Preserve schema v14, committed entries, winner locks, manual closures, existing numeric and reference data, UI layouts, import/parser, Research, Better Data, SET/Luke timing and calculations.
- OFF: write only explicit whole-day external closure, never overwrite existing numeric SET/value metadata; respect numeric results/manual ownership; avoid stale provider-date OFF in background. Display through shared conflict-aware projection in Home weekly, Manual result and Live Calendar without mutating operational rows. Historical OFF backfill must not create numeric winners. Preserve existing layout and manual result form.
- Restore: pending recovery rolls back without clearing the existing Quick Entry journal. Mark successful restore durably before draft cleanup; startup can finish committed cleanup without rolling back. Preserve existing backup format and data. Add targeted restore and OFF regressions.
- Verify changed paths against baseline, full CI, and disclose untested physical-device behavior. Do not claim completed until CI and relevant device checks are verified.
