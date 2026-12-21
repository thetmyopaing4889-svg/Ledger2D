# Cherry AI v53 handoff and v54 integration review

## v55 continuation · 2026-12-21

The former deferred Smart Import row now has a partial foreground implementation. See the [source audit and phone checks](cherry-smart-import-audit-2026-12-17.md). The following v54 counts and the original handoff table retain their historical scope.

## v54 capability review · 2026-12-21

These are additions to the existing 24-tool catalogue. Android and the Dev Gateway negotiate v54 after v53 page resume. Earlier clients retain their existing scope. A newer APK alone cannot enable a remote capability. See the [progress log](CHERRY_AI_PROGRESS.md) for build status.

| Route | New read path or display | What the result means | Operations kept in the original app |
| --- | --- | --- | --- |
| Agent profile | AGENT_PROFILE | Current profile rate, effective rate for the selected draw and current customer count. A missing rate stays unknown. | Phone, address, remarks and other private controls |
| Agent totals | AGENT_DIGIT_GROUPS and the local sheet | One specified digit across up to 20 current agents in ID order. Each row carries recorded stake and allocated net commission. The combined amount counts forwarded copies. A single-digit result never fills in other digits. | Groups beyond 20 agents |
| Customer profile | CUSTOMER_PROFILE | Current agent, profile commission and effective draw commission in basis points. Reject a mismatched parent on the Gateway and on Android. | Transfer, private details and photo changes |
| Quick Review | QUICK_REVIEW_ALL_AGENTS | One current customer, including former agents on the chosen draw, with current limits and the original scenario calculator. The request must explicitly include all recorded agents. Name the scope in the answer. | Clipboard and execution. A single-agent read still refuses mixed ownership. |
| Live and winning | read_saved_draw and read_draw_calendar | Compare stored, archive and cached evidence. Flag conflicting digits, a closure marker alongside a result, missing saved winners and manual locks independently. Preserve 00 as a digit. | Live refresh, changes to a winner, locks and closed dates |
| Analysis | HISTORY_LONG_STATISTICS | Existing Insights statistics for a selected date window of at most 3,653 days, with AM, PM or ALL. Earlier last-seen observations stay separate from window counts. | Longer windows and extra reference chains. Detailed result rows retain their 31-day limit. |
| Research | HISTORY_RESEARCH_ALL | Explicit all-available-history summary with the native cutoff, relationship and criteria. Keep missing, pending, outside and observed counts separate. | Screen presets and all-history detail. Existing evidence pages still require a bounded window. |
| Better Data | SUCCESS_RANKING | Use the native top-five rankings among eligible rules with at least three evaluated draws. Use the latest 10 or 20 confirmed draws, or explicitly request all available history. Missing snapshots stay unscored. | Capture, editing, selection, raw/cut comparisons and extra weekly details |

### Acceptance cases for the isolated phone session

Use synthetic records with a matching Dev Gateway and repeat the same tasks on each provider. Check the review labels, native screen and actual final answer. A scripted provider test checks the protocol only.

1. Set up agents A and B with different rates. Add C under A. Override the rate for one draw. Ask for both profile rates and that draw. Then move C through the original UI. Confirm that an old A/C request cannot return B/C data. Inspect provider payloads for the absence of contacts and remarks.
2. Record 101 on 00 and 899 on 42 for each agent. Ask for 42 across all agents. Expect 899 on each row and 1,798 combined. Compare commissions with the native allocation. Reopen a full grid and check that its total is 2,000. Start a new chat and verify that the previous sheet is gone.
3. Use a separate draw. Place 1,000 at rate 80 and 500 at rate 90 for C under A, then 1,000 at rate 90 under B, all on 42. Restricted review must stop. Explicit customer-wide review must show two recorded agents, stake 2,500, hypothetical payout 215,000 and no overall rank for a one-digit request.
4. Compare a locked saved 00 with differing archive and cached evidence. Then inspect a row with a raw OFF marker and a digit. Check the lock and conflict separately. Confirm no winner, lock or closed date changes.
5. Ask for an explicit multi-year statistics window and a narrow result list. Compare both with the original date and session filters. Ask for a research summary across available history, then request bounded evidence. Verify separate missing and observed counts.
6. Compare rankings with the original native ranking for ten confirmed draws. Check an insufficient sample, a missing snapshot and a late snapshot. Ask for all available history separately. No forecast or selection follows from these reads.
7. Repeat a correction in Burmese, cancel a review, change chat and restart. Check the working scope, memory permissions, receipts, large text, keyboard, reduced motion and Diagnostics. Record the exact build, Gateway version and failure cases. Never replay a write on resume.

## Original handoff and Preview 42 baseline

