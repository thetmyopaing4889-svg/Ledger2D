package com.myanmar.ledger2d.core.repository

import androidx.room.withTransaction
import com.myanmar.ledger2d.core.database.HistoryResultEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate

/**
 * Persists only Luke-confirmed whole-day OFF observations in the existing
 * history archive. It never writes to user-owned closed_days or winner rows.
 */
internal class RoomExternalClosedDayArchive(private val db: LedgerDatabase) {
    suspend fun saveConfirmed(date: LocalDate): Boolean = db.withTransaction {
        if (db.closedDayDao().isClosed(date)) return@withTransaction false

        val winners = db.winningNumberDao()
        val locks = db.manualWinnerLockDao()
        if (DrawSession.entries.any { winners.get(date, it) != null || locks.get(date, it) != null }) {
            return@withTransaction false
        }

        val daily = db.liveDailyResultDao().get(date)
        if (DrawSession.entries.any { MissingHistoryPolicy.result(daily, it) != null }) {
            return@withTransaction false
        }

        val historyDao = db.historyResultDao()
        val old = historyDao.get(date)
        if (old != null && MissingHistoryPolicy.explicitClosed(old)) return@withTransaction false
        if (old != null && (
                MissingHistoryPolicy.digit(old.morning2d) != null ||
                    MissingHistoryPolicy.digit(old.evening2d) != null
                )
        ) return@withTransaction false

        val off = old?.copy(
            morning2d = "off", morningSet = "-", morningValue = "-",
            evening2d = "off", eveningSet = "-", eveningValue = "-",
        ) ?: HistoryResultEntity(
            date = date,
            morning2d = "off", morningSet = "-", morningValue = "-",
            evening2d = "off", eveningSet = "-", eveningValue = "-",
            modern930 = "-", internet930 = "-", modern200 = "-", internet200 = "-",
        )
        if (off == old) return@withTransaction false
        historyDao.upsert(off)
        true
    }
}
