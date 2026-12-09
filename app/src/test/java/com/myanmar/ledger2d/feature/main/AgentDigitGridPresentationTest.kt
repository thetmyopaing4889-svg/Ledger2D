package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.core.domain.AgentDigitLine
import com.myanmar.ledger2d.core.domain.AgentDigitGroup
import com.myanmar.ledger2d.core.domain.AgentDigitTotalsAggregator
import com.myanmar.ledger2d.core.domain.DigitViewFilter
import com.myanmar.ledger2d.core.domain.DigitViewSort
import org.junit.Assert.*
import org.junit.Test

class AgentDigitGridPresentationTest {
    private val a = listOf(AgentDigitLine("00", 6000, 900), AgentDigitLine("33", 1000, 0))
    private fun view(rows: List<AgentDigitLine>, filter: DigitViewFilter = DigitViewFilter.ALL, search: String = "") =
        agentDigitGridRows(rows, filter, DigitViewSort.STAKE_DESC, search)

    @Test fun gridCompletesHundredWithoutInventingMoney() {
        val rows = view(a)
        assertEquals(100, rows.size)
        assertEquals("00", rows.first().digit)
        assertEquals("99", rows.last().digit)
        assertEquals(7000L, rows.sumOf { it.stake })
        assertEquals(900L, rows.sumOf { it.netCommission })
        assertEquals("6,000" to "(900)", agentDigitAmountParts(rows.first()))
        assertEquals("1,000" to "(0)", agentDigitAmountParts(rows[33]))
        assertNull(agentDigitAmountParts(rows[1]))
        assertEquals(98, view(a, DigitViewFilter.EMPTY).size)
        assertEquals(listOf("00", "33"), view(a, DigitViewFilter.STAKED).map { it.digit })
        assertEquals(listOf("33"), view(a, search = "၃၃").map { it.digit })
        assertEquals(100, view(emptyList()).size)
    }

    @Test fun combinedGridUsesExistingSavedAmountsAndPreservesGroupIsolation() {
        val b = listOf(AgentDigitLine("00", 3000, 47), AgentDigitLine("99", 2000, 11))
        val combined = AgentDigitTotalsAggregator.combine(listOf(AgentDigitGroup(1, "a", a), AgentDigitGroup(2, "b", b)))
        assertEquals("9,000" to "(947)", agentDigitAmountParts(view(combined).first()))
        assertEquals("6,000" to "(900)", agentDigitAmountParts(view(a).first()))
        assertEquals(12000L, view(combined).sumOf { it.stake })
        assertEquals(958L, view(combined).sumOf { it.netCommission })
        assertEquals("1,234,567" to "(123,456)", agentDigitAmountParts(AgentDigitLine("12", 1234567, 123456)))
    }
}