The handoff had 43 ordered patches, 97 source and test paths, 24 discoverable tools (5 initially offered for v44+) and 534 local Gateway tests. [Preview 40](CHERRY_AI_PROGRESS.md) verified the integration with 536 Gateway and 1,500 Android tests. The table preserves the original handoff assessment and its per-route gaps. References to unrun tests below describe that earlier assessment. No real device or live provider acceptance has occurred.

Coverage inventory: 46 route/task rows; 32 added / extended, 8 partial, 1 existing, 4 native-only / bounded read, 1 deferred. Categories count inventory rows, not percentages of full app functionality.

Residual gaps: native-only protection for account/permission/backup/photo/file and sensitive existing settings/corrections; partial visual and profile controls, Quick Review hedge/clipboard/mixed-scope limits, broader historical/Research queries and Better Data raw/ranking/lifetime/current discovery; no generalized free-text cursor reuse (explicit scoped page button instead). Actual Gallery and process loss, Burmese family voice and real costs are still unverified. Smart Import/Viber automation is explicitly deferred. None of these is silently counted as a successfully executed native operation.

## Integration review · 2026-12-21

The eight partial rows below have a reviewed path to the original app. The menu sets a fixed destination for an explicit Open action. It cannot pass an AI-chosen ID, silently change the active draw or execute a protected action. Recheck the selections on the destination screen.

| Area | Available in Cherry | Use the original screen for |
| --- | --- | --- |
| Agent profile | Prepare a name change, confirm locally and verify the receipt | Contacts and other profile controls |
| Agent totals | Review one or up to 20 agents together, search and sort a verified local digit grid | Grouped display or larger scopes |
| Customer profile | Prepare creation or rename and verify the current parent | Transfer, photo or contact changes |
| Quick Review | First eight loss digits use stable native order only with all 100 rows. Single digit and unavailable scopes have no overall rank. | Check mixed recorded ownership or perform clipboard actions |
| Live and winning | Stored evidence and saved calendar | Refresh, winner correction, locking or closed-day changes |
| Analysis | Up to 366 days of statistics and 31 days of detail | Broader historical comparisons |
| Research | Scoped historical evidence with an explicit window | Presets and all-history queries |
| Better Data | Read archived results and selected rule evidence | Rankings, lifetime evidence, rule selection and capture |

The local grid becomes available only after a completed reviewed read and successful chat archive write. Search and sort reuse the original AgentDigitGrid. A new turn, archive change or disconnect drops the grid. A screen link does not count as full AI automation or device verification.

## Handoff inventory

