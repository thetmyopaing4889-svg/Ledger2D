package com.myanmar.ledger2d.feature.cherryai

import org.junit.Assert.*
import org.junit.Test

class CherryDiagnosticTest {
    @Test fun completeReceiptOnlyContainsObservations() {
        val d=CherryDiagnostic(1000,"auto",false)
        d.observe(CherryEvent("request",requestId="id-1"),1010)
        d.observe(CherryEvent("route",provider="cloudflare",model="gemma"),1100)
        d.observe(CherryEvent("search",provider="cloudflare",model="gemma",round=1,documents=listOf("history-recovery")),1200)
        d.observe(CherryEvent("usage",provider="cloudflare",model="gemma",usageStatus="actual",inputTokens=100,outputTokens=22),1300)
        d.observe(CherryEvent("text",text="PRIVATE ANSWER",provider="cloudflare",model="gemma"),1500)
        d.observe(CherryEvent("finish",provider="cloudflare",model="gemma",reason="stop"),1700)
        val r=d.receipt("complete",1800)
        assertTrue(r.contains("500 ms"));assertTrue(r.contains("800 ms"))
        assertTrue(r.contains("history-recovery"));assertTrue(r.contains("input 100 / output 22"))
        assertTrue(r.contains("Partial output: no"));assertFalse(r.contains("PRIVATE ANSWER"))
    }
    @Test fun earlyErrorFallbackAndUnknownUsageAreNotInvented() {
        val d=CherryDiagnostic(10,"gemma",true)
        d.observe(CherryEvent("request",requestId="id-2"),11)
        d.observe(CherryEvent("route",provider="groq",model="gpt-oss",from="cloudflare",reason="rate_limited"),15)
        d.observe(CherryEvent("usage",provider="groq",model="gpt-oss",usageStatus="unknown"),30)
        val r=d.receipt("failed",50,"interrupted_stream")
        assertTrue(r.contains("Fallback: cloudflare → groq (rate_limited)"))
        assertTrue(r.contains("groq: unknown"));assertTrue(r.contains("not received"))
        assertTrue(r.contains("Partial output: no"));assertTrue(r.contains("interrupted_stream"))
    }
    @Test fun canceledPartialRetainsOnlyTimingAndStatus() {
        val d=CherryDiagnostic(1,"auto",false)
        d.observe(CherryEvent("text",text="partial private answer"),4)
        val r=d.receipt("canceled",13,"client_canceled")
        assertTrue(r.contains("Partial output: yes"));assertFalse(r.contains("partial private answer"))
    }

