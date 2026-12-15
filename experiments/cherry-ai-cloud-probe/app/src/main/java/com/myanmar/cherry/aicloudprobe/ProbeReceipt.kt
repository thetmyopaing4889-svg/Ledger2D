package com.myanmar.cherry.aicloudprobe

sealed interface ProbeReceiptEvent {
    data class RequestCreated(val requestId: String, val taskId: String) : ProbeReceiptEvent
    data class ProviderSelected(val provider: String, val model: String, val requestId: String, val taskId: String) : ProbeReceiptEvent
    data object TextReceived : ProbeReceiptEvent
    data class Usage(val status: String, val inputTokens: Int?, val outputTokens: Int?) : ProbeReceiptEvent
    data class Finished(val status: String, val reason: String) : ProbeReceiptEvent
    data class Failed(val code: String, val partial: Boolean) : ProbeReceiptEvent
    data object Canceled : ProbeReceiptEvent
}

data class ProbeReceipt(
    val requestId: String? = null,
    val taskId: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val identityMatch: Boolean? = null,
    val usageStatus: String = "unknown",
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val terminal: String = "waiting",
    val detail: String? = null,
    val partial: Boolean = false
) {
    fun accept(event: ProbeReceiptEvent): ProbeReceipt = when (event) {
        is ProbeReceiptEvent.RequestCreated -> copy(
            requestId = event.requestId,
            taskId = event.taskId,
            identityMatch = null,
            terminal = "waiting",
            detail = "Request submitted; waiting for provider selection.",
            partial = false
        )
        is ProbeReceiptEvent.ProviderSelected -> {
            val identityMatched = requestId == event.requestId && taskId == event.taskId
            val providerValid = event.provider in setOf("cloudflare", "groq") && event.model.isNotBlank()
            val routeUnchanged = identityMatch != true || (provider == event.provider && model == event.model)
            val trusted = identityMatched && providerValid && routeUnchanged
            if (identityMatch == false) this else copy(
                provider = event.provider.takeIf { providerValid },
                model = event.model.takeIf { providerValid },
                identityMatch = trusted,
                terminal = if (trusted) terminal else "protocol_mismatch",
                detail = when {
                    !identityMatched -> "Gateway request/task identity mismatch; provider receipt is not trusted."
                    !providerValid -> "Gateway provider/model receipt is invalid; provider receipt is not trusted."
                    !routeUnchanged -> "Gateway-selected provider/model changed during this request; receipt is not trusted."
                    else -> "Gateway selected the matching provider/model for this request."
                }
            )
        }
        ProbeReceiptEvent.TextReceived -> copy(partial = true)
        is ProbeReceiptEvent.Usage -> if (identityMatch != true) this else copy(
            usageStatus = event.status,
            inputTokens = event.inputTokens,
            outputTokens = event.outputTokens
        )
        is ProbeReceiptEvent.Finished -> if (identityMatch != true) this else copy(
            terminal = event.status,
            detail = event.reason,
            partial = if (event.status == "complete") false else partial
        )
        is ProbeReceiptEvent.Failed -> if (identityMatch != true) this else copy(
            terminal = "error",
            detail = event.code,
            partial = event.partial
        )
        ProbeReceiptEvent.Canceled -> if (identityMatch != true) this else copy(
            terminal = "canceled",
            detail = "Gateway reported cancellation."
        )
    }

    fun markUnknown(reason: String): ProbeReceipt = copy(
        terminal = "unknown",
        detail = reason
    )

    fun markRejected(code: String): ProbeReceipt = copy(
        terminal = "rejected",
        detail = "Gateway rejected before a streaming provider receipt: $code",
        partial = false
    )

    fun render(): String = buildString {
        appendLine("Request ID: ${requestId ?: "not created"}")
        appendLine("Task ID: ${taskId ?: "not created"}")
        appendLine("Gateway-selected provider: ${provider ?: "not confirmed"}")
        appendLine("Model: ${model ?: "not confirmed"}")
        appendLine("Request identity: ${when (identityMatch) { true -> "matched"; false -> "MISMATCH — receipt not trusted"; null -> "not yet verified" }}")
        if (usageStatus == "actual" && inputTokens != null && outputTokens != null) {
            appendLine("Provider-reported tokens: input $inputTokens / output $outputTokens")
        } else {
            appendLine("Provider-reported token usage: unavailable")
        }
        appendLine("Terminal status: $terminal")
        appendLine("Partial output: ${if (partial) "yes" else "no"}")
        append("Per-request quota charge: not exposed by the current gateway; do not infer it from token counts.")
        if (!detail.isNullOrBlank()) appendLine().append("Detail: $detail")
    }
}
