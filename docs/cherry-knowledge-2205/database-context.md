# Database and working-context contracts — Build 2205

Status: D1 review draft, not runtime knowledge or new tool permissions. Immutable baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255. Statements below describe inspected source declarations and selected implementation bodies. Test assertions were read, not executed. No personal database accessed.

## Storage and ownership
Sources: [core/database/LedgerDatabase.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/database/LedgerDatabase.kt), [core/database/Entities.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/database/Entities.kt), [core/database/CustomerCommissionRebate.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/database/CustomerCommissionRebate.kt), [core/database/CustomerRebateExportOperation.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/database/CustomerRebateExportOperation.kt).
Room database ledger2d.db, schema 14, 20 entity types, 17 DAO accessors, explicit migrations 1→14 registered; no destructive fallback in the inspected create() declaration. Do not infer successful migration of every historical database just from registration.

| Table | Role and scope |
|---|---|
| agents | Agent profile, ID, rate, name and private contact details |
| agent_rate_changes | Agent/effective draw key history, unique pair |
| customers | Customer profile belonging to agentId; names not unique |
| customer_commission_rules | customerId/ruleType/drawKey unique; DRAW or FORWARD |
| bet_entries | Owner IDs, draw identity, source text, format, stored commission and payout rate |
| bet_lines | Entry-linked normalized digit/amount; unique entry+digit; entry deletion cascades |
| winning_numbers | Unique date/session, operational winner |
| manual_winner_locks | Unique date/session, persistent user-owned override even after winner deletion |
| closed_days | Unique date |
| closed_numbers | Agent/date/session/digit scope; nullable legacy draw fields |
| all_limits | Customer/date/session scope |
| special_limits | Customer/date/session/digit scope |
| agent_all_limits | Agent/date/session scope |
| agent_special_limits | Agent/date/session/digit scope |
| settlements | Unique agent/date/session, saved totals/payout/commission/net |
| audit_events | Entity type/id/action/detail/timestamp; not an AI instruction source |
| history_results | Date-keyed historical source, independent of operational winner |
| live_daily_results | Date-keyed live source, separate field group timestamps; null patch means no update |
| customer_commission_rebates | Latest confirmed statement allocation keyed agent/customer/date/session; historical names and amounts survive underlying entry removal, no FK cascade |
| customer_rebate_export_operations | Durable gallery publication/commission allocation bridge; operation ID, source fingerprint, range, optional session, payload and status |

The rebate entity checks positive IDs, nonnegative stake and earned commission, rate within 0..10000 basis points, rebate no greater than earned commission, and zero rate implies zero rebate. Export-operation statuses PREPARED, COMMITTED, ABORTED, NEEDS_REVIEW; pending() returns PREPARED and NEEDS_REVIEW. Full export transaction/recovery behavior remains a separate study topic. Do not expose payloadJson, private names or audit detail to a model by default. DatabaseConverters uses LocalDate ISO text and DrawSession enum names.

## Migration history
1→2 agent limits; 2→3 entry inputFormat default MANUAL; 3→4 settlement and audit tables; 4→5 entry commission fields; 5→6 history table; 6→7 live daily table; 7→8 manual winner locks (existing winning numbers inserted as locks); 8→9 payoutRate backfill from agent rate (fallback 0); 9→10 draw date/session fields and scoped unique indexes for limits/closed numbers; 10→11 agent rate schedule; 11→12 customer commission rules; 12→13 rebate allocations; 13→14 export-operation records. These describe SQL migration declarations, not an exhaustive migration verification.

## Native access and scope
Sources: [core/database/Daos.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt), [core/repository/Repositories.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt), [LedgerApplication.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/LedgerApplication.kt), [core/model/Models.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/model/Models.kt).
AppContainer binds agents, customers, commissions, bets, winners, history, liveResults, closedDays, closedNumbers, limits, agentLimits and audit to existing Room repositories. No direct database connection or arbitrary query generation by the AI is proposed. Agent/customer lookup must resolve IDs and validate membership; an identical name is not a unique identity. BetDao has date/session-scoped customer and agent reads, native aggregate and rated-component reads, and entry-with-lines transaction queries. Do not assume a zero returned by aggregate SQL proves a record exists. Date-range read semantics, settlement calculations, correction and write transaction rules must be reviewed separately before publishing a tool contract.
Customer and agent limits use distinct repositories. Their read get() returns EffectiveLimits(all limit, digit-specific map) for the requested date/session; forDigit chooses a specific limit before allLimit. Actual combined enforcement and edit semantics remain pending domain/repository review. ClosedNumberRepository reads by agent/date/session; ClosedDayRepository.isClosed checks date, and its add() rejects past dates. This does not establish automatic archive behavior for past closures.
Rebate DAO uses one read for gross and saved allocation, aggregates entry lines separately to avoid multiplying commission, and includes historical rebate-only records even if underlying entries are gone. Do not equate gross commission, saved rebate, and net commission; full NetCommissionLedger policy pending.

