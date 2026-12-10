package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.core.domain.AgentRatedStake
import com.myanmar.ledger2d.core.domain.AgentSavedCommission
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WeeklyQuickSummaryTest {
    private val date = LocalDate.of(2026, 12, 10)
    private val am = DrawSession.MORNING
    private val pm = DrawSession.EVENING
    private val stakes = listOf(
        AgentRatedStake(1, 10, date, am, "73", 1000, 80),
        AgentRatedStake(1, 10, date, am, "73", 2000, 85),
        AgentRatedStake(1, 10, date, am, "12", 7000, 80),
        AgentRatedStake(2, 10, date, am, "12", 5000, 90),
        AgentRatedStake(1, 11, date, am, "73", 100, 80),
        AgentRatedStake(1, 10, date, pm, "73", 9999, 80),
        AgentRatedStake(1, 10, date.minusDays(1), am, "73", 9999, 80),
    )
    private val commissions = listOf(
        AgentSavedCommission(1, 10, date, am, 1100),
        AgentSavedCommission(2, 10, date, am, 400),
        AgentSavedCommission(1, 11, date, am, 10),
        AgentSavedCommission(1, 12, date, am, 0),
        AgentSavedCommission(1, 10, date, pm, 777),
    )
    private fun build(visible: String?, saved: String?) = buildWeeklyQuickSummary(
        date, am, visible, saved, stakes, commissions,
        mapOf(1L to "A", 2L to "B"), mapOf(10L to "Same", 11L to "Other", 12L to "Empty"),
    )

    @Test fun actualSavedAccountsAndRatesArePreserved() {
        val s = build("73", "73")
        assertEquals(15100L, s.totalStake)
        assertTrue(s.resultKnown)
        assertEquals(listOf(1L, 2L), s.groups.map { it.agentId })
        assertEquals(3, s.groups.sumOf { it.customers.size })
        val a = s.groups[0].customers.first { it.customerId == 10L }
        val b = s.groups[1].customers.single()
        assertEquals(10000L, a.stake)
        assertEquals(1100L, a.grossCommission)
        assertEquals(3000L, a.winningStake!!)
        assertEquals(250000L, a.payout!!)
        assertEquals(5000L, b.stake)
        assertEquals(400L, b.grossCommission)
        assertEquals(0L, b.winningStake!!)
        assertEquals(0L, b.payout!!)
        assertEquals(s.totalStake, s.groups.flatMap { it.customers }.sumOf { it.stake })
    }

    @Test fun pendingClosedHistoryOnlyAndMismatchNeverClaimZeroWinnings() {
        listOf(build(null, null), build(null, "73"), build("73", null), build("73", "12")).forEach { s ->
            assertFalse(s.resultKnown)
            assertEquals(15100L, s.totalStake)
            assertTrue(s.groups.flatMap { it.customers }.all { it.winningStake == null && it.payout == null })
            assertEquals(1510L, s.groups.flatMap { it.customers }.sumOf { it.grossCommission })
        }
    }

    @Test fun emptyDrawShowsZeroTotalWithoutFabricatedCustomerRows() {
        val s = buildWeeklyQuickSummary(date, am, "73", "73", emptyList(), emptyList(), emptyMap(), emptyMap())
        assertEquals(0L, s.totalStake)
        assertTrue(s.groups.isEmpty())
        assertTrue(s.resultKnown)
    }
}
