package com.myanmar.cherry.aicloudprobe

data class GatewayRouteEnvelope(
    val provider: String,
    val model: String,
    val requestId: String,
    val taskId: String
) {
    fun toEvent(): ChatEvent.ProviderSelected =
        ChatEvent.ProviderSelected(provider, model, requestId, taskId)

    companion object {
        fun from(
            hasProvider: Boolean, provider: String,
            hasModel: Boolean, model: String,
            hasRequestId: Boolean, requestId: String,
            hasTaskId: Boolean, taskId: String
        ): GatewayRouteEnvelope? {
            if (!hasProvider && !hasModel && !hasRequestId && !hasTaskId) return null
            return GatewayRouteEnvelope(provider, model, requestId, taskId)
        }
    }
}
