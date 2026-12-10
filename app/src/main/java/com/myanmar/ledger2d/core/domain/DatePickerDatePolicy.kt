package com.myanmar.ledger2d.core.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Compose Material DatePicker millis are UTC calendar dates, not device-local instants. */
internal object DatePickerDatePolicy {
    fun toPickerMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun fromPickerMillis(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
}
