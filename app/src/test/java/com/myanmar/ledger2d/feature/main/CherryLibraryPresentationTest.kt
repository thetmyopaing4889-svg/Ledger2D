package com.myanmar.ledger2d.feature.main

import org.junit.Assert.*
import org.junit.Test

class CherryLibraryPresentationTest {
    @Test fun realTableColumnsRetainIndependentIdentity() {
        // Plain JVM test: Android org.json is not available in local unit tests.
        val source = TwoDReaderRule("cherry-008","ဇယား",2,"",emptyList(),null)
        val headings = listOf("+7 အသေ","+4 ပတ်သီး","တည်ဘော/ထိပ်စီး","ပျောက်ပြီးပြန်လာ","လိုက်ရမည့်အတွဲ")
        val keys = headings.map { heading ->
            val table = TwoDReaderTable(listOf("ဂဏန်း",heading),emptyList())
            CherryLibraryPresentation.key("category-follow",
                TwoDReaderBookEntry(source,heading,"",table,emptyList()))
        }
        assertEquals(setOf("cherry-008#tail", "cherry-008#fruit", "cherry-008#head",
            "cherry-008#return", "cherry-008#follow"), keys.toSet())
        assertEquals(5, keys.size)
        assertEquals("tail", CherryLibraryPresentation.digitColumn("cut-tail-plus7"))
        assertEquals("fruit", CherryLibraryPresentation.digitColumn("s2-p-7"))
        assertEquals("head", CherryLibraryPresentation.digitColumn("s2-h-1-8"))
        assertEquals("return", CherryLibraryPresentation.digitColumn("s2-return-4"))
        assertEquals("follow", CherryLibraryPresentation.digitColumn("s2-tail6-49"))
        assertEquals("follow", CherryLibraryPresentation.digitColumn("s2-8head"))
        assertNull(CherryLibraryPresentation.digitColumn("unknown"))
    }

    @Test fun confidencePenalizesSmallSamples() {
        assertTrue(CherryLibraryPresentation.wilson(9,10) > CherryLibraryPresentation.wilson(1,1))
        assertTrue(CherryLibraryPresentation.wilson(45,50) > CherryLibraryPresentation.wilson(9,10))
        assertEquals(0.0, CherryLibraryPresentation.wilson(0,0), 0.0)
    }

    @Test fun displayUsesRealZeroDenominatorsAndNeverInventsZeroOverZero() {
        val misses = (0 until 8).map { index ->
            CherryLibrarySuccessEvent(
                com.myanmar.ledger2d.core.model.DrawIdentity(
                    java.time.LocalDate.of(2026,11,1).plusDays(index.toLong()),
                    com.myanmar.ledger2d.core.model.DrawSession.MORNING),
                "00",false,1,setOf(com.myanmar.ledger2d.core.domain.CherryTab.CURRENT))
        }
        val validZero = CherryLibrarySuccessScore("rule",0,8,misses)
        val shown = CherryLibraryPresentation.displayEvidence(validZero,emptyList())
        assertNotNull(shown)
        assertEquals(0,shown!!.correct)
        assertEquals(8,shown.evaluated)
        assertNull(CherryLibraryPresentation.displayEvidence(null,emptyList()))
    }

    @Test fun differentMetricsUseDeclaredOrderRatherThanCrossUnitConfidence() {
        val target=com.myanmar.ledger2d.core.model.DrawIdentity(
            java.time.LocalDate.of(2026,11,23),
            com.myanmar.ledger2d.core.model.DrawSession.MORNING)
        val offered=CherryLibrarySuccessScore("small",1,1,listOf(
            CherryLibrarySuccessEvent(target,"11",true,1,setOf(com.myanmar.ledger2d.core.domain.CherryTab.CURRENT))))
        fun c(id:String,hits:Int,n:Int)=CherryLibrarySourceEvidence.Component(
            id,id,CherryLibrarySourceEvidence.Metric.DRAW,hits,n,0,emptyList())
        val best=CherryLibraryPresentation.rankEvidence(offered,listOf(c("large-raw",45,50)))!!
        assertNull(best.component)
        assertEquals(1,best.correct)
        assertEquals(1,best.evaluated)
        assertEquals(CherryLibraryPresentation.ComparisonGroup.OFFERED_PAIR,best.group)
        assertTrue(CherryLibraryPresentation.wilson(45,50)>
            CherryLibraryPresentation.wilson(1,1))
    }

