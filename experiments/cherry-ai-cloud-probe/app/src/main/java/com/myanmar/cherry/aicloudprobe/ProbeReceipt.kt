package com.myanmar.cherry.aicloudprobe

sealed interface ProbeReceiptEvent {
    data class RequestCreated(val requestId: String, val taskId: String) : ProbeReceiptEvent
    data class Started(val provider: String, val model: String) : ProbeReceiptEvent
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
    val usageStatus: String = "unknown",
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val terminal: String = "waiting",
    val detail: String? = null,
    val partial: Boolean? = null
) {
    fun accept(event: ProbeReceiptEvent): ProbeReceipt = when (event) {
        is ProbeReceiptEvent.RequestCreated -> copy(
            requestId = event.requestId,
            taskId = event.taskId,
            terminal = "waiting",
            detail = "Request submitted; waiting for provider selection.",
            partial = null
        )
        is ProbeReceiptEvent.Started -> copy(
            provider = event.provider,
            model = event.model.takeIf { it.isNotBlank() },
            detail = "Provider accepted the request."
        )
        is ProbeReceiptEvent.Usage -> copy(
            usageStatus = event.status,
            inputTokens = event.inputTokens,
            outputTokens = event.outputTokens
        )
        is ProbeReceiptEvent.Finished -> copy(
            terminal = event.status,
            detail = event.reason,
            partial = if (event.status == "complete") false else null
        )
        is ProbeReceiptEvent.Failed -> copy(
            terminal = "error",
            detail = event.code,
            partial = event.partial
        )
        ProbeReceiptEvent.Canceled -> copy(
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
        appendLine("Provider: ${provider ?: "not confirmed"}")
        appendLine("Model: ${model ?: "not confirmed"}")
        if (usageStatus == "actual" && inputTokens != null && outputTokens != null) {
            appendLine("Provider-reported tokens: input $inputTokens / output $outputTokens")
        } else {
            appendLine("Provider-reported token usage: unavailable")
        }
        appendLine("Terminal status: $terminal")
        appendLine("Partial output: ${when (partial) { true -> "yes"; false -> "no"; null -> "unknown" }}")
        append("Per-request quota charge: not exposed by the current gateway; do not infer it from token counts.")
        if (!detail.isNullOrBlank()) appendLine().append("Detail: $detail")
    }
}