    @Test fun blockedAttemptShowsContextWithoutNetworkOrPrompt() {
        val d=CherryDiagnostic(100,"auto",false,6000,6000,
            CherryDiagnostic.ContextInfo(18,5900,true,2,100,42,false),"preview-5")
        d.observe(CherryEvent("preflight_blocked"),101)
        val r=d.receipt("blocked",102,"history_context_limit")
        assertTrue(r.contains("Chat POST attempts (device): 0"))
        assertTrue(r.contains("Request ID: not allocated"))
        assertTrue(r.contains("6000 / 6000"))
        assertTrue(r.contains("eligible notes: 2"))
        assertTrue(r.contains("history_context_limit"))
        assertTrue(r.contains("Negotiated protocol: unknown"))
        assertTrue(r.contains("Unknown / not reported"))
    }
    @Test fun preflightHttpFailureShowsExactStageWithoutFakeProvider() {
        val d=CherryDiagnostic(100,"connection",false)
        d.observe(CherryEvent("status_check"),101)
        d.observe(CherryEvent("status_http",httpStatus=401),200)
        val r=d.receipt("failed",201,"unauthorized")
        assertTrue(r.contains("Gateway status HTTP | 401"))
        assertTrue(r.contains("Chat POST attempts (device): 0"))
        assertTrue(r.contains("Last reported provider: unknown"))
    }
    @Test fun stagesAndInferenceMetadataSurviveContinuationAndArchiveFailure() {
        val d=CherryDiagnostic(100,"auto",false,1000,6000)
        d.observe(CherryEvent("request",requestId="id-3"),101)
        d.observe(CherryEvent("status_ready",protocol=3),110)
        d.observe(CherryEvent("context",protocol=3,historyBytes=1800,nativeStatus="history_enabled"),111)
        d.observe(CherryEvent("post_started",segment=1,payloadBytes=500),120)
        d.observe(CherryEvent("chat_http",segment=1,httpStatus=200),130)
        d.observe(CherryEvent("search",round=0,documents=listOf("history-recovery"),
            evidenceSources=listOf("history-recovery:8-10"),hitCount=1),140)
        d.observe(CherryEvent("route",provider="cloudflare",model="gemma",segment=1,attempt=1,routePhase="attempt",inferenceBytes=listOf(2000,100,1000,200)),150)
        d.observe(CherryEvent("route",provider="groq",model="gpt-oss",segment=1,attempt=1,from="cloudflare",reason="rate_limited",routePhase="fallback"),160)
        d.observe(CherryEvent("route",provider="groq",model="gpt-oss",segment=1,attempt=2,routePhase="attempt"),170)
        d.observe(CherryEvent("native_read",nativeScope="history",historyBytes=1800),190)
        d.observe(CherryEvent("local_read_started",nativeScope="history"),200)
        d.observe(CherryEvent("local_read_finished",nativeScope="history",nativeStatus="ok",readEmpty=true),225)
        d.observe(CherryEvent("post_started",segment=2,payloadBytes=600),230)
        d.observe(CherryEvent("native_result",nativeScope="history",nativeStatus="ok",readEmpty=true,historyBytes=60),240)
        d.observe(CherryEvent("route",provider="groq",model="gpt-oss",segment=2,attempt=1,routePhase="attempt"),250)
        d.observe(CherryEvent("usage",provider="groq",segment=2,attempt=1,usageStatus="actual",inputTokens=300,outputTokens=40),260)
        d.observe(CherryEvent("text",text="PRIVATE ANSWER"),270)
        d.observe(CherryEvent("finish",reason="stop"),280)
        d.observe(CherryEvent("answer_received"),281)
        d.observe(CherryEvent("archive_start"),282)
        d.observe(CherryEvent("archive_failed"),300)
        val r=d.receipt("failed",301,"archive_save_failed")
        assertTrue(r.contains("Negotiated protocol: 3"))
        assertTrue(r.contains("history-recovery:8-10"))
        assertTrue(r.contains("provider payload 2000 / fixed instruction 100 / composed system 1000 / tool schema 200 bytes"))
        assertTrue(r.contains("Phone read: history / ok / empty or zero / 25 ms"))
        assertTrue(r.contains("sources: none"))
        assertTrue(r.contains("Continuation POST attempted"))
        assertTrue(r.contains("cloudflare: unknown (no usage event) [HTTP 1 / attempt 1]"))
        assertTrue(r.contains("groq: input 300 / output 40 [HTTP 2 / attempt 1]"))
        assertTrue(r.contains("Complete answer validated by device: yes"))
        assertTrue(r.contains("Archive persistence: failed"))
        assertTrue(r.contains("Partial output: no"))
        assertFalse(r.contains("PRIVATE ANSWER"))
    }
    @Test fun legacyMetadataAndUnavailableReadStayUnknown() {
        val d=CherryDiagnostic(1,"auto",false)
        d.observe(CherryEvent("status_ready",protocol=2),2)
        d.observe(CherryEvent("search",round=1,documents=emptyList()),3)
        d.observe(CherryEvent("native_result",nativeScope="agents",nativeStatus="unavailable"),4)
        val r=d.receipt("failed",5)
        assertTrue(r.contains("Older chat capability: not supported"))
        assertTrue(r.contains("no matching documents / passages: unknown / line references not reported"))
        assertTrue(r.contains("Gateway accepted read: agents / unavailable"))
        assertFalse(r.contains("empty or zero"))
    }
    @Test fun memoryCompositionReceiptAndSafeStatusRetryAreDistinctFromRecall() {
        val d=CherryDiagnostic(100,"auto",false)
        d.observe(CherryEvent("status_check"),101)
        d.observe(CherryEvent("status_retry"),110)
        d.observe(CherryEvent("status_ready",protocol=3),200)
        d.observe(CherryEvent("route",provider="cloudflare",model="gemma",segment=1,
            attempt=1,routePhase="attempt",memoryNotes=1),220)
        val r=d.receipt("failed",240)
        assertTrue(r.contains("Gateway status GET retry"))
        assertTrue(r.contains("Gateway composed model input with 1 note(s); not proof of model recall"))
        assertTrue(r.contains("Chat POST attempts (device): 0"))
    }
    @Test fun statusTransportRetryIsBoundedAndNeverRetriesAuthFailure() {
        kotlinx.coroutines.runBlocking {
            var calls=0
            var retries=0
            val result=retryStatusRead(onRetry={retries++}){
                if(++calls==1)throw java.net.SocketTimeoutException()
                3
            }
            assertEquals(3,result);assertEquals(2,calls);assertEquals(1,retries)
            calls=0;retries=0
            try{
                retryStatusRead(onRetry={retries++}){calls++;throw CherryFailure("unauthorized")}
                fail("Expected failure")
            }catch(e:CherryFailure){assertEquals("unauthorized",e.code)}
            assertEquals(1,calls);assertEquals(0,retries)
            calls=0;retries=0
            try{
                retryStatusRead(onRetry={retries++}){calls++;throw java.net.SocketTimeoutException()}
                fail("Expected failure")
            }catch(_:java.net.SocketTimeoutException){}
            assertEquals(2,calls);assertEquals(1,retries)
        }
    }


