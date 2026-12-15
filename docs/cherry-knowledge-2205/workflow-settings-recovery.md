# Settings, historical result repair and backup/restore workflow states — Build 2205

Status: D1 offline documentation; immutable baseline 4d17d85097f3f14f0f2f368e1b1e9076797b3255. Source screen bodies, native handlers and selected recovery branches inspected. No phone operation, personal data access, password handling, network repair, backup, restore, test run or AI runtime publication. Existing UI guidance and state interpretation only; not a tool allowlist.

## Settings and default workspace
Source [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt) (SettingsScreen).
Home → ဆက်တင်များ / Settings. “အမြဲပြမည့် ရွေးချယ်မှုများ” / Default workspace selection contains Agent and Customer selectors. The Customer selector is disabled until a positive default agent ID exists and lists customers under that agent. A missing profile displays the selection prompt; it is not proof the profile was deleted. Default selection is not the current scope for every operation. Language choice is မြန်မာ or English. Do not infer user intent to change a setting from a request to explain it.

## History Result Update: UI states and outcome interpretation
Sources [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt), [LedgerViewModel.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt) (updateHistory), [HistoryUpdateRecovery.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/repository/HistoryUpdateRecovery.kt) (HistoryRecoverySummary, update, initial and recover). See [history-recovery.md](history-recovery.md).

The section is “အတိတ်ရလဒ်များ”, button “အတိတ်ရလဒ်များ အပ်ဒိတ်လုပ်ရန်” (Update historical results). Idle helper explicitly says “မနေ့အထိ လိုနေသော ရလဒ်များ ဖြည့်မည်။” The existing button calls native recovery, not a new page. UI disables repeated presses while Working; ViewModel also guards a duplicate call. Cancellation returns ViewModel state to Idle and propagates cancellation; no separate cancel button in inspected panel. Do not claim navigation away necessarily cancels the operation.

| Observable native state/message | Interpretation and response boundary |
|---|---|
| Idle | No active update indicated; not evidence all records exist. |
| “ရလဒ်မှတ်တမ်းများ ဖြည့်စွက်နေပါသည်…” | Working; no completion claim or duplicate request. |
| Initial Success: History range and updates | Archive bootstrap completed; range through day before resolved first use. Updates count is changed archive rows, not all scheduled sessions. |
| Later Success: History … ရက် • Result … ရက် • ပေါက်ဂဏန်း … ပွဲ | Different units: changed archive days, changed daily-result days, repaired winner sessions. Do not add these counts as one total or assume all missing records repaired. |
| “ဒေတာမစုံ/စစ်ရန် … ရက်” | Native pending/incomplete count; not proof of a lost or incorrect result. |
| “ကွဲလွဲ … ရက်” | Native conflict count; preserve unresolved status. Never choose an unverified result to make the report look complete. |
| “Source မရသေး” | Later repair may return a summary despite source failure/empty response; success state does not certify network/source completeness. |
| “History data မရသေးပါ” | Initial nonempty range lacks usable numeric source observations; bootstrap fails. Existing native retry path remains available. |
| “ရက်စွဲ ပြောင်းသွားပါသည်၊ ပြန်စစ်ပါ” | Native date rollover guard; no inference that the old requested range has completed. |
| Error / “History update မအောင်မြင်ပါ” | Report actual error; do not assert no writes ever occurred from UI status alone. |

On native success the ViewModel calls changed(); this is revision notification, not independent validation of each stored result. First successful initialization is archive-only; subsequent taps repair missing archive and eligible prior-day records through yesterday. Today's LIVE and manual records are separate. Existing winner/manual lock and conflict policy remain in force. The native summary must be read as returned; D1 has no access to actual user status, counts or results. Do not suggest clearing app data, deleting databases, or fabricating a result to resolve a missing row. General troubleshooting advice (not a native guarantee): check connection, actual displayed date and message, and distinguish source unavailable from conflict before any owner-controlled retry.

## Backup UI: exact state sequence and failure boundaries
Source [CherryBackupSettings.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryBackupSettings.kt) (lines 54–111, 113–190, 191–285) and [CherryBackupManager.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/4d17d85097f3f14f0f2f368e1b1e9076797b3255/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupManager.kt). See [backup-restore.md](backup-restore.md).
Section “ဒေတာသိမ်းဆည်းခြင်း” contains “Backup သိမ်းရန်” and “Restore ပြန်ရန်”; both disabled while busy or restartNeeded. Backup dialog “Full Backup” requires password of at least eight characters and matching confirmation; “ဖိုင်သိမ်းရန်” opens Android CreateDocument with suggested Cherry2D_DATE.cherrybackup name. Owner enters password directly in app and selects destination, never shares password with AI. File-picker cancellation resets local dialog secrets. Native backup success displays “Backup သိမ်းပြီးပါပြီ။” and database row count; not a test of future restoration or a count of all photos/preferences. Failure displays native exception message or “Backup မအောင်မြင်ပါ။” Dialog secret state is cleared in finally; char array is cleared. Do not claim arbitrary storage access or verify file content without native evidence.

Restore dialog “Full Restore” requires existing archive password (UI minimum length eight), then “ဖိုင်ရွေးရန်” opens OpenDocument. Inspection validates archive before any confirmation; success sets preview, URI and confirm mode; failure displays native message or “Backup ဖိုင် မဖတ်နိုင်ပါ။” and clears dialog state. “Restore အတည်ပြုရန်” shows backup date, database row count and preference-file count. Native warning states current data will be replaced and local recovery copy created first. Preview is not a restore, and confirmation is a distinct owner action. Cancel before confirmation clears dialog state without invoking restore. “Restore လုပ်မည်” calls native manager restore, which revalidates and uses recovery marker. Never present this as merge or a harmless read operation.

| State | What the assistant may accurately explain |
|---|---|
| Busy | Native progress “ဒေတာ စစ်ဆေး/သိမ်းဆည်းနေပါသည်…”; not evidence of success. |
| Preview ready | File inspection succeeded, replacement has not been confirmed or committed. |
| File unreadable/wrong password/incompatible archive | Native validation failed; exact message matters. Do not assume wrong password is the sole cause, bypass validation, or request password. |
| Restore error | Native manager may have rolled back, may retain pending recovery for startup, or may have committed replacement with cleanup still pending. UI error alone cannot distinguish all three. Never promise previous data is intact from the generic fallback message. |
| Restore success | “Restore အောင်မြင်ပါပြီ။” and restartNeeded; non-dismissable completion dialog “App ကိုပိတ်မည်” closes activity/process. Native warning says fully close/reopen before editing ledger data. |
| Incomplete restore at startup | Existing recovery logic handles pending rollback versus committed cleanup; if pending recovery file missing it refuses to open ledger. Do not erase markers/recovery files or force startup. |

A committed marker can remain if cleanup fails. Startup handles it differently from pending rollback. User-facing advice must preserve current records and archive, avoid repeated destructive attempts, and distinguish successful restore, successful restart and verification of actual restored data. Backup excludes unsaved Quick Entry journal and external exports; successful restore clears the journal by existing policy. No AI access to archive, secret, recovery files or data writes.

## Open and next work
Detailed other screen workflow coverage, phone validation, full failure-injection tests, resource/UI parity, owner review and separately approved future typed native capabilities remain open. These source-derived states must not be marketed as tests performed or a finished operational AI. No changes to original app.
