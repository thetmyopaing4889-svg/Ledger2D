package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.core.domain.StatementRange
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate

/** Scope is the user's original selection, not inferred from the rows present. */
internal fun settlementDateLabel(range: StatementRange, selectedSession: DrawSession?): String {
    fun niceDate(date: LocalDate) = "${date.dayOfMonth}.${date.monthValue}.${date.year % 100}"
    val dates = if (range.start == range.end) niceDate(range.start)
        else "${niceDate(range.start)} မှ ${niceDate(range.end)} အထိ"
    val session = when (selectedSession) {
        DrawSession.MORNING -> "မနက်အကြိမ်"
        DrawSession.EVENING -> "ညနေအကြိမ်"
        null -> "အကြိမ်အားလုံး"
    }
    return "$dates $session"
}
