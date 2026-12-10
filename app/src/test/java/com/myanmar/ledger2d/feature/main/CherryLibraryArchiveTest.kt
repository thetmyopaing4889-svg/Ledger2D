package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawIdentity
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class CherryLibraryArchiveTest {
    private val date=LocalDate.of(2026,11,23)
    private val target=DrawIdentity(date,DrawSession.EVENING)
    private val time=date.atTime(15,0).atZone(ZoneId.of("Asia/Yangon")).toInstant().toEpochMilli()
    private val v=CherrySuccessEngine.CURRENT_RULE_VERSION
    private fun pair(id:String,tab:CherryTab,n:String,slots:List<DrawIdentity> = emptyList()) =
        CherrySuccessRule(id,id,tab,CherrySuccessCriterion.PAIR,listOf(n),eligibleSlots=slots)

    @Test fun exactSourcesMathUnknownCutsAndMissesAllRetained() {
        val current=pair("s2-p-1",CherryTab.CURRENT,"14")
        val unknown=pair("unknown-current",CherryTab.CURRENT,"11")
        val math=CherrySuccessRule("LONE:test","လုံးပိုင်",CherryTab.MATH,CherrySuccessCriterion.LONE,listOf("1"))
        val cut=CherryCutEvidence("cut-double-digit","cut",listOf("14"),target,"detail")
        val snapshot=CherrySuccessSnapshot(target,time,listOf(current,unknown,math),v,
            rawRules=listOf(current,unknown),cutRules=listOf(cut))
        val draws=CherrySuccessEngine.completed(listOf(snapshot),mapOf(target to "14"))
        val index=CherryLibraryArchive.build(draws,setOf("cherry-008#fruit"))
        val linked=index.getValue("cherry-008#fruit")
        assertEquals(setOf(CherryLibraryArchive.Mode.OFFERED_DRAW,CherryLibraryArchive.Mode.RAW_DRAW),linked.map{it.mode}.toSet())
        assertTrue(linked.all{it.correct==1&&it.evaluated==1})
        assertEquals(0,index.getValue("engine:CURRENT:unknown-current").first().correct)
        assertEquals(1,index.getValue("engine:MATH:LONE:test").single().correct)
        assertEquals(0,index.getValue("engine:CUT:cut-double-digit").single().correct)
        assertEquals(listOf("engine:MATH:LONE:test"),CherryLibraryArchive.successfulExtras(index).map{it.first})
    }

    @Test fun presentationWindowUsesPeriodDrawsAndCompleteLifetimeRecords() {
        fun rec(mode:CherryLibraryArchive.Mode,id:String) =
            CherryLibraryArchive.Record("owner",id,id,mode,"CURRENT","PAIR",v,true,
                listOf(CherryLibraryArchive.Event("2026-11-23",true)))
        val period=mapOf("owner" to listOf(
            rec(CherryLibraryArchive.Mode.OFFERED_DRAW,"current"),
            rec(CherryLibraryArchive.Mode.CUT_DRAW,"cut"),
            rec(CherryLibraryArchive.Mode.OFFERED_BIRTH,"recent-birth")))
        val all=mapOf("owner" to listOf(
            rec(CherryLibraryArchive.Mode.OFFERED_DRAW,"old-current"),
            rec(CherryLibraryArchive.Mode.OFFERED_BIRTH,"all-birth"),
            rec(CherryLibraryArchive.Mode.OFFERED_WEEK,"weekly")))
        val merged=CherryLibraryArchive.mergeForPresentation(period,all).getValue("owner")
        assertEquals(setOf("current","cut","all-birth","weekly"),merged.map{it.id}.toSet())
    }

    @Test fun bornDrawChecksAreLinkedAndEachInstanceRetainsItsOwnOutcome() {
        val hit=pair("s6-04@2026-11-23-MORNING",CherryTab.BORN,"14",listOf(target))
        val miss=pair("s6-04@2026-11-20-EVENING",CherryTab.BORN,"11",listOf(target))
        val snapshot=CherrySuccessSnapshot(target,time,listOf(hit,miss),v,rawRules=listOf(hit,miss))
        val draws=CherrySuccessEngine.completed(listOf(snapshot),mapOf(target to "14"))
        val records=CherryLibraryArchive.build(draws,setOf("cherry-033")).getValue("cherry-033")
        val offered=records.single { it.mode==CherryLibraryArchive.Mode.OFFERED_DRAW }
        assertEquals(1,offered.correct)
        assertEquals(1,offered.evaluated)
        assertTrue(offered.events.single().detail.contains(hit.id+" • မှန်"))
        assertTrue(offered.events.single().detail.contains(miss.id+" • လွဲ"))
        assertEquals(CherrySuccessfulShelf.Kind.OFFERED,CherryLibraryArchive.sourceKind(offered))
        val mark=CherryLibraryPresentation.displayEvidence(null,emptyList(),records)!!
        assertEquals(offered,CherryLibraryPresentation.matchingArchive(mark,records))
    }

    @Test fun weeklyCoverageOnlyExtrasRemainVisibleWithoutFakeRate() {
        val weekly=CherryLibraryArchive.Record("engine:BORN:weekly","weekly","weekly",
            CherryLibraryArchive.Mode.OFFERED_WEEK,"BORN","PAIR",v,true,
            listOf(CherryLibraryArchive.Event("2026-11-23",null,coverage="2/2",targetMet=true)))
        assertEquals(listOf(weekly.owner),CherryLibraryArchive.successfulExtras(
            mapOf(weekly.owner to listOf(weekly))).map{it.first})
        assertNull(CherryLibraryPresentation.bestArchiveEvidence(listOf(weekly)))
    }

    @Test fun legacyDoesNotBecomeCurrentSourceAndMissingBirthIsNotMiss() {
        val birth=pair("s6-04@2026-11-23-MORNING",CherryTab.BORN,"11",
            listOf(target,DrawIdentity(date.plusDays(1),DrawSession.MORNING)))
        val snapshot=CherrySuccessSnapshot(target,time,listOf(birth),v,rawRules=listOf(birth))
        val draws=CherrySuccessEngine.completed(listOf(snapshot),mapOf(target to "14"))
        val records=CherryLibraryArchive.build(draws,setOf("cherry-033")).getValue("cherry-033")
        val lifetime=records.filter{it.mode==CherryLibraryArchive.Mode.OFFERED_BIRTH || it.mode==CherryLibraryArchive.Mode.RAW_BIRTH}
        assertEquals(2,lifetime.size)
        assertTrue(lifetime.all{it.evaluated==0 && it.events.single().status==null})
        assertEquals("legacy:old:CURRENT:s2-p-1",CherryLibraryArchive.owner("s2-p-1","CURRENT","old",setOf("cherry-008#fruit")))
    }
}
