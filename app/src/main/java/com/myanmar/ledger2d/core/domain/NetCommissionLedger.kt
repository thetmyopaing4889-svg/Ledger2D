package com.myanmar.ledger2d.core.domain

import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate

/** Read-only union of current gross keys and the last confirmed rebate keys.
 * A null current stake means the original entry key no longer exists.
 * A null saved rebate means no confirmation, not proof of payment.
 */
data class NetCommissionLine(
    val agentId: Long,
    val agentName: String,
    val customerId: Long,
    val customerName: String,
    val date: LocalDate,
    val session: DrawSession,
    val grossAmount: Long,
    val currentStake: Long?,
    val currentMaxRate: Int?,
    val savedRebate: Long?,
    val snapshotGross: Long?,
    val snapshotStake: Long?,
    val savedRate: Int?,
    val rebateUpdatedAt: Long?,
) {
    val rebate: Long get() = savedRebate ?: 0L
    val orphan: Boolean get() = currentStake == null
    private val confirmedRebateInvalid: Boolean get() =
        (rebate > 0L || (savedRate ?: 0) > 0) &&
            (orphan || snapshotGross != grossAmount || snapshotStake != currentStake ||
                (currentMaxRate != null && (savedRate ?: 0) > currentMaxRate) ||
                NetCommissionCalculator.netOrNull(grossAmount, rebate) == null)
    // Never show a plausible-looking net amount from a stale rebate snapshot.
    val net: Long? get() = if (confirmedRebateInvalid) null
        else NetCommissionCalculator.netOrNull(grossAmount, rebate)
    val requiresReconciliation: Boolean get() = confirmedRebateInvalid
}

data class NetCommissionTotals(val gross: Long, val rebate: Long, val net: Long?, val conflicts: Int)

data class HomeNetCommissionOverview(
    val morning: Long?,
    val evening: Long?,
    val todayTotal: Long?,
    val toDateTotal: Long?,
)

object NetCommissionLedger {
    fun overview(lines: List<NetCommissionLine>, today: LocalDate): HomeNetCommissionOverview {
        val through = lines.filter { !it.date.isAfter(today) }
        val day = through.filter { it.date == today }
        return HomeNetCommissionOverview(
            totals(day.filter { it.session == DrawSession.MORNING }).net,
            totals(day.filter { it.session == DrawSession.EVENING }).net,
            totals(day).net,
            totals(through).net,
        )
    }

    fun select(lines: List<NetCommissionLine>, range: StatementRange, agentId: Long = -1L,
        session: DrawSession? = null): List<NetCommissionLine> =
        lines.filter { range.contains(it.date) && (agentId == -1L || it.agentId == agentId) &&
            (session == null || it.session == session) }

    fun totals(lines: List<NetCommissionLine>): NetCommissionTotals {
        val gross = lines.fold(0L) { sum, row -> Math.addExact(sum, row.grossAmount) }
        val rebate = lines.fold(0L) { sum, row -> Math.addExact(sum, row.rebate) }
        // Never offset an invalid draw with profit from a different draw.
        val net = if (lines.any { it.net == null }) null else Math.subtractExact(gross, rebate)
        return NetCommissionTotals(gross, rebate, net, lines.count { it.requiresReconciliation })
    }
}
