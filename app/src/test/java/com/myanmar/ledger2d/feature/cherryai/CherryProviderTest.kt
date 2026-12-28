package com.myanmar.ledger2d.feature.cherryai

import org.junit.Assert.*
import org.junit.Test

class CherryProviderTest {
    @Test fun approvedFreePairOnly(){
        assertNull(cherryProviderModel("sandbase",54))
        assertNull(cherryProviderModel("other",55))
        assertEquals("deepseek/deepseek-v4.1-flash-1214:free",cherryProviderModel("sandbase",55))
        assertEquals("openai/gpt-oss-120b",cherryProviderModel("groq",55))
    }

    @Test fun separateUsageAndFallback(){
        val event=CherryEvent(type="route",provider="sandbase",attempt=1,segment=1)
        val usage=CherryUsageView().observe(event,1)
            .observe(event.copy(type="usage",usageStatus="actual",inputTokens=11,outputTokens=8),2)
            .observe(event.copy(provider="groq",from="sandbase",routePhase="fallback",reason="rate_limited"),3)
        assertEquals(11L,usage.sandbase.known.single().input)
        assertTrue(usage.sandbase.limited)
        assertFalse(usage.groq.limited)
        assertTrue(usage.gemma.attempts.isEmpty())
        assertNotNull(cherryProviderFailure("no_free_provider"))
    }
}
