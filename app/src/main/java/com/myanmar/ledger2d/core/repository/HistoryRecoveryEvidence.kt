package com.myanmar.ledger2d.core.repository

import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.database.ManualWinnerLockEntity
import com.myanmar.ledger2d.core.database.WinningNumberEntity
import com.myanmar.ledger2d.core.model.DrawIdentity

/** Explicit per-session recovery provenance, using the existing v12 schema.
 * Unmarked legacy provenance remains unknown: preserve its original acceptance. */
internal object HistoryRecoveryEvidence {
    const val TYPE="HISTORY_RESULT_RECOVERY"
    suspend fun isHistoricalRecovery(db:LedgerDatabase,target:DrawIdentity,digit:String,
        winner:WinningNumberEntity?,lock:ManualWinnerLockEntity?):Boolean {
        if(winner!=null&&lock!=null)return false
        return db.auditDao().isRecoveredHistoryDigit(target.date.toEpochDay(),target.session.name,digit)
    }
}
