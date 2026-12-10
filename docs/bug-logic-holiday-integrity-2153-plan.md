# Bug / Logic Integrity Plan — Build #2153

**Status:** Approved scope; plan committed before source edits.  
**Baseline build:** #2153  
**GitHub Actions run:** 48465948054 — Android CI success (unit tests/lint/debug APK/release verification/debug + release APK uploads all succeeded).  
**Baseline commit:** `9cf89145ed9ce50653aeaae2d082c0673bf67585`  
**Working branch:** `feature/cherry-messenger-repair-from-43bb5e-20261203`  
**Default/main branch:** Do not use or modify.

## 1. Highest-priority invariant

Previously completed and approved features, stored data, and established behavior must not be broken or lost. Every change is narrow, additive where possible, covered by regression tests, and reviewed against this exact baseline. If a proposed change risks existing data or behavior, stop and resolve the risk before implementation.

Before source edits:
- Preserve the Build #2153 baseline and create this plan commit on the working branch.
- Verify the branch head still equals the baseline commit.
- Keep schema and backup compatibility unless a separately proven requirement makes a migration unavoidable.
- Never reset, overwrite, or delete existing user records to make a test pass.

## 2. Approved bug / logic scope

Implement only items 01–06 and 09 below.

1. **Manual Result form flow.** Fix the re-entry/edit form state so the “ပြန်ထည့်ရန်” and edit actions reliably return to the result-entry form from the view route. Preserve existing result records and manual-lock ownership.
2. **Date Picker day offset.** Use one consistent UTC-millis ↔ LocalDate conversion for Compose DatePicker state in both the common date input and bet-entry date selector. Do not change weekday/session rules beyond correcting the selected calendar date.
3. **Agent historical ownership.** Historical report rows must follow the saved `bet_entries.agentId` and `customerId` for the selected draw, not the customer's current agent assignment. A transferred customer must not move old bets into the new agent's historical report or disappear from the old agent's report.
4. **Closed-day display consistency.** Home weekly, Manual result history, and LIVE Calendar must distinguish an explicitly confirmed OFF day from a pending `--` result and from a numeric result. Preserve user-owned manual closed days and all existing winners/locks.
5. **Holiday / Manual Result behavior.** Luke-confirmed OFF is a separate holiday state, not a 2D digit. Persist the external OFF marker idempotently in the existing `history_results` archive using the established `off/off` representation; surface it in the Manual result view and the relevant calendars. Do not put the string OFF into `winning_numbers.digit`, do not auto-write Luke OFF into user-owned `closed_days`, and do not treat OFF as a winner or as a zero payout. Keep manual overrides and valid numeric winners authoritative. A later corrected official result may replace an external OFF archive marker through the existing missing-only recovery rules.
   - Reuse the existing Room v14 schema and existing `history_results` table; no new table or schema migration is planned.
   - Reuse History Update / Backfill so explicit historical `off/off` rows remain recoverable and repeated updates are idempotent.
   - Numeric manual result entry remains blocked for a user-owned `closed_days` date; an external Luke OFF hint remains provisional and must not block a valid manual correction.
6. **Backup / Restore draft isolation.** Identify transient, uncommitted drafts that can survive a restore (including the non-backed-up direct-entry journal and draft preferences). Clear or re-scope only transient drafts after a successful restore; preserve committed Room rows, manual results, locks, preferences that are genuine settings, and profile photos. Keep the existing restore transaction, recovery journal, and rollback semantics intact.
9. **Report read consistency.** Read each multi-query report as one consistent Room snapshot (transaction or equivalent single-snapshot query strategy). Preserve existing calculations, saved commission/payout semantics, historical IDs, report layout, and ordering.

## 3. Explicitly excluded items

- **07 — Double-tap Save:** test the current guard/unique-key behavior first. Do not change it unless a reproducible failure is demonstrated and separately approved.
- **08 — Submission Cutoff / Back-entry:** existing intentional behavior; do not change.
- **10 — Agent / Customer input-box switching:** intentional behavior; do not change.
- Do not redesign Premium UI, Home frame/layout, Research, Better Data, Cherry formula engines, parsing/import, commission/payout calculations, SET/Luke polling cadence, LIVE schedule, or unrelated navigation.
- Do not modify `main`.

## 4. Holiday data ownership and display contract

There are two different concepts and they must remain separate:
- `closed_days` is the user's manually managed, user-owned betting closure.
- Luke's confirmed external market closure is an external observation stored in `history_results` as `morning2d="off"` and `evening2d="off"`.

The external marker is not a numeric winner, not a manual winner lock, and not a user-owned closed-day row. Only show it as OFF when there is no contradictory saved daily result, manual winner/lock, or other trusted evidence for that date. Pending/missing source data remains `--`. The existing LIVE collector, held-feed behavior, Luke/SET handover, and current-day winner Auto Save rules must remain unchanged except for the narrow OFF persistence/display adapter.

## 5. Implementation order

1. Commit this plan before source edits.
2. Add focused tests for the Manual Result form route state and UTC DatePicker conversion.
3. Fix the historical agent/customer ownership queries and test a customer transferred between agents while retaining old entries.
4. Add the OFF archive persistence adapter and read-only display projection. Verify idempotence, conflict protection, history backfill, manual override precedence, and no mutation of `closed_days` / `winning_numbers`.
5. Fix restore draft cleanup only after mapping all transient draft stores; test successful restore and rollback/failure paths.
6. Wrap report reads in consistent Room snapshots; test that stakes, saved winners, commission and customer names are read from one snapshot without changing calculations.
7. Run focused tests after each stage, then full unit tests, Android Lint, Debug APK, Release APK verification and upload.
8. Re-audit changed files and untouched boundaries against this plan. Do not claim phone/Gallery/physical restore validation unless actually tested on device.

## 6. Regression invariants

Must remain unchanged:
- Existing database rows and schema v14; existing backup archive compatibility.
- Existing Manual numeric winners and `manual_winner_locks`.
- Existing user-managed `closed_days`.
- Existing bet entries, historical agent ownership, commission/payout snapshots, settlements and reports.
- Existing Luke/SET LIVE collection, polling/session timing, held previous-working-day display, Room result Auto Save and WorkManager behavior.
- Research workspace, Better Data, Cherry engines, Import, and all previously accepted UI structure.

**Definition of done:** all approved bug fixes pass focused and full CI tests; excluded behaviors remain unchanged; existing data is preserved; and no source changes are made on `main`.
