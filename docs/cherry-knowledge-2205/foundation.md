# Foundation — verified excerpts from Build 2205

Status: partial source review; no runtime publication. Source baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255.

## Data model and relationships

- [core/database/LedgerDatabase.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/database/LedgerDatabase.kt) declares Room schema version 14, exportSchema=true, 19 entity types and 17 abstract DAO accessors. This is a database schema version, not an app build number. Migration chain and backup behavior have not yet been fully reviewed.
- [core/database/Entities.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/database/Entities.kt) declares AgentEntity (agents) with ID, name, address, phone, rate and remark; CustomerEntity (customers) has agentId foreign key to AgentEntity and its own ID, name and commissionRateBasisPoints. Agent/customer names are indexed, not declared unique. Do not infer identity from a name alone. Exact relationships and IDs must be validated by native code. Address, phone and remarks are private; they are not automatically eligible for cloud context.
- Same source: BetEntryEntity references both customerId and agentId, stores drawDate/drawSession, sourceText, inputFormat (default MANUAL), commissionRateBasisPoints, commissionAmount, payoutRate and timestamps. BetLineEntity references betEntryId and contains digit and Long amount; unique index on betEntryId + digit. The declarations do not establish parser expansion, rate calculations or safe write ordering; those require separate repository/domain review.
- Same source: winning_numbers and manual_winner_locks each have a unique date/session key; a manual lock persists even if a winner is deleted (documented in source). history_results and live_daily_results each use unique dates, and live results keep separate source-observation timestamps for reference/morning/evening groups. LiveDailyResultPatch null denotes no new value, not erasure. Do not infer general source priority from these declarations; review feature-specific projection policies.
- Same source: closed_days date is unique; closed_numbers include agentId and nullable drawDate/drawSession; customer and agent all/special limits also include nullable draw scope. Exact effective-limit/closure behavior remains unverified until policy and DAO review.
- [core/model/Models.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/model/Models.kt) defines DrawSession MORNING (မနက်) and EVENING (ညနေ); DrawIdentity is LocalDate + DrawSession; EffectiveLimits.forDigit selects a special limit if present, otherwise allLimit. This helper alone does not define full limit policy.

## Current working context

[core/design/WorkingContext.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/design/WorkingContext.kt) defines application-scoped in-memory WorkingContextStore. Its initial value is LocalDate.now + MORNING before initialization, initialize(default) only applies once, and setDate/setSession update the respective field. The documented default and manual selection do not survive a full app restart. Default selection policy itself still needs review. Proposed AI context must read the actual current scope and distinguish it from official draw status; never assume today's date/session from this initial value.

## Observed navigation entry points

[feature/main/LedgerNav.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt) registers routes and callbacks. The following routes are observed, not an AI allowlist or complete screen inventory:

| Feature | Route |
|---|---|
| Home | home |
| Quick Entry | quickEntry |
| Live | live |
| 2D Analysis | historical2d (legacy historical2dLegacy also registered) |
| Better Data | betterData |
| Agent/Customer dashboards | agentDashboard, customerDashboard |
| Lists | agentList, customerList, customerListForAgent/{agentId} |
| Statements/JPEG | agentSettlementJpeg, customerSettlementJpeg |
| Winner view/input | winning, winning/view, winning/input |
| Settings / closed days | settings, closedDays |
| Today ledger / commission review | todayLedger, commissionReview |

Parameterized routes use typed Long IDs in several declarations; native navigation authorization and validity checks remain a future D2–D4 concern. This excerpt does not prove Research navigation internals, all voucher routes, or UI behavior. Do not make up paths or call routes directly from model output.

## Unresolved before knowledge publication

DAO queries, repository transaction and read scopes, all migrations and entity meanings, effective dates and rate policy, parser/format semantics, privacy classification, feature navigation internals and test ground truth. No inferred financial formulas or lottery predictions. No live customer information accessed; no new database or tool permissions granted.
