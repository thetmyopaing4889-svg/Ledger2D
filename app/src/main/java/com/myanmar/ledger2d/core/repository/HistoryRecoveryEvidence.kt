package com.myanmar.ledger2d.core.repository

import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.database.LiveDailyResultEntity
import com.myanmar.ledger2d.core.database.ManualWinnerLockEntity
import com.myanmar.ledger2d.core.database.WinningNumberEntity
import com.myanmar.ledger2d.core.model.DrawIdentity
import java.time.Instant
import java.time.ZoneId

/** Durable per-session provenance without a schema bump (v12 full backups
 * require identical schemas). An existing manual override remains authoritative.
 * Used only for the strict prospective evidence boundary, not display/history. */
internal object HistoryRecoveryEvidence {
    const val TYPE="HISTORY_RESULT_RECOVERY"
    private val zone=ZoneId.of("Asia/Yangon")
    suspend fun isHistoricalRecovery(db:LedgerDatabase,target:DrawIdentity,digit:String,
        daily:LiveDailyResultEntity?,winner:WinningNumberEntity?,lock:ManualWinnerLockEntity?):Boolean {
        if(winner!=null&&lock!=null)return false
        if(db.auditDao().isRecoveredHistoryDigit(target.date.toEpochDay(),target.session.name,digit))return true
        // #2088/#2090 did not record provenance. Do not relabel an old,
        // independently timestamped live result as historical. An untimestamped
        // daily digit or an unlocked winner inserted after its draw without
        // a trusted live observation is not independently verified.
        val trusted=MissingHistoryPolicy.trustedLive(daily,target.session)==digit
        if(trusted)return false
        if(daily!=null&&MissingHistoryPolicy.result(daily,target.session)==digit)return true
        if(winner!=null&&winner.createdAt>0){
            val created=Instant.ofEpochMilli(winner.createdAt).atZone(zone).toLocalDate()
            if(created.isAfter(target.date))return true
        }
        return false
    }
}
