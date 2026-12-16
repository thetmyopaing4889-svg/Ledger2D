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
}
