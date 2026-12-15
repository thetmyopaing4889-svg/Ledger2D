package com.myanmar.cherry.aicloudprobe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GatewayRouteEnvelopeTest {
    @Test fun readsRouteFromEnvelopeFieldsEvenWithoutStartEvent() {
        val route = GatewayRouteEnvelope.from(
            hasProvider = true, provider = "cloudflare",
            hasModel = true, model = "@cf/google/gemma-4-26b-a4b-it",
            hasRequestId = true, requestId = "req-1",
            hasTaskId = true, taskId = "task-1"
        )

        assertEquals(
            ChatEvent.ProviderSelected("cloudflare", "@cf/google/gemma-4-26b-a4b-it", "req-1", "task-1"),
            route?.toEvent()
        )
    }

    @Test fun ignoresEventsWithoutAnyRouteEnvelopeFields() {
        val route = GatewayRouteEnvelope.from(
            hasProvider = false, provider = "",
            hasModel = false, model = "",
            hasRequestId = false, requestId = "",
            hasTaskId = false, taskId = ""
        )
        assertNull(route)
    }

    @Test fun retainsPartialEnvelopeSoReceiptCanRejectIt() {
        val route = GatewayRouteEnvelope.from(
            hasProvider = true, provider = "groq",
            hasModel = false, model = "",
            hasRequestId = true, requestId = "req-1",
            hasTaskId = true, taskId = "task-1"
        )
        assertEquals("", route?.model)
    }
}
