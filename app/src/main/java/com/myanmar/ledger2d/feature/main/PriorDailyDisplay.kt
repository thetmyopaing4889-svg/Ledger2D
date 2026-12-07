package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.core.database.LiveDailyResultEntity
import com.myanmar.ledger2d.core.database.ManualWinnerLockEntity
import com.myanmar.ledger2d.core.domain.validHistoric2D
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate

/** Read-only prior-day fallback for views that previously read only history/winners. */
internal fun priorDailyDisplayDigits(rows:List<LiveDailyResultEntity>,locks:List<ManualWinnerLockEntity>,today:LocalDate):
    Map<Pair<LocalDate,DrawSession>,String> {
    val suppressed=locks.map{it.date to it.session}.toSet()
    return buildMap {
        rows.filter{it.date.isBefore(today)}.forEach{row->
            listOf(DrawSession.MORNING to row.morning2d,DrawSession.EVENING to row.evening2d).forEach{(session,digit)->
                val key=row.date to session
                if(digit!=null&&validHistoric2D(digit)&&key !in suppressed)put(key,digit)
            }
        }
    }
}