| Original UI route/task | Prior coverage → proposed status | Final status | Tool / access / patch | Native source or route and evidence | Remaining gap |
|---|---|---|---|---|---|
| Agent list | identity lookup → added current paged list | added / extended | read_dashboard_detail AGENT_LIST; reviewed read; 005 | AgentList / CherryDashboardInventory; v22 mocks | private contacts/photos native-only, 10/page |
| Agent profile create | existing draft → added completion/recovery | added / extended | prepare_directory_profile; native confirm; 014,019,027 | CherryProfileConfirmation, CherryAiScreen; native receipt tests unrun | owner review, no contacts/photos in model |
| Agent profile rename | existing draft → added completion/recovery | partial | prepare_directory_profile; native confirm; 014,027 | CherryProfileConfirmation | owner review, native-only other profile controls |
| Agent totals/digits | existing report → added | partial | read_dashboard_detail TOTALS, AGENT_DIGIT_LEDGER; 001,005 | CherryDashboardRead/Inventory; v18/22 mocks | combined cap 20; sort/search known rows model-led, detailed visual grouping native |
| Agent Before/After report | recorded period only → added active draw report | added / extended | AGENT_DRAW_REPORT; read; 028; 031,042 owner-selected page continuation where supported | AgentReportWorkspace, shared DrawFinancialReadSource; v43 mocks | 5/page; cap 1000; native compile/parity |
| Agent period/day/week/month/year/custom | existing short → added extended | added / extended | read_agent_report + AGENT_PERIOD; 006,020; 031,042 owner-selected page continuation where supported | CherryAgentReport, CherryPeriodBreakdown; v23/37 mocks | 366 day/2000 rows cap; no silent truncation |
| Agent commission | existing aggregate → added customer-draw | added / extended | COMMISSION_DETAIL; read; 026; 031,042 owner-selected page continuation where supported | CherryCommissionDetail/NetCommissionLedger; v42 mocks | 31 days/1000 rows; unconfirmed vs conflict |
| Agent recorded entries | customer scope → added all under one verified agent | added / extended | AGENT_ENTRY_HISTORY; read; 023; 031,042 owner-selected page continuation where supported | CherryAgentEntryHistory; v40 mocks | 5/page; cap 1000 |
| Agent settlement JPEG | absent → added source workflow | added / extended | prepare_agent_settlement; local preview/confirm/export; 003,019 | AgentSettlementJpegScreen; v20/36 mocks | actual Gallery/page counts/recovery unrun; no payment |
| Agent payout settings | native-only → added DRAW/FORWARD | added / extended | prepare_payout_change; confirm; 017,025 | original schedule/native receipt; v34 mocks | unsupported unsettled/stale/over-limit boundaries |
| Agent closed digits | TERMS → added close/open | added / extended | prepare_session_rule_change; confirm; 018,025 | native session rule repository; v35 mocks | past/locked/settled rejected |
| Agent default/special limits | TERMS → added set/clear | added / extended | prepare_session_rule_change; confirm; 018,025 | original limit repository; v35 mocks | strict current draw, exact limits |
| Customer list | identity → added list | added / extended | CUSTOMER_LIST; read; 005 | CherryDashboardInventory; v22 mocks | current membership only, private contacts native |
| Customer profile create/rename | draft → added completion/recovery | partial | prepare_directory_profile; confirm; 014,019,027 | CherryProfileConfirmation | photos/contact/transfer native only |
| Customer history/detail | existing candidate → added recorded scope, selection/latest 1–20 | added / extended | read_entry_candidates; read; 001,021,022 | CherryEntryMutation; v38/39 mocks | 1000 cap, prior parent read-only |
| Customer entry edit/delete | existing reviewed draft → added recovery | added / extended | prepare_entry_mutation; native confirm; 001,019,027 | CherryEntryConfirmation/DirectEntryBatchWriter; native fixtures unrun | stale/closed/transfer restrictions retained |
| Customer ordinary voucher | absent → added preview, explicit local export | added / extended | prepare_voucher; preview/export; 002,019,022 | VoucherPreviewScreen/VoucherGalleryExporter; v19/39 mocks | 1–20, actual Gallery and process loss unrun |
| Customer period statement | existing short → added extended range | added / extended | read_customer_statement + CUSTOMER_PERIOD; 006,020; 031,042 owner-selected page continuation where supported | CherryCustomerStatement/CherryPeriodBreakdown; v23/37 mocks | recorded scope, 366 day cap, standalone 31 |
| Customer daily/weekly report | existing statement → added exact native workspace read | added / extended | CUSTOMER_DRAW_REPORT, CUSTOMER_WEEK_REPORT; reviewed read; 034 | CustomerReportWorkspace / CherryCustomerWorkspaceReport; v45 mocks; native fixture authored | individual customer across recorded agents, or selected current-member group; native/live acceptance not run |
| Customer settlement JPEG | absent → added separate optional rebate | added / extended | prepare_customer_settlement; preview/export; 003,019,024 | CustomerSettlementJpegScreen/CustomerRebateRepository; v20/36/41 mocks | optional rate=owner choice, explicit zero distinct; mixed/transfer rejected; native partial failure unrun |
| Customer quick review | absent → partial native summary, detail, selected plan + warning pages | partial | QUICK_REVIEW, QUICK_REVIEW_DETAIL, QUICK_REVIEW_PLAN, CUSTOMER_LIMIT_WARNING_PAGE; 004,035,036,042 | CustomerReviewWorkspace analysis branch / CustomerRiskReadSource / CustomerRiskReviewResults; v21/46/47/53 mocks, native fixtures unrun | native hedge/clipboard actions and exact top-list tie ordering still owner-screen; max 100 members/20 affected rows; mixed recorded-agent single customer scenario unavailable |
| Customer digits/search | existing summary → added native filter/sort/100 digit view | added / extended | TOTALS, TERMS, CUSTOMER_DIGIT_VIEW; 001,037 | CustomerDigitView native selector / CherryCustomerDigitView; v48 mocks and native fixture | explicit scope, no unsupported mixed-scope expansion; native UI/compile unrun |
| Customer limits | read only → added | added / extended | prepare_session_rule_change; confirm; 018,025 | original rule repo; v35 mocks | locked/settled/past excluded |
| Customer commission draw | read only → added | added / extended | prepare_commission_change DRAW; confirm; 014,025 | original native override; v31 mocks | scope/rate/cap/rebate conflicts |
| Customer commission schedule | absent → added | added / extended | prepare_commission_change FORWARD; confirm; 015,025 | original schedule; v32 mocks | future exception handling native |
| Agent bulk customer commission | absent → added | added / extended | prepare_commission_change BULK_DRAW/FORWARD; confirm; 016,025 | original transaction; v33 mocks | 20 members, explicitly all current members, no arbitrary subsets |
| Home working scope | existing | existing | read_working_context; read | original native working selection | no silent default substitution |
| Home commission | absent → added | added / extended | HOME_COMMISSION; read; 008 | HomeCommissionCard/NetCommissionLedger; v25 mocks | native parity unrun |
| Home weekly cell | absent → added native cell + full grid | added / extended | HOME_WEEKLY_SUMMARY, HOME_WEEKLY_GRID; 009,038 | HomeWeeklyResults / native Home dialog and CherryHomeWeeklyGrid; v26/49 mocks | ten weekday cells; financial read separately approved, 2000 recorded pairs and 5s bound; native performance unrun |
| Today ledger | absent → added | added / extended | TODAY_LEDGER; read; 009 | CherryDrawOverview; v26 mocks | 2000 rows, current vs recorded separate |
| Quick Entry single/batch | existing → completion and receipt | added / extended | prepare_entry_draft/batch; confirm; 019,027 | CherryEntryConfirmation/DirectEntryBatchWriter | actual process kill, partial/duplicate test on device |
| Format guide/settings | help only → native-only handoff | native-only / bounded read | SCREEN_HANDOFF; 013 | Quick Entry/FORMAT_GUIDE | change format owner-controlled |
| Live and winning | existing local reads + added calendar | partial | read_saved_draw/read_draw_calendar; read; 008,013 | CherryNativeRead; v25 mocks | live refresh, manual winner correction/closed-day change/lock owner-native |
| Settings default/language | absent → read + native-only change | native-only / bounded read | APP_SETTINGS/SCREEN_HANDOFF; 010,013 | CherrySettingsRead; v27 mocked | changes owner-native |
| History update/recovery | help → bounded status + native-only controls | native-only / bounded read | HISTORY_RECOVERY/SCREEN_HANDOFF; 010,013 | VM recovery summary; v27 mocks | last attempt not persisted; update/restore owner-native |
| Historical analysis | knowledge → added native statistics and bounded rows | partial | HISTORY_ANALYSIS, HISTORY_DETAIL, HISTORY_STATISTICS, HISTORY_RESULT_ROWS; 011,012,039 | native A01–A08 / Historic2DStatistics; v28/29/50 mocks | 366-day statistics, 31-day detailed rows; broader native reference chains not exposed, native acceptance unrun |
| Research | knowledge → added native retrospective evidence and audit | partial | HISTORY_RESEARCH, HISTORY_RESEARCH_EVIDENCE, HISTORY_RESEARCH_AUDIT; 011,040,042 | TwoDResearchEngine / TwoDResearchHistoryAuditor; v28/51/53 mocks | explicit 366-day research window; optional all-history and presets native-only; audit 31-day missing slots; not predictions |
| Better Data, Rule catalog/evidence | knowledge → partial completed archive and selected historical formula detail | partial | SUCCESS_ARCHIVE, RULE_INDEX, RULE_EVIDENCE, SUCCESS_DRAW_HISTORY, SUCCESS_DRAW_DETAIL; 011,012,041 | CherrySuccessContent / CherrySuccessEngine / CherryRulesRead; v28/29/52 mocks | native ranking, raw/cut comparisons, lifetime/weekly evidence, formula discovery/selection/capture and source trace remain native; no predictions |
| Backup/restore/security/account/photo/file | native-only | native-only / bounded read | SCREEN_HANDOFF where appropriate; 013 | Settings / native pickers | no generic admin/file/permission tool; transient backup status not exposed |
| Burmese follow-up/correction | phrase gates → model-led v24+ | added / extended | existing registry, strict scope/financial validation; 007 | read/agent-followup, signed grant; mock paraphrases and scope rejects | real model family voice and corrections unverified; legacy gates for old peers |
| Chat archive/memory/diagnostics | existing → preserved, added bounded rollover/telemetry | added / extended | existing UI; 032,033 | CherryAiScreen / CherryDiagnostic / context-compaction; v44 mock tests + native fixture authored | no archive auto-send or authority; actual process restart, memory and UI unrun |
| Recovery/cancel | existing → added read-only setting/entry/profile receipt recovery | added / extended | phone journal/audit; 025,027 | native audit exact receipt; fixtures unrun | actual concurrent UI and process loss; exports uncertain owner check |
| Smart Import/Viber | deferred | deferred | no changes | existing manual Import | deferred per owner |
| Scoped tool discovery / cost | 16 always-advertised → 24 discoverable, scoped registry for new peers | added / extended | list_cherry_tools; 030,032,033,043 | deferred-tools, context-compaction, chat.test; v44–53 synthetic mocks | extra discovery round for non-core group; actual tokens/cache benefit unverified |
| Reviewed detail pagination across turns | same-turn sealed paging → explicit owner-selected next AI page | added / extended | read_dashboard_detail; 031,042 | CherryLocalPage / CherryPageTicket / page-resume; v53 mocks | seven snapshot views only; 15-min ephemeral ticket; no generic automatic free-text next page, no old rows treated as fresh |
| Context rollover and corrections | existing archive → owner-approved linked rollover | added / extended | read-only history, existing local archive; 033 | CherryAiScreen / context-compaction; v44 mock tests | must confirm unresolved fields; no auto-resend, no old draft authority; native acceptance unrun |