## Three distinct notions of session
Sources: [core/domain/DrawSchedule.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/domain/DrawSchedule.kt), [core/domain/DrawRatePolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/domain/DrawRatePolicy.kt), [core/design/WorkingContext.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/design/WorkingContext.kt).
- Device-local date/time is used by these policies. DrawSchedule defaultWorkingContext skips weekends and supplied closed days; before 12:01 chooses today's MORNING, from 12:01 to before 16:30 chooses today's EVENING, at/after 16:30 chooses next working day MORNING. This default applies to a fresh context, not every turn. Manual date/session selection remains stable in an initialized store; fresh store does not restore it.
- isSessionOpenForToday uses morning cutoff 12:00, evening cutoff 16:30, distinct from morning result time 12:01. nextDraw skips weekends (does not take closed-day set). These helpers are not an authorization to accept an entry; other validation applies.
- DrawRatePolicy.currentSession uses weekdays and 12:01, but stays in EVENING for the rest of that weekday; weekend chooses next weekday morning. It does not take closed-day set. key orders date/session using epoch-day * 2 + session offset; following skips weekends. Never substitute nextDraw/defaultWorkingContext for rate session.
- AI should use authoritative current working context and ask when scope is unclear, not assume actual date/official result/current rate session are identical.

## Rate scheduling and corrections (selected source bodies)
Source [core/repository/Repositories.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt).
RoomAgentRepository.rateForDraw resolves latest scheduled rate at/before target key, falls back to current profile rate. saveWithRateSchedule uses a Room transaction. Historical correction or forced session reprice is selected-draw-only, preserves following rate when needed and does not replace profile rate with the historical correction. Normal rate scheduling may reprice accepted future entries while respecting later schedules.
RoomCommissionRepository.rateForDraw: missing customer → null; DRAW override → latest applicable FORWARD → profile commissionRateBasisPoints. Forward scheduling validates 0..10000, weekday and target key not earlier than current rate session; seeds prior default when required, adjusts matching start-draw override, recalculates applicable entries using existing calculator and updates customer profile. A DRAW override updates only matching draw entries without replacing profile default. Agent-wide operations reuse customer operations inside a single outer transaction; require existing agent and nonempty member list. Never silently revise old records or another agent's data. These are descriptive facts, not AI write permissions.

## Startup boundaries
Source [LedgerApplication.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/LedgerApplication.kt). Setup process and debug setprobe bypass normal startup. Main startup cancels old RoomKeeper chain, creates AppContainer, recovers pending manual restore before UI/LIVE reads, starts Room winner auto-save bridge, and schedules network-constrained 30-minute periodic fallback with 15-minute initial delay and KEEP. UI explicitly starts LiveCollector; worker process does not automatically start that infinite UI collector. Android scheduling is not an exact timer. Detailed result precedence, worker policy, backup and locks remain separate study topics.

## Test-source evidence (not newly run)
- [core/database/CommissionMigrationTest.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/test/java/com/myanmar/ledger2d/core/database/CommissionMigrationTest.kt) asserts additive commission-rules migration and preservation of other table presence and agent/customer rates.
- [core/database/RebateMigrationTest.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/test/java/com/myanmar/ledger2d/core/database/RebateMigrationTest.kt) asserts version 14, preserved rates, latest rebate update, session distinction.
- [core/database/RoomCommissionRulesTest.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/test/java/com/myanmar/ledger2d/core/database/RoomCommissionRulesTest.kt) asserts future rate vs historical draw isolation, other customer isolation, rejected historical forward schedule.
- [core/database/RoomBulkCommissionTest.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/test/java/com/myanmar/ledger2d/core/database/RoomBulkCommissionTest.kt) asserts agent-wide changes preserve other agents and old sessions as appropriate.
- [core/design/WorkingContextStoreTest.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/test/java/com/myanmar/ledger2d/core/design/WorkingContextStoreTest.kt) asserts fresh context, manual selection stability, no implicit context change on closed-day selection.
- [core/domain/DrawScheduleTest.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/test/java/com/myanmar/ledger2d/core/domain/DrawScheduleTest.kt) asserts 12:00 vs 12:01, 16:30 boundary, weekend and closed-date defaults.
- [core/domain/DrawRatePolicyTest.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/test/java/com/myanmar/ledger2d/core/domain/DrawRatePolicyTest.kt) asserts active rate session and chronological key order.

## Still open
Full DAO bodies and repository functions not yet all inspected; exact financial formulas, entry/parser validation/transactions, report projections, all historical migration fixtures, backup and non-Room persisted state, data privacy/consent field-level allowlists, app UI routes and test coverage need additional review. No new database access, implementation, test execution or inference in this checkpoint.
