package com.myanmar.ledger2d.core.repository

import com.myanmar.ledger2d.core.database.HistoryResultEntity
import com.myanmar.ledger2d.core.database.LiveDailyResultEntity
import com.myanmar.ledger2d.core.database.ManualWinnerLockEntity
import com.myanmar.ledger2d.core.database.WinningNumberEntity
import java.time.LocalDate

/** Read-only past external closure hints. Never alter user-owned closed_days.
 * Explicit off/off is not enough when another source or manual action exists. */
internal fun historicalClosureHints(history:List<HistoryResultEntity>,
    daily:List<LiveDailyResultEntity>,winners:List<WinningNumberEntity>,
    locks:List<ManualWinnerLockEntity>,today:LocalDate):Set<LocalDate> {
    val evidence=(daily.map{it.date}+winners.map{it.date}+locks.map{it.date}).toSet()
    return history.asSequence().filter{it.date.isBefore(today)&&it.date !in evidence&&
        MissingHistoryPolicy.explicitClosed(it)}.map{it.date}.toSet()
}
