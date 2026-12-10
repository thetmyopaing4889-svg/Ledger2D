package com.myanmar.ledger2d.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class DatePickerDatePolicyTest {
    @Test fun mapsCalendarDateToUtcMidnightAndBack() {
        val date = LocalDate.of(2026, 12, 10)
        val expected = Instant.parse("2026-12-10T00:00:00Z").toEpochMilli()

        assertEquals(expected, DatePickerDatePolicy.toPickerMillis(date))
        assertEquals(date, DatePickerDatePolicy.fromPickerMillis(expected))
    }

    @Test fun roundTripsMonthAndYearBoundaries() {
        listOf(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 2, 28),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 1, 1),
        ).forEach { date ->
            assertEquals(date, DatePickerDatePolicy.fromPickerMillis(
                DatePickerDatePolicy.toPickerMillis(date),
            ))
        }
    }
}
