package com.myanmar.ledger2d.core.domain

import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class NetCommissionCalculatorTest {
    private fun basis(day: Int=1, stake:Long=804600, earned:Long=120690, cap:Int=1500) =
        RebateDrawBasis(RebateDrawKey(1,2,LocalDate.of(2026,12,day),DrawSession.MORNING),stake,earned,cap)

    @Test fun ratesAndMoneyCap() {
        val d=listOf(basis())
        assertEquals(40230L,NetCommissionCalculator.allocate(d,500).single().amount)
        assertEquals(48276L,NetCommissionCalculator.allocate(d,600).single().amount)
        assertEquals(0L,NetCommissionCalculator.allocate(d,0).single().amount)
        assertEquals(120690L,NetCommissionCalculator.allocate(d,1500).single().amount)
        assertThrows(IllegalArgumentException::class.java) { NetCommissionCalculator.allocate(d,1501) }
        assertEquals(80460L,NetCommissionCalculator.netOrNull(120690,40230)!!)
        assertNull(NetCommissionCalculator.netOrNull(5000,6000))
    }

    @Test fun periodRoundingStableAndBounded() {
        val d=listOf(basis(2,10,1,1000),basis(1,10,1,1000))
        val allocated=NetCommissionCalculator.allocate(d,500)
        assertEquals(listOf(1L,0L),allocated.map { it.amount })
        assertEquals(allocated,NetCommissionCalculator.allocate(d.reversed(),500))
        assertThrows(IllegalArgumentException::class.java) {
            NetCommissionCalculator.allocate(listOf(basis(1,10,0,500)),500)
        }
    }

    @Test fun exactLongBoundaryAndOverflow() {
        val max = Long.MAX_VALUE
        val full = basis(stake=max, earned=max, cap=10000)
        assertEquals(max, NetCommissionCalculator.allocate(listOf(full),10000).single().amount)
        assertEquals(4611686018427387904L,
            NetCommissionCalculator.allocate(listOf(full),5000).single().amount)
        assertThrows(ArithmeticException::class.java) {
            NetCommissionCalculator.allocate(listOf(full, basis(2,1,1,10000)),10000)
        }
        assertEquals(0L,NetCommissionCalculator.allocate(listOf(full),0).single().amount)
    }

    @Test fun mixedHistoricalRateAndDuplicateKeyRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            NetCommissionCalculator.allocate(listOf(basis(),basis(2,10000,300,300)),500)
        }
        assertThrows(IllegalArgumentException::class.java) {
            NetCommissionCalculator.allocate(listOf(basis(),basis()),500)
        }
    }
}