    @Test fun batchLimitIsNegotiatedAndDoesNotClaimRecall(){
        val d=CherryDiagnostic(1,"auto",false)
        d.observe(CherryEvent("status_ready",protocol=4),2)
        d.observe(CherryEvent("context",protocol=4,historyBytes=1800,nativeStatus="history_enabled"),3)
        val r=d.receipt("complete",4)
        assertTrue(r.contains("Older chat batch limit: 6"))
        assertTrue(r.contains("eligible in payload"))
        assertFalse(r.contains("Gateway accepted read: history"))
    }

    @Test fun typedReadCapabilityAndContextCalibrationReportOnlyObservations(){
        val d=CherryDiagnostic(1,"auto",false)
        d.observe(CherryEvent("status_ready",protocol=5),2)
        d.observe(CherryEvent("route",provider="groq",segment=1,attempt=1,routePhase="attempt",
            componentBytes=listOf(400,20,30,100,0)),3)
        d.observe(CherryEvent("usage",provider="groq",segment=1,attempt=1,usageStatus="actual",inputTokens=222,outputTokens=10),4)
        d.observe(CherryEvent("route",provider="cloudflare",segment=2,attempt=1,routePhase="attempt",
            componentBytes=listOf(400,20,30,100,300)),5)
        val report=d.receipt("complete",6)
        assertTrue(report.contains("Saved draw / working context read: available"))
        assertTrue(report.contains("Older chat batch limit: 6"))
        assertTrue(report.contains("prior text 400 / question 20 / confirmed notes JSON 30 / Knowledge JSON 100 / native result JSON 0 bytes; total actual input tokens 222"))
        assertTrue(report.contains("native result JSON 300 bytes; total actual input tokens unknown"))
        assertFalse(report.contains("Gateway accepted read: draw_result"))
    }

    @Test fun scopedReceiptsDistinguishAmbiguousMissingAndZero(){
        val d=CherryDiagnostic(1,"auto",false)
        d.observe(CherryEvent("status_ready",protocol=6),2)
        d.observe(CherryEvent("native_result",nativeScope="session_summary",nativeStatus="ok",resolution="ambiguous"),3)
        d.observe(CherryEvent("local_read_finished",nativeScope="session_summary",nativeStatus="ok",resolution="not_found"),4)
        d.observe(CherryEvent("native_result",nativeScope="session_summary",nativeStatus="ok",resolution="matched",readEmpty=true),5)
        val r=d.receipt("complete",6)
        assertTrue(r.contains("Exact directory identity / session summary: available"))
        assertTrue(r.contains("Older chat batch limit: 6"))
        assertTrue(r.contains("session_summary / ok / ambiguous"))
        assertTrue(r.contains("session_summary / ok / not_found"))
        assertTrue(r.contains("session_summary / ok / matched / empty or zero"))
    }

