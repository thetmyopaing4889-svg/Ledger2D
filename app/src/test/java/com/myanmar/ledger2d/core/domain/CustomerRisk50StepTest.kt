package com.myanmar.ledger2d.core.domain

import com.myanmar.ledger2d.core.model.EffectiveLimits
import org.junit.Assert.*
import org.junit.Test

class CustomerRisk50StepTest {
    private val planner = CustomerRiskPlanner(hedgeStep = 50L)
    private fun source(stakes: Map<String, Long>, rate: Long = 80L,
                       payouts: Map<String, Long>? = null) =
        AnalysisCalculator().calculate(stakes, EffectiveLimits(null, emptyMap()),
            emptySet(), rate, payouts)

    private fun verify(source: AnalysisResult, rate: Long, plan: RiskHedgePlan) {
        val amounts = plan.hedges.associate { it.digit to it.amount }
        assertEquals(plan.hedges.size, amounts.size)
        assertTrue(plan.hedges.all { it.amount > 0L && it.amount % 50L == 0L &&
            it.amount <= it.originalStake &&
            it.originalStake == source.scenarios.single { row -> row.digit == it.digit }.stake })
        assertEquals(plan.hedges.sumOf { it.amount }, plan.upstreamTotal)
        assertEquals(source.totalBet, plan.upstreamTotal + plan.keptCash)
        assertTrue(plan.keptCash >= 0L)
        val profits = source.scenarios.map {
            plan.keptCash - it.payout + rate * (amounts[it.digit] ?: 0L)
        }
        assertEquals(profits.maxOrNull()!!, plan.bestProfit)
        assertEquals(profits.minOrNull()!!, plan.worstProfit)
        assertEquals(maxOf(0L, -profits.minOrNull()!!), plan.worstLoss)
        assertEquals(profits.count { it > 0L }, plan.profitableDigits)
        assertEquals(profits.count { it < 0L }, plan.losingDigits)
        assertEquals(profits.count { it == 0L }, plan.breakEvenDigits)
    }

    @Test fun normalPlansRoundPerDigitAndKeepActualCash() {
        val raw = source(mapOf("01" to 500L, "02" to 1441L, "03" to 1245L,
            "04" to 2356L, "05" to 501L, "06" to 549L, "07" to 550L,
            "08" to 551L, "09" to 600L, "10" to 500L))
        val old = CustomerRiskPlanner().calculate(raw, 80L)
        val decision = planner.calculate(raw, 80L)
        assertEquals(old.baseline, decision.baseline)
        val balance = decision.plans.single { it.id == "balance" }
        assertEquals(mapOf("02" to 950L, "03" to 750L, "04" to 1900L,
            "05" to 50L, "06" to 50L, "07" to 50L, "08" to 100L,
            "09" to 100L), balance.hedges.associate { it.digit to it.amount })
        decision.plans.forEach { verify(raw, 80L, it) }
        assertEquals(decision.plans.size, decision.plans.map { it.hedges }.distinct().size)
    }

    @Test fun smallOddStakesCannotBeRoundedBeyondOriginal() {
        val raw = source(mapOf("00" to 49L, "01" to 51L, "02" to 101L))
        val decision = planner.calculate(raw, 80L)
        decision.plans.forEach { verify(raw, 80L, it) }
        assertTrue(decision.plans.all { p -> p.hedges.none { it.digit == "00" } })
        assertEquals(201L, raw.totalBet)
    }

    @Test fun mixedHistoricalRatesAndBudgetRecalculateActualMoney() {
        val raw = source(mapOf("33" to 3000L), 80L, mapOf("33" to 250000L))
        val plan = planner.planForLossBudget(raw, 80L, 11000L)!!
        verify(raw, 80L, plan)
        assertEquals(3000L, plan.upstreamTotal)
        assertEquals(10000L, plan.worstLoss)
        assertNull(planner.planForLossBudget(raw, 80L, 9999L))
    }

    @Test fun guaranteeIsRecheckedAfterQuantization() {
        val raw = source((0..80).associate { it.toString().padStart(2, '0') to
            if (it == 80) 3000L else 1000L })
        val g = planner.calculate(raw, 80L).guaranteedPlan!!
        verify(raw, 80L, g)
        assertEquals(100, g.profitableDigits)
        assertTrue(g.worstProfit > 0L)
        assertEquals(2000L, g.upstreamTotal)
        val no = source((0..79).associate { it.toString().padStart(2, '0') to 1000L })
        assertNull(planner.calculate(no, 80L).guaranteedPlan)
        assertTrue(planner.calculate(raw, 0L).plans.isEmpty())
        assertTrue(planner.calculate(source(emptyMap()), 80L).plans.isEmpty())
    }

    @Test fun smallGridMatchesExhaustiveOracleForBudgetAndGuarantee() {
        for (a in listOf(49L, 50L, 51L, 100L, 149L, 150L)) {
            for (b in listOf(49L, 50L, 99L, 100L, 150L)) {
                for (rate in listOf(1L, 2L, 3L, 5L)) {
                    for (ra in listOf(1L, 2L, 5L)) for (rb in listOf(1L, 3L)) {
                        val raw = source(mapOf("00" to a, "01" to b), rate,
                            mapOf("00" to a * ra, "01" to b * rb))
                        val legal = (0L..(a / 50L)).flatMap { x ->
                            (0L..(b / 50L)).map { y ->
                                val cost = 50L * (x + y)
                                val kept = a + b - cost
                                val worst = minOf(kept, kept - a * ra + rate * x * 50L,
                                    kept - b * rb + rate * y * 50L)
                                cost to worst
                            }
                        }
                        for (budget in listOf(0L, 1L, 49L, 50L, 100L, 300L)) {
                            val expected = legal.filter { maxOf(0L, -it.second) <= budget }
                                .minWithOrNull(compareBy<Pair<Long, Long>> { it.first }
                                    .thenBy { maxOf(0L, -it.second) })
                            val actual = planner.planForLossBudget(raw, rate, budget)
                            assertEquals(expected == null, actual == null)
                            if (expected != null && actual != null) {
                                verify(raw, rate, actual)
                                assertEquals(expected.first, actual.upstreamTotal)
                                assertEquals(maxOf(0L, -expected.second), actual.worstLoss)
                            }
                        }
                        val expected = legal.filter { it.second > 0L }
                            .minWithOrNull(compareBy<Pair<Long, Long>> { it.first }.thenByDescending { it.second })
                        val actual = planner.calculate(raw, rate).guaranteedPlan
                        assertEquals(expected == null, actual == null)
                        if (expected != null && actual != null) {
                            verify(raw, rate, actual)
                            assertEquals(expected.first, actual.upstreamTotal)
                            assertEquals(expected.second, actual.worstProfit)
                        }
                    }
                }
            }
        }
    }
}
