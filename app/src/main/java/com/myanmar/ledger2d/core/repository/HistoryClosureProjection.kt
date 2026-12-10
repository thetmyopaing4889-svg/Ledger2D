package com.myanmar.ledger2d.core.repository

import com.myanmar.ledger2d.core.database.HistoryResultEntity
import com.myanmar.ledger2d.core.database.LiveDailyResultEntity
import com.myanmar.ledger2d.core.database.ManualWinnerLockEntity
import com.myanmar.ledger2d.core.database.WinningNumberEntity
import java.time.LocalDate

/** Read-only confirmed external closure hints through today. Never alter user-owned closed_days.
 * Explicit off/off is ignored when a numeric daily result, winner, or manual lock conflicts. */
internal fun historicalClosureHints(history:List<HistoryResultEntity>,
    daily:List<LiveDailyResultEntity>,winners:List<WinningNumberEntity>,
    locks:List<ManualWinnerLockEntity>,today:LocalDate):Set<LocalDate> {
    val numericDaily=daily.filter {
        MissingHistoryPolicy.result(it,com.myanmar.ledger2d.core.model.DrawSession.MORNING)!=null ||
            MissingHistoryPolicy.result(it,com.myanmar.ledger2d.core.model.DrawSession.EVENING)!=null
    }.map{it.date}
    val evidence=(numericDaily+winners.map{it.date}+locks.map{it.date}).toSet()
    return history.asSequence().filter{!it.date.isAfter(today)&&it.date !in evidence&&
        MissingHistoryPolicy.explicitClosed(it)}.map{it.date}.toSet()
}