    @Test fun bornDrawMathAndLifetimeEvidenceHaveIndependentGroupsAndExactProof() {
        fun record(id:String,mode:CherryLibraryArchive.Mode,tab:String,criterion:String,hits:Int,n:Int) =
            CherryLibraryArchive.Record("owner",id,id,mode,tab,criterion,"v",true,
                (0 until n).map { CherryLibraryArchive.Event("day"+it,it<hits) })
        val born=record("s6-04",CherryLibraryArchive.Mode.OFFERED_DRAW,"BORN","PAIR",3,7)
        val life=record("s6-04",CherryLibraryArchive.Mode.OFFERED_BIRTH,"BORN","PAIR",2,2)
        val math=record("LONE:x",CherryLibraryArchive.Mode.OFFERED_DRAW,"MATH","LONE",6,7)
        val mark=CherryLibraryPresentation.displayEvidence(null,emptyList(),listOf(life,born,math))!!
        assertEquals(3,mark.correct)
        assertEquals(7,mark.evaluated)
        assertEquals(CherryLibraryPresentation.ComparisonGroup.OFFERED_PAIR,mark.group)
        assertEquals(born,CherryLibraryPresentation.matchingArchive(mark,listOf(life,born,math)))
        assertEquals(CherryLibraryPresentation.ComparisonGroup.MATH_LONE,
            CherryLibraryPresentation.bestArchiveEvidence(listOf(math))!!.group)
        assertEquals(CherryLibraryPresentation.ComparisonGroup.OFFERED_LIFETIME,
            CherryLibraryPresentation.bestArchiveEvidence(listOf(life))!!.group)
        assertNull(CherryLibraryPresentation.matchingArchive(mark,listOf(life,math)))
    }

    @Test fun sameGroupRanksQualifiedSamplesBeforeOneHit() {
        fun component(id:String,hits:Int,n:Int)=CherryLibrarySourceEvidence.Component(
            id,id,CherryLibrarySourceEvidence.Metric.DRAW,hits,n,0,emptyList())
        val a=CherrySuccessfulShelf.Entry("small",setOf(CherrySuccessfulShelf.Kind.DRAW))
        val b=CherrySuccessfulShelf.Entry("large",setOf(CherrySuccessfulShelf.Kind.DRAW))
        val ranked=CherryLibraryPresentation.ranked(listOf(a,b),emptyMap(),mapOf(
            a.key to listOf(component("x",1,1)),b.key to listOf(component("y",1,3))))
        assertEquals(listOf(b,a),ranked)
    }

    @Test fun differentComponentUnitsAreNotSummed() {
        val metric = CherryLibrarySourceEvidence.Metric.DRAW
        fun c(id: String,hits: Int,n: Int) =
            CherryLibrarySourceEvidence.Component(id,id,metric,hits,n,0,emptyList())
        val rank = CherryLibraryPresentation.rankEvidence(null,listOf(c("small",1,1),c("large",9,10)))!!
        assertEquals("large",rank.component)
        assertEquals(9,rank.correct)
        assertEquals(10,rank.evaluated)
        val week=CherryLibrarySourceEvidence.Component("weekly","weekly",
            CherryLibrarySourceEvidence.Metric.WEEK,0,0,0,emptyList(),true)
        assertNull(CherryLibraryPresentation.rankEvidence(null,listOf(week)))
    }
}
