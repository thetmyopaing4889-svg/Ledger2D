# Home and navigation workflow states — Build 2205

Status: D1 offline source-derived documentation. Immutable baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255. Selected current screen bodies and route declarations reviewed. No UI operation, data access, new test execution or runtime publication. This is a navigation and display reference, not permission for AI to invoke routes or mutate records.

Sources: [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt) (HomeScreen, HomeWeeklyResults, HomeBottomBar), [LedgerNav.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt), [QuickEntryBubble.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/QuickEntryBubble.kt), [HomeWeeklyQuickSummaryDialog.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/HomeWeeklyQuickSummaryDialog.kt), [HomeCommissionCard.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/HomeCommissionCard.kt).

## Home and route boundaries
Home is the current dashboard after onboarding. Header date uses DeviceCalendar.today(); weekly paging also anchors to DeviceCalendar.today(), while prior-result fallback checks Asia/Yangon date. Do not equate all clocks or selected working context. Header settings action opens Settings. Home observes agent records and counts customers across observed agents, with revision-dependent refresh. Initial displayed count can be a loading/default value. Home content includes LIVE and summary, weekly result grid, commission card, quick actions and footer. Bottom bar labels are ဒိုင် / ထိုးသား / အမြန် / ပိတ် / ရလဒ်, corresponding to agent dashboard, customer dashboard, quick entry, closed days and winning hub. The central Home action and the in-app floating cherry are separate presentation components; neither is the external capture overlay.

Current LedgerNav explicitly maps Home actions to agentDashboard, customerDashboard, live, winning, closedDays, settings, commissionReview, historical2d, betterData, agentForm/0 and addCustomerHome. Existing agent and customer dashboards dispatch to scoped workspaces, profile lists or settlement screens; older compatibility routes also exist. Presence in the navigation graph is not proof of a visible Home button. In particular, historical2dLegacy is a separate route; do not identify it as the current default Analysis route. Welcome completion removes welcome from back stack. Do not accept arbitrary route text or construct IDs from profile names. Source confirms routing, not current device screen or user intent.

## Weekly results and quick summary
Home weekly paging accepts arrows and horizontal drag; selected week is local UI state. The weekly display map starts with valid history fields, overlays eligible prior daily display values, removes manual-lock slots, then overlays saved winners. Closed set combines manual dates and eligible historical closure hints. A display value is not necessarily a saved operational winner. When a cell is selected, dialog gets explicit date, session, visible valid winner (suppressed for closed date), closure flag and revision. Native summary reads asynchronously. Dialog labels: စုစုပေါင်းထိုးကြေး, ထိုးသား / ထိုးကြေး / ကော်မရှင် / ပေါက်ကြေး / လျော်ကြေး. Existing source labels describe win stake and payout separately; do not infer these amounts from the displayed result.

| Observed state | Interpretation |
|---|---|
| Loading / unavailable amount | Native read not complete; dash is not zero. |
| “စာရင်းရလဒ် အတည်မပြုရသေးပါ” | Displayed result and operational confirmation are not equivalent. |
| “စာရင်းမရှိသေးပါ” | Native ready summary has no rows; not a failure to read. |
| “စာရင်းဖတ်မရပါ။ ပြန်ဖွင့်ကြည့်ပါ။” | Native read error; do not substitute a fabricated summary. |
| ပိတ် / Closed | Selected date marked closed; not a missing-result placeholder. |
| “ပိတ်မည်” | Close dialog; no mutation. |

Native read is keyed by date/session/winner/revision; exact totals must come from the native summary. Do not expose individual data absent approved scoped access.

## Home commission display
HomeCommissionCard observes native gross and net sources separately. Pager selects stored display-mode preference, not a rate or ledger change. It shows morning, evening, today total and through-today total. The net page can show dash while loading and “ပြန်စစ်” / Review when unavailable; nullable values must not become zero. “အသေးစိတ်” goes to commission review, not automatic reconciliation or payment. Amount animations do not change saved financial data. Closed-date badge is contextual. See financial-core.md and statement-dashboard.md.

## Internal floating cherry and back behavior
QuickEntryFab uses normalized placement in ledger_ui preferences, top-right default, safe drawing and keyboard insets, reserved header slot and a 48dp interactive orb; whole overlay is non-intercepting. Drag end/cancel persists canonical position. Home supplies its own center action and suppresses generic LocalQuickEntryAction. Direct Quick Entry disables its own generic bubble in AppScaffold; ordinary navigation uses back-stack pop. This source describes intended layout and callbacks, not a physical test of every screen, rotation, keyboard or back press. No claim that any previously reported device bug has been fixed.

## Open
Full screen-by-screen visibility and label validation, resource variants, phone gesture/back-stack testing, and native scoped capabilities remain open. This chapter is documentation only.
