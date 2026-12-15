package com.myanmar.cherry.aicloudprobe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProbeReceiptTest {
    @Test fun preservesRequestProviderModelUsageAndTerminalReceipt() {
        val receipt = ProbeReceipt()
            .accept(ProbeReceiptEvent.RequestCreated("req-123", "task-456"))
            .accept(ProbeReceiptEvent.ProviderSelected("groq", "openai/gpt-oss-120b", "req-123", "task-456"))
            .accept(ProbeReceiptEvent.Usage("actual", 120, 35))
            .accept(ProbeReceiptEvent.Finished("complete", "stop"))

        assertEquals("req-123", receipt.requestId)
        assertEquals("task-456", receipt.taskId)
        assertEquals("groq", receipt.provider)
        assertEquals("openai/gpt-oss-120b", receipt.model)
        assertEquals(true, receipt.identityMatch)
        assertEquals(120, receipt.inputTokens)
        assertEquals(35, receipt.outputTokens)
        assertEquals("complete", receipt.terminal)
        assertEquals(false, receipt.partial)
        val rendered = receipt.render()
        assertTrue(rendered.contains("Provider-reported tokens: input 120 / output 35"))
        assertTrue(rendered.contains("Per-request quota charge: not exposed"))
    }

    @Test fun keepsUnknownUsageAndDoesNotInventProviderOrModel() {
        val receipt = ProbeReceipt()
            .accept(ProbeReceiptEvent.RequestCreated("req-1", "task-1"))
            .accept(ProbeReceiptEvent.Usage("unknown", null, null))
            .markUnknown("Transport ended; remote completion unknown.")

        assertEquals(null, receipt.provider)
        assertEquals(null, receipt.model)
        assertEquals("unknown", receipt.usageStatus)
        assertEquals("unknown", receipt.terminal)
        assertEquals(false, receipt.partial)
        assertTrue(receipt.render().contains("Partial output: no"))
        assertTrue(receipt.render().contains("Provider-reported token usage: unavailable"))
        assertTrue(receipt.render().contains("remote completion unknown"))
    }

    @Test fun rejectsUsageWhenGatewayEchoesDifferentRequestIdentity() {
        val receipt = ProbeReceipt()
            .accept(ProbeReceiptEvent.RequestCreated("req-local", "task-local"))
            .accept(ProbeReceiptEvent.Usage("actual", 7, 2))
            .accept(ProbeReceiptEvent.Finished("complete", "stop"))
            .accept(ProbeReceiptEvent.ProviderSelected("groq", "openai/gpt-oss-120b", "req-other", "task-other"))
            .accept(ProbeReceiptEvent.Usage("actual", 10, 5))
            .accept(ProbeReceiptEvent.Finished("complete", "stop"))

        assertEquals(false, receipt.identityMatch)
        assertEquals("protocol_mismatch", receipt.terminal)
        assertEquals(null, receipt.inputTokens)
        assertEquals(false, receipt.partial)
        assertTrue(receipt.render().contains("MISMATCH"))
    }

    @Test fun rejectsUnrecognizedProviderOrBlankModel() {
        val receipt = ProbeReceipt()
            .accept(ProbeReceiptEvent.RequestCreated("req", "task"))
            .accept(ProbeReceiptEvent.ProviderSelected("other", "", "req", "task"))
            .accept(ProbeReceiptEvent.Usage("actual", 10, 5))

        assertEquals(false, receipt.identityMatch)
        assertEquals("protocol_mismatch", receipt.terminal)
        assertEquals(null, receipt.provider)
        assertEquals(null, receipt.model)
        assertEquals(null, receipt.inputTokens)
    }

    @Test fun preservesPartialErrorAndCancellationAsDifferentOutcomes() {
        val failed = ProbeReceipt().accept(ProbeReceiptEvent.RequestCreated("req", "task"))
            .accept(ProbeReceiptEvent.ProviderSelected("groq", "openai/gpt-oss-120b", "req", "task"))
            .accept(ProbeReceiptEvent.Failed("upstream_timeout", true))
        assertEquals("error", failed.terminal)
        assertEquals(true, failed.partial)

        val canceled = ProbeReceipt().accept(ProbeReceiptEvent.RequestCreated("req", "task"))
            .accept(ProbeReceiptEvent.ProviderSelected("groq", "openai/gpt-oss-120b", "req", "task"))
            .accept(ProbeReceiptEvent.TextReceived)
            .accept(ProbeReceiptEvent.Canceled)
        assertEquals("canceled", canceled.terminal)
        assertEquals(true, canceled.partial)
        assertTrue(canceled.render().contains("Partial output: yes"))
        assertTrue(canceled.render().contains("Gateway reported cancellation"))

        val rejected = ProbeReceipt().markRejected("consent_required")
        assertEquals("rejected", rejected.terminal)
        assertEquals(false, rejected.partial)
    }
}
