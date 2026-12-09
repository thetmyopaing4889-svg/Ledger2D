package com.myanmar.ledger2d.core.domain

import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class NetCommissionLedgerTest {
    private val date = LocalDate.of(2026, 12, 1)

    private fun row(
        gross: Long = 15000,
        stake: Long? = 100000,
        maxRate: Int? = 1500,
        rebate: Long? = 5000,
        snapshotGross: Long? = 15000,
        snapshotStake: Long? = 100000,
        savedRate: Int? = 500,
    ) = NetCommissionLine(
        agentId = 1, agentName = "Agent", customerId = 2, customerName = "Customer",
        date = date, session = DrawSession.MORNING, grossAmount = gross,
        currentStake = stake, currentMaxRate = maxRate, savedRebate = rebate,
        snapshotGross = snapshotGross, snapshotStake = snapshotStake,
        savedRate = savedRate, rebateUpdatedAt = 1,
    )

    @Test fun confirmedMatchingSnapshotShowsNet() {
        val line = row()
        assertEquals(10000L, line.net)
        assertFalse(line.requiresReconciliation)
        assertEquals(10000L, NetCommissionLedger.totals(listOf(line)).net)
    }

    @Test fun changedGrossOrStakeInvalidatesNetEvenWhenSubtractionStillFits() {
        val changedGross = row(gross = 14000)
        assertNull(changedGross.net)
        assertTrue(changedGross.requiresReconciliation)
        val changedStake = row(stake = 99000)
        assertNull(changedStake.net)
        assertTrue(changedStake.requiresReconciliation)
        assertNull(NetCommissionLedger.totals(listOf(changedGross)).net)
    }

    @Test fun removedEntryOrExcessRateNeverProducesNet() {
        val orphan = row(stake = null, maxRate = null)
        assertNull(orphan.net)
        assertTrue(orphan.requiresReconciliation)
        val excessiveRate = row(maxRate = 400)
        assertNull(excessiveRate.net)
        assertTrue(excessiveRate.requiresReconciliation)
    }

    @Test fun noConfirmationOrExplicitZeroDoesNotBlockGrossAsNet() {
        val untouched = row(rebate = null, snapshotGross = null, snapshotStake = null, savedRate = null)
        assertEquals(15000L, untouched.net)
        assertFalse(untouched.requiresReconciliation)
        val cancelled = row(rebate = 0, snapshotGross = 1000, snapshotStake = 1, savedRate = 0)
        assertEquals(15000L, cancelled.net)
        assertFalse(cancelled.requiresReconciliation)
    }

    @Test fun homeOverviewUsesIndependentSessionAndCumulativeScopes() {
        val am = row()
        val pm = row().copy(session = DrawSession.EVENING)
        val prior = row().copy(date = date.minusDays(1))
        val future = row().copy(date = date.plusDays(1))
        assertEquals(HomeNetCommissionOverview(10000, 10000, 20000, 30000),
            NetCommissionLedger.overview(listOf(am, pm, prior, future), date))
        val invalidPrior = prior.copy(grossAmount = 14000)
        assertEquals(HomeNetCommissionOverview(10000, 10000, 20000, null),
            NetCommissionLedger.overview(listOf(am, pm, invalidPrior), date))
        val invalidAm = am.copy(grossAmount = 14000)
        assertEquals(HomeNetCommissionOverview(null, 10000, null, null),
            NetCommissionLedger.overview(listOf(invalidAm, pm), date))
        assertEquals(HomeNetCommissionOverview(0, 0, 0, 0),
            NetCommissionLedger.overview(emptyList(), date))
    }

    @Test fun totalsDoNotHideOneInvalidDrawBehindOtherValidDraws() {
        val good = row()
        val bad = row(gross = 14000).copy(session = DrawSession.EVENING)
        val totals = NetCommissionLedger.totals(listOf(good, bad))
        assertEquals(29000L, totals.gross)
        assertEquals(10000L, totals.rebate)
        assertNull(totals.net)
        assertEquals(1, totals.conflicts)
    }
}
