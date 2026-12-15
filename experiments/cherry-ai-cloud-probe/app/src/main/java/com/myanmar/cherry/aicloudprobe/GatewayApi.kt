package com.myanmar.cherry.aicloudprobe

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import javax.net.ssl.HttpsURLConnection

sealed interface ChatEvent {
    data class RequestCreated(val requestId: String, val taskId: String) : ChatEvent
    data class ProviderSelected(val provider: String, val model: String, val requestId: String, val taskId: String) : ChatEvent
    data class Text(val value: String) : ChatEvent
    data class Usage(val status: String, val inputTokens: Int?, val outputTokens: Int?) : ChatEvent
    data class Finished(val status: String, val reason: String) : ChatEvent
    data class Failed(val code: String, val partial: Boolean) : ChatEvent
    data object Canceled : ChatEvent
}

class GatewayApiException(val httpStatus: Int, val code: String) :
    IOException("gateway_http_${httpStatus}_${code}")

class GatewayApi(
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 120_000
) {
    fun enroll(
        endpoint: String,
        pairingCode: String,
        onConnection: (HttpURLConnection?) -> Unit
    ): DeviceCredentials {
        require(pairingCode.matches(Regex("^[0-9a-f]{64}$"))) { "Pairing code format is invalid." }
        val connection = open(endpoint, "/v1/enroll")
        try {
            onConnection(connection)
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            writeJson(connection, JSONObject().put("pairing", pairingCode))
            val status = connection.responseCode
            val body = readResponseBody(connection, status)
            if (status !in 200..299) throw failure(status, body)
            val result = JSONObject(body)
            return DeviceCredentials(result.getString("deviceId"), result.getString("credential"))
        } finally {
            connection.disconnect()
            onConnection(null)
        }
    }

    fun streamSyntheticChat(
        endpoint: String,
        paired: PairedDevice,
        prompt: String,
        allowGroqFallback: Boolean,
        quality: QualityProfile,
        onConnection: (HttpURLConnection?) -> Unit,
        onEvent: (ChatEvent) -> Unit
    ) {
        require(prompt.isNotBlank() && prompt.toByteArray(StandardCharsets.UTF_8).size <= 4000) {
            "Synthetic test prompt must be between 1 and 4,000 UTF-8 bytes."
        }
        val requestId = java.util.UUID.randomUUID().toString()
        val taskId = java.util.UUID.randomUUID().toString()
        onEvent(ChatEvent.RequestCreated(requestId, taskId))
        val connection = open(paired.requireOrigin(endpoint), "/v1/chat")
        val credentials = paired.credentials
        try {
            onConnection(connection)
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "text/event-stream")
            connection.setRequestProperty("Cache-Control", "no-store")
            connection.setRequestProperty("Authorization", "Bearer ${credentials.credential}")
            connection.setRequestProperty("X-Cherry-Device", credentials.deviceId)
            writeJson(connection, chatBody(prompt, allowGroqFallback, quality, requestId, taskId))
            val status = connection.responseCode
            if (status !in 200..299) {
                throw failure(status, readResponseBody(connection, status))
            }
            val contentType = connection.contentType.orEmpty().lowercase()
            if (!contentType.startsWith("text/event-stream")) throw IOException("unexpected_content_type")
            var terminal = false
            connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                SseParser.read(reader) { raw ->
                    if (raw == "[DONE]") return@read
                    val json = try { JSONObject(raw) } catch (_: Exception) {
                        throw IOException("invalid_gateway_event")
                    }
                    GatewayRouteEnvelope.from(
                        json.has("provider"), json.optString("provider"),
                        json.has("model"), json.optString("model"),
                        json.has("requestId"), json.optString("requestId"),
                        json.has("taskId"), json.optString("taskId")
                    )?.let { onEvent(it.toEvent()) }
                    when (json.optString("type")) {
                        "start" -> Unit // route receipt is extracted from any envelope-bearing event
                        "text_delta" -> onEvent(ChatEvent.Text(json.optString("text")))
                        "usage" -> onEvent(
                            ChatEvent.Usage(
                                json.optString("status", "unknown"),
                                json.takeIf { it.has("inputTokens") }?.optInt("inputTokens"),
                                json.takeIf { it.has("outputTokens") }?.optInt("outputTokens")
                            )
                        )
                        "finish" -> {
                            terminal = true
                            onEvent(ChatEvent.Finished(json.optString("status"), json.optString("reason")))
                        }
                        "error" -> {
                            terminal = true
                            onEvent(ChatEvent.Failed(json.optString("code", "unknown"), json.optBoolean("partial")))
                        }
                        "canceled" -> {
                            terminal = true
                            onEvent(ChatEvent.Canceled)
                        }
                        else -> throw IOException("unknown_gateway_event")
                    }
                }
            }
            if (!terminal) throw IOException("stream_interrupted")
        } finally {
            connection.disconnect()
            onConnection(null)
        }
    }

    private fun chatBody(prompt: String, allowGroq: Boolean, quality: QualityProfile, requestId: String, taskId: String): JSONObject {
        val messages = JSONArray().put(JSONObject().put("role", "user").put("content", prompt))
        val request = JSONObject()
            .put("version", quality.requestVersion)
            .put("requestId", requestId)
            .put("taskId", taskId)
            .put("messages", messages)
        if (quality.requestVersion == 1) {
            request.put("maxTokens", requireNotNull(quality.maxTokens))
                .put("effort", requireNotNull(quality.effort))
        }
        val consent = JSONObject()
            .put("version", 1)
            .put("cloudflare", true)
            .put("groq", allowGroq)
            .put("scope", "synthetic-development-only")
        return JSONObject().put("request", request).put("consent", consent)
    }

    private fun open(endpoint: String, path: String): HttpsURLConnection {
        val base = EndpointPolicy.normalize(endpoint)
        val connection = URL(base + path).openConnection() as? HttpsURLConnection
            ?: throw IOException("https_required")
        connection.instanceFollowRedirects = false
        connection.connectTimeout = connectTimeoutMs
        connection.readTimeout = readTimeoutMs
        connection.useCaches = false
        return connection
    }

    private fun writeJson(connection: HttpURLConnection, json: JSONObject) {
        val bytes = json.toString().toByteArray(StandardCharsets.UTF_8)
        connection.setFixedLengthStreamingMode(bytes.size)
        connection.outputStream.use { it.write(bytes) }
    }

    private fun readResponseBody(connection: HttpURLConnection, status: Int): String {
        val stream = if (status in 200..299) connection.inputStream else
            connection.errorStream ?: ByteArrayInputStream(ByteArray(0))
        return stream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
            val buffer = CharArray(2049)
            var count = 0
            while (count < buffer.size) {
                val n = reader.read(buffer, count, buffer.size - count)
                if (n < 0) break
                count += n
            }
            if (count > 2048) throw IOException("gateway_body_too_large")
            String(buffer, 0, count)
        }
    }

    private fun failure(status: Int, body: String): GatewayApiException {
        val code = try { JSONObject(body).optString("error", "http_error") }
        catch (_: Exception) { "http_error" }
        return GatewayApiException(status, code)
    }
}