    @Test fun agentLoopCountsAllSegmentsAndDoesNotInventMissingUsage(){
        val d=CherryDiagnostic(0,"auto",false)
        d.observe(CherryEvent("status_ready",protocol=7),1)
        for(segment in 1..3){
            d.observe(CherryEvent("post_started",segment=segment),segment.toLong()+2)
            d.observe(CherryEvent("route",provider="cloudflare",segment=segment,attempt=1,routePhase="attempt"),10L+segment)
            if(segment!=2)d.observe(CherryEvent("usage",provider="cloudflare",segment=segment,attempt=1,usageStatus="actual",inputTokens=100L,outputTokens=20L),20L+segment)
        }
        d.observe(CherryEvent("native_read",nativeScope="directory_identity"),25)
        d.observe(CherryEvent("search",round=1),26)
        d.observe(CherryEvent("tool_discovery",round=2,hitCount=8),27)
        val r=d.receipt("complete",30)
        assertTrue(r.contains("Chat POST attempts (device): 3"))
        assertTrue(r.contains("Observed inference attempts: 3"))
        assertTrue(r.contains("Tool requests: native 1 / Knowledge 1 / discovery 1"))
        assertTrue(r.contains("Older chat batch limit: 6"))
        assertTrue(r.contains("Sum of reported usage: input 200 / output 40 / 2 of 3 attempts"))
        assertTrue(r.contains("Full request provider token total: unknown"))
        assertTrue(r.contains("Continuation POST attempted | HTTP 3"))
    }
    @Test fun compoundReceiptReportsCountsNotRawValues(){
        val d=CherryDiagnostic(0,"auto",false)
        d.observe(CherryEvent("status_ready",protocol=8),1)
        d.observe(CherryEvent("local_read_finished",nativeScope="compound_read",nativeStatus="ok",compoundCounts=listOf(2,1,1)),2)
        d.observe(CherryEvent("native_result",nativeScope="compound_read",nativeStatus="ok",compoundCounts=listOf(2,1,1)),3)
        val r=d.receipt("complete",4)
        assertTrue(r.contains("Compound read capability: available"))
        assertTrue(r.contains("Older chat batch limit: 6"))
        assertTrue(r.contains("Gateway accepted read: compound_read / ok / returned 2, unavailable 1, blocked 1"))
        assertFalse(r.contains("compound_read / ok / empty or zero"))
    }
    @Test fun calendarCapabilityPreservesTheHistoryLimitWithoutReportingDates() {
        for (version in listOf(3, 15, 16)) {
            val d = CherryDiagnostic(0,"auto",false)
            d.observe(CherryEvent("status_ready",protocol=version),1)
            val report = d.receipt("complete",2)
            val days = if (version == 16) "available" else "not negotiated"
            val hits = if (version == 3) 2 else 6
            assertTrue(report.contains("Relative read days: $days"))
            assertTrue(report.contains("Older chat batch limit: $hits"))
            assertFalse(report.contains("calendarDay"))
            assertFalse(report.contains("readDays"))
        }
    }
    @Test fun v16ReportsStructuralOutcomesWithoutConflatingZeroAndUnknown() {
        val d=CherryDiagnostic(0,"auto",false)
        d.observe(CherryEvent("status_ready",protocol=16),1)
        fun record(scope:String, empty:Boolean?, resolution:String?=null, status:String="ok") {
            d.observe(CherryEvent("native_result",nativeScope=scope,nativeStatus=status,
                readEmpty=empty,resolution=resolution),2)
        }
        record("history",true)
        record("agents",true)
        record("directory_identity",true,"not_found")
        record("session_summary",null,"ambiguous")
        record("session_summary",true,"matched")
        record("customer_statement",false)
        record("customer_statement",null,status="unavailable")
        val report=d.receipt("complete",3)
        for (line in listOf("history / ok / no hits","agents / ok / zero count",
            "directory_identity / ok / not_found","session_summary / ok / ambiguous",
            "session_summary / ok / matched / no entries","customer_statement / ok / entries present",
            "customer_statement / unavailable")) assertTrue(line,report.contains(line))
        assertFalse(report.contains("empty or zero"))
        assertFalse(report.contains("unavailable / no entries"))
    }
    @Test fun agentReportCapabilityOnlyAppearsWhenNegotiated() {
        for (v in listOf(16,17)) {
            val d=CherryDiagnostic(0,"auto",false)
            d.observe(CherryEvent("status_ready",protocol=v),1)
            val report=d.receipt("complete",2)
            val expected=if(v==17)"available" else "not negotiated"
            assertTrue(report.contains("Agent report / commission review: $expected"))
            assertTrue(report.contains("Older chat batch limit: 6"))
        }
    }
    @Test fun cacheReportingDistinguishesProviderCountZeroAndUnknown(){
        val d=CherryDiagnostic(0,"groq",false)
        d.observe(CherryEvent("status_ready",protocol=44),1)
        for(i in 1..3){
            d.observe(CherryEvent("route",provider="groq",attempt=i,segment=1,routePhase="attempt",
                inferenceBytes=listOf(30000,10000,23000,3000),stablePrefixBytes=20976),i.toLong()+2)
            d.observe(CherryEvent("usage",provider="groq",attempt=i,segment=1,usageStatus="actual",
                inputTokens=100,outputTokens=5,cachedInputTokens=when(i){1->80L;2->0L;else->null}),i.toLong()+5)
        }
        val r=d.receipt("complete",20)
        assertTrue(r.contains("stable system prefix 20976 bytes (not cache hits)"))
        assertTrue(r.contains("cached input 80"))
        assertTrue(r.contains("cached input 0"))
        assertTrue(r.contains("cached input unknown"))
        assertTrue(r.contains("Quota charge: not exposed"))
    }
    @Test fun contextCompactionReceiptReportsBytesNotTokens(){
        val d=CherryDiagnostic(0,"groq",false)
        d.observe(CherryEvent("status_ready",protocol=44),1)
        d.observe(CherryEvent("route",provider="groq",segment=1,attempt=1,routePhase="attempt",
            inferenceBytes=listOf(25000,10000,20000,3000),contextCompaction=listOf(2,1500)),2)
        val r=d.receipt("complete",10)
        assertTrue(r.contains("exact repeated excerpts 2 / net compacted 1500 bytes"))
        assertTrue(r.contains("Quota charge: not exposed"))
    }
}
