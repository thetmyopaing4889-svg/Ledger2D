package com.myanmar.ledger2d.feature.live

import com.myanmar.ledger2d.core.database.HistoryResultEntity
import com.myanmar.ledger2d.core.database.LiveDailyResultEntity
import com.myanmar.ledger2d.core.repository.MissingHistoryPolicy
import java.time.LocalDate

/** Display-only fallback. Never modifies Room, timestamps, or live state. */
internal fun priorCalendarDaily(row:LiveDailyResultEntity,archive:HistoryResultEntity?,today:LocalDate):LiveDailyResultEntity {
    if(!row.date.isBefore(today))return row
    return MissingHistoryPolicy.fill(row,archive,row.date,row.updatedAt)?:row
}
