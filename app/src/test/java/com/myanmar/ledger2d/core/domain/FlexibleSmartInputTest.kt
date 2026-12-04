package com.myanmar.ledger2d.core.domain

import org.junit.Assert.*
import org.junit.Test

class FlexibleSmartInputTest {
    private val engine=BetExpansionEngine()
    private fun good(raw:String):SmartParseResult = engine.smartExpand(raw).also{
        assertFalse("$raw: ${it.lines}",it.hasErrors)
    }
    @Test fun approvedNumericSyntax(){
        listOf("10 20 30 1000","10/20/30.1000","10,20,30=1000").forEach{
            assertEquals(3000L,good(it).total)
        }
        assertEquals(6000L,good("12-23/3000").total)
        assertEquals(1000L,good("１２×１，０００").total)
        assertEquals(1000L,good("၁၂\u00a0၁၀၀၀").total)
    }
    @Test fun fixedGroupsAndSourceGroups(){
        assertEquals(50000L,good("မမ/စုံစုံ 1000").total)
        listOf("ပါဝါ.ညီကို 3000","ပါဝါ/ညီကို 3000","ပါဝါ ညီကို 3000").forEach{
            assertEquals(90000L,good(it).total)
        }
        assertEquals(30000L,good("ပါဝါ/နက္ခတ်/အပူး 1000").total)
        assertEquals(75000L,good("မမ စုံစုံ စုံမ 1000").total)
        assertEquals(20000L,good("8ထိပ်/9ပိတ် 1000").total)
        assertEquals(38000L,good("3ပါ/5ပါ 1000").total)
        assertEquals(12000L,good("123ခွေ/456ခွေ 1000").total)
        assertEquals(86000L,good("၁၂၃၅ ခွေ ၃၀၀၀\n၈ထိပ်၄၀၀၀\n၉ပိတ်၁၀၀၀").total)
    }
    @Test fun independentlyPricedClauses(){
        listOf("12=1000 23=2000","12 1000 23 2000","12.1000 23.2000").forEach{
            assertEquals(3000L,good(it).total)
        }
        assertEquals(6000L,good("12R1000 23R2000").total)
        assertEquals(50000L,good("ပါဝါ1000 ညီကို2000").total)
        assertEquals(50000L,good("8ထိပ်4000 9ပိတ်1000").total)
        assertEquals(70L,good("12=20 30=50").total)
    }
    @Test fun amountsAndDoublesRemainDistinct(){
        assertEquals(1500L,good("12=1.5k").total)
        assertEquals(1000L,good("12=တစ်ထောင်").total)
        assertEquals(3000L,good("12=1000+2000").total)
        assertEquals(10000L,good("အပူးစုံ1000").total)
        assertEquals(5000L,good("စုံပူး1000").total)
        assertEquals(5000L,good("မပူး1000").total)
        assertEquals(9000L,good("123ခွေပူး1000").total)
        assertEquals(19000L,good("123ခွေပူး/အပူး1000").total)
        assertEquals(2000L,good("123ခွေပူး/အပူး1000").bets.single{it.digit=="11"}.amount)
        assertEquals(2000L,good("11R1000").total)
        assertEquals(10000L,good("8ထိပ်စီး1000").total)
        assertEquals(20000L,good("ညီအစ်ကို1000").total)
    }
    @Test fun totalsAndOriginalPhysicalLine(){
        assertEquals(1000L,good("အမည်: test\n\n12=1000\nစုစုပေါင်း 1,000").total)
        val total=engine.smartExpand("12=1000\nစုစုပေါင်း 2000")
        assertTrue(total.hasErrors)
        assertEquals(2,total.lines.last().sourceLine)
        val malformed=engine.smartExpand("12=1000\n\nwrong\n23=2000")
        assertTrue(malformed.hasErrors)
        assertEquals(listOf(3),malformed.lines.filter{it.result is ParseResult.Error}.map{it.sourceLine})
    }
    @Test fun rejectsMalformedAndAmbiguous(){
        listOf("12=0","12=-1000","12=1.0001k","12=1000+-2000",
            "12 10.5","12 1000,,23 2000","334ခွေပူး1000","123ခွေပူးxyz1000","12=1000 unknown",
            "12=9999999999999999999999","12=1000\nစုစုပေါင်း xyz").forEach{
            assertTrue(it,engine.smartExpand(it).hasErrors)
        }
    }
}
