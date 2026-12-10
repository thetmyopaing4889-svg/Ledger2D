package com.myanmar.ledger2d

import android.app.Application
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Process
import androidx.work.WorkManager
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.backup.CherryBackupManager
import com.myanmar.ledger2d.feature.main.DirectEntryJournal
import com.myanmar.ledger2d.core.profile.ProfilePhotoStore
import com.myanmar.ledger2d.core.design.WorkingContextStore
import com.myanmar.ledger2d.core.repository.*
import com.myanmar.ledger2d.feature.live.LiveCollector
import com.myanmar.ledger2d.feature.live.LiveAppVisibility
import com.myanmar.ledger2d.feature.live.LiveBackgroundSyncWorker
import com.myanmar.ledger2d.feature.live.LiveRoomKeeperWorker
import com.myanmar.ledger2d.feature.live.RoomWinningNumberAutoSaveBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object LedgerApplicationContextHolder { lateinit var context: Application }

class LedgerApplication : Application() {
    lateinit var container: AppContainer
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Debug-only one-shot probe runs in :setprobe, which must never boot
        // the normal Room, WorkManager or winner-autosave application startup.
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            (getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
                ?.runningAppProcesses?.firstOrNull { it.pid == Process.myPid() }?.processName
        }
        // The isolated setup process must never initialize ledger/Room/LIVE in either variant.
        if (processName == packageName + ":setup" ||
            (BuildConfig.DEBUG && processName == packageName + ":setprobe")) return
        LedgerApplicationContextHolder.context = this
        registerActivityLifecycleCallbacks(LiveAppVisibility)

        // Stop the historical backfill chain that may have been persisted by
        // older app releases. The compatibility worker below never reschedules it.
        WorkManager.getInstance(this).cancelUniqueWork(LiveRoomKeeperWorker.WORK_NAME)

        container = AppContainer(LedgerDatabase.create(this), this)
        // Recover an interrupted manual restore before LIVE or any UI reads data.
        CherryBackupManager.recoverIfPending(this, container.database) { DirectEntryJournal.clear(this) }

        // Independent Room -> operational Winner route. Existing Live/Room/Calendar
        // ingestion remains unchanged; manual locks protect every user-owned draw.
        RoomWinningNumberAutoSaveBridge(
            context = this,
            liveResults = container.liveResults,
            winners = container.winners,
            closedDays = container.closedDays,
            scope = applicationScope,
        ).start()

        // Keep one persistent, network-constrained fallback for days when the
        // user never opens the app. Worker skips Luke I/O while UI is visible.
        // KEEP preserves the periodic schedule across ordinary app launches.
        val work = PeriodicWorkRequestBuilder<LiveBackgroundSyncWorker>(
            30, TimeUnit.MINUTES,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInitialDelay(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            LiveBackgroundSyncWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            work,
        )
    }

    /**
     * Preserve the original LIVE lifecycle when a user opens the app.
     * Do not start the infinite app-scoped collector solely because Android
     * created this process for a periodic WorkManager worker.
     */
    fun startLiveCollectorForUi() {
        LiveCollector.startOnce(
            this,
            liveRoomSaver = { patches -> container.liveResults.apply(patches) },
            closedDayHistorySaver = { date ->
                applicationScope.launch {
                    runCatching { RoomExternalClosedDayArchive(container.database).saveConfirmed(date) }
                        .onFailure { android.util.Log.e("ClosedDayArchive", "Could not save confirmed OFF marker", it) }
                }
            },
        )
    }
}

class AppContainer(val database: LedgerDatabase, context: Context? = null) {
    internal val homeCommissionModeStore = com.myanmar.ledger2d.core.design.HomeCommissionModeStore(context)
    val profilePhotos by lazy { ProfilePhotoStore(LedgerApplicationContextHolder.context) }
    val workingContext = WorkingContextStore()
    val agents: AgentRepository = RoomAgentRepository(database)
    val customers: CustomerRepository = RoomCustomerRepository(database.customerDao())
    val commissions: CommissionRepository = RoomCommissionRepository(database)
    val bets: BetRepository = RoomBetRepository(database)
    val winners: WinningNumberRepository = RoomWinningNumberRepository(database)
    val history: HistoryResultRepository = RoomHistoryResultRepository(database)
    val liveResults: LiveDailyResultRepository = RoomLiveDailyResultRepository(database)
    val closedDays: ClosedDayRepository = RoomClosedDayRepository(database.closedDayDao())
    val closedNumbers: ClosedNumberRepository = RoomClosedNumberRepository(database.closedNumberDao())
    val limits: LimitRepository = RoomLimitRepository(database.limitDao())
    val agentLimits: AgentLimitRepository = RoomAgentLimitRepository(database.agentLimitDao())
    val audit: AuditRepository = RoomAuditRepository(database.auditDao())
}
