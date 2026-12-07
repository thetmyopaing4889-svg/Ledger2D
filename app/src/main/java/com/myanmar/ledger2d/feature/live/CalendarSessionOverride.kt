package com.myanmar.ledger2d.feature.live

import com.myanmar.ledger2d.core.database.ManualWinnerLockEntity
import com.myanmar.ledger2d.core.database.WinningNumberEntity
import com.myanmar.ledger2d.core.domain.validHistoric2D
import com.myanmar.ledger2d.core.model.DrawSession

internal data class CalendarSessionFields(val digit:String?,val set:String?,val value:String?)

/** Past display only. A manual deletion hides the whole session; a corrected
 * result must not display SET/value belonging to a different digit. */
internal fun calendarSessionOverride(digit:String?,set:String?,value:String?,
    winners:List<WinningNumberEntity>,locks:List<ManualWinnerLockEntity>,
    session:DrawSession):CalendarSessionFields {
    val locked=locks.any{it.session==session}
    if(!locked)return CalendarSessionFields(digit,set,value)
    val winner=winners.singleOrNull{it.session==session}?.digit?.takeIf(::validHistoric2D)
    if(winner==null)return CalendarSessionFields(null,null,null)
    return if(winner==digit)CalendarSessionFields(winner,set,value)
        else CalendarSessionFields(winner,null,null)
}
