package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CherryPageUsageTest {
    private val day=LocalDate.parse("2026-01-01")
    private val am=DrawSession.MORNING
    private val selected=CherryPage(CherryScreen.History,17,23,day,am)
    @Test fun contextUsesTypedIdsAndNeedsActualText(){
        assertEquals("မေးမယ်",cherryQuestion(" မေးမယ် ",null))
        assertEquals("",cherryQuestion(" ",selected))
        val question=cherryQuestion("ဒီပွဲ",selected)
        for(detail in listOf("ဒီပွဲ","ဒိုင် #17","ထိုးသား #23","2026-01-01","မနက်ပွဲ"))assertTrue(question.contains(detail))
        assertFalse(question.contains("ညနေပွဲ"))
    }
    @Test fun noImplicitAllSelectionOrInvalidRange(){
        assertFalse(CherryPage(CherryScreen.Ledger).valid())
        assertFalse(CherryPage(CherryScreen.History,1,0,day,am).valid())
        assertFalse(CherryPage(CherryScreen.History,1,2,day).valid())
        assertFalse(CherryPage(CherryScreen.History,-1,3,day,am).valid())
        assertFalse(CherryPage(CherryScreen.Statement,1,date=day,end=day.minusDays(1)).valid())
        assertFalse(CherryPage(CherryScreen.Agent,-1).valid())
        assertFalse(CherryPage(CherryScreen.Customers,1).valid())
    }
    @Test fun explicitAllAndBothDrawsHaveDistinctLabels(){
        val page=CherryPage(CherryScreen.Report,11,-1,day,null,day.plusDays(4))
        assertTrue(page.valid())
        assertTrue(page.description().contains("ထိုးသားအားလုံး"))
        assertTrue(page.description().contains("နှစ်ပွဲလုံး"))
        assertTrue(page.description().contains("2026-01-05"))
        assertTrue(CherryPage(CherryScreen.Total,-1,date=day,session=am).description().contains("ဒိုင်အားလုံး"))
    }
    @Test fun rejectsWrongParentAndStaleSelection(){
        assertTrue(selected.matches(17,23,17))
        assertFalse(selected.matches(17,23,19))
        assertFalse(selected.matches(17,null,null))
        assertFalse(selected.matches(null,23,17))
        assertFalse(selected.matches(17,24,17))
    }
    @Test fun pageHandoffIsConsumedOnce(){
        val origin=CherryOrigin()
        origin.page=selected
        assertSame(selected,origin.takePage())
        assertNull(origin.takePage())
    }
    private fun sample(source:String,segment:Int=1,attempt:Int=1)=CherryEvent("usage",provider=source,
        usageStatus="actual",inputTokens=450,outputTokens=0,cachedInputTokens=115,segment=segment,attempt=attempt)
    @Test fun separatesProvidersContinuationAndDeduplicatesReceipts(){
        val gemma=sample("cloudflare")
        val first=CherryUsageView().observe(gemma,1).observe(gemma,2)
            .observe(sample("groq"),3).observe(sample("groq",2),4)
        assertEquals(450L,first.gemma.known.sumOf{it.input})
        assertNull(first.gemma.known.single().cached)
        assertEquals(900L,first.groq.known.sumOf{it.input})
        assertEquals(230L,first.groq.known.sumOf{it.cached!!})
        assertEquals(0L,first.groq.known.first().output)
        assertFalse(first.groq.unknown)
    }
    @Test fun missingMalformedOrInterruptedDataIsNotZero(){
        val route=CherryEvent("route",provider="groq",segment=1,attempt=1,routePhase="attempt")
        val state=CherryUsageView().observe(route,1)
        assertTrue(state.groq.unknown)
        assertTrue(state.groq.known.isEmpty())
        assertTrue(state.observe(sample("groq").copy(inputTokens=Long.MAX_VALUE),3).groq.unknown)
        assertTrue(state.observe(sample("groq").copy(usageStatus="unknown"),4).groq.unknown)
        assertNull(state.observe(sample("groq").copy(cachedInputTokens=451),5).groq.known.single().cached)
        assertEquals(state,state.observe(sample("fake"),6))
        assertNull(state.gemma.observedAt)
    }
    @Test fun fallbackRateLimitBelongsToSource(){
        val event=CherryEvent("route",provider="cloudflare",from="groq",routePhase="fallback",
            reason="rate_limited",retryMs=5000)
        val r=CherryUsageView().observe(event,10)
        assertTrue(r.groq.limited)
        assertEquals(5000L,r.groq.retryMs)
        assertNull(r.gemma.observedAt)
        assertNull(r.observe(event.copy(retryMs=Long.MAX_VALUE),11).groq.retryMs)
    }
}
