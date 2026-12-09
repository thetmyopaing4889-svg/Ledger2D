package com.myanmar.ledger2d.core.domain

import com.myanmar.ledger2d.core.model.DrawSession
import java.math.BigInteger
import java.time.LocalDate

data class RebateDrawKey(val agentId: Long, val customerId: Long, val date: LocalDate, val session: DrawSession)

data class RebateDrawBasis(
    val key: RebateDrawKey,
    val stake: Long,
    val earnedCommission: Long,
    val maxRateBasisPoints: Int,
) {
    init {
        require(key.agentId > 0 && key.customerId > 0)
        require(stake >= 0 && earnedCommission >= 0 && maxRateBasisPoints in 0..10000)
    }
}

data class RebateAllocation(val basis: RebateDrawBasis, val rateBasisPoints: Int, val amount: Long)

/** Independent of the existing gross commission calculator. Allocate the
 * existing JPEG period-level HALF_UP total without exceeding any draw's
 * saved commission. Stable tie order makes repeated exports deterministic.
 */
object NetCommissionCalculator {
    private val divisor = BigInteger.valueOf(10000)
    private val half = BigInteger.valueOf(5000)

    // BigInteger.longValueExact is API 31; preserve exact overflow checking on API 26+.
    private fun BigInteger.checkedLong(): Long {
        if (bitLength() > 63) throw ArithmeticException("Amount exceeds Long range")
        return toLong()
    }

    fun allocate(draws: List<RebateDrawBasis>, rateBasisPoints: Int): List<RebateAllocation> {
        require(draws.isNotEmpty())
        require(draws.map { it.key }.distinct().size == draws.size)
        require(draws.map { it.key.customerId }.distinct().size == 1)
        require(rateBasisPoints in 0..draws.minOf { it.maxRateBasisPoints })
        val ordered = draws.sortedWith(compareBy<RebateDrawBasis> { it.key.date }
            .thenBy { it.key.session.ordinal }.thenBy { it.key.agentId }.thenBy { it.key.customerId })
        val exact = ordered.map { BigInteger.valueOf(it.stake).multiply(BigInteger.valueOf(rateBasisPoints.toLong())) }
        val parts = exact.map { it.divideAndRemainder(divisor) }
        val amounts = parts.map { it[0].checkedLong() }.toMutableList()
        require(ordered.indices.all { amounts[it] <= ordered[it].earnedCommission })
        val target = exact.fold(BigInteger.ZERO, BigInteger::add).add(half).divide(divisor).checkedLong()
        var remainder = Math.subtractExact(target, amounts.fold(0L) { sum, a -> Math.addExact(sum, a) })
        val eligible = ordered.indices.filter {
            parts[it][1].signum() > 0 && amounts[it] < ordered[it].earnedCommission
        }.sortedWith(compareByDescending<Int> { parts[it][1] }.thenBy { it })
        require(remainder <= eligible.size.toLong()) { "Rounded rebate exceeds available commission" }
        for (index in eligible) {
            if (remainder == 0L) break
            amounts[index] = Math.addExact(amounts[index], 1)
            remainder--
        }
        check(remainder == 0L)
        return ordered.mapIndexed { index, basis -> RebateAllocation(basis, rateBasisPoints, amounts[index]) }
    }

    /** A prior confirmed rebate may outlive a corrected/deleted bet. Do not
     * clamp, rewrite or hide it: null indicates reconciliation is required.
     */
    fun netOrNull(earned: Long, rebate: Long): Long? {
        require(earned >= 0 && rebate >= 0)
        return if (rebate > earned) null else Math.subtractExact(earned, rebate)
    }
}
