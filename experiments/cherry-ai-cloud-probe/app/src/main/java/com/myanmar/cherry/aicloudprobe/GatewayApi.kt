package com.myanmar.cherry.aicloudprobe

import com.myanmar.cherry.knowledgeprobe.LocalKnowledgeLibrary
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
        streamChatEnvelope(endpoint, paired, chatBody(prompt, allowGroqFallback, quality, requestId, taskId),
            requestId, taskId, onConnection, onEvent)
    }

    fun streamContextualChat(
        endpoint: String,
        paired: PairedDevice,
        request: LocalKnowledgeLibrary.ContextualKnowledgeRequest,
        onConnection: (HttpURLConnection?) -> Unit,
        onEvent: (ChatEvent) -> Unit
    ) {
        val body = JSONObject()
            .put("request", JSONObject(request.wireRequest()))
            .put("consent", JSONObject(request.wireConsent()))
        streamChatEnvelope(endpoint, paired, body, request.requestId, request.taskId, onConnection, onEvent)
    }

    internal fun pilotRound(endpoint:String,paired:PairedDevice,pilot:AgentPilot,
        connect:(HttpURLConnection?)->Unit,receive:(ChatEvent)->Unit):PilotNext? {
        val consent=JSONObject().put("version",1).put("scope","knowledge-agent-v1")
            .put("cloudflare",true).put("groq",true)
        val body=JSONObject().put("request",JSONObject(pilot.request())).put("consent",consent)
        var next:PilotNext?=null
        streamChatEnvelope(endpoint,paired,body,pilot.id,pilot.task,connect,receive,pilot){next=it}
        return next
    }

    private fun streamChatEnvelope(
        endpoint: String,
        paired: PairedDevice,
        body: JSONObject,
        requestId: String,
        taskId: String,
        onConnection: (HttpURLConnection?) -> Unit,
        onEvent: (ChatEvent) -> Unit,
        pilot:AgentPilot?=null,
        onSearch:((PilotNext)->Unit)?=null
    ) {
        onEvent(ChatEvent.RequestCreated(requestId, taskId))
        val connection = open(paired.requireOrigin(endpoint), if(pilot==null) "/v1/chat" else "/v1/agent")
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
            pilot?.guard()
            writeJson(connection, body)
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
                    if(pilot!=null){
                        pilot.guard()
                        require(!terminal)
                        pilot.verify(json.getString("requestId"),json.getString("taskId"),
                            json.getString("provider"),json.getString("model"))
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
                            pilot?.recordBudget(json.getInt("inputEstimate"),json.getInt("outputCap"),json.getLong("waitMs"))
                            if(pilot!=null && json.getString("status")=="search"){
                                val a=json.getJSONObject("action")
                                require(json.getString("reason")=="tool_calls")
                                requireNotNull(onSearch).invoke(PilotNext(json.getString("next"),json.getInt("round"),
                                    PilotRead(a.getString("query"),a.getString("collection"),
                                        if(a.has("document"))a.getString("document") else null,
                                        if(a.has("line"))a.getInt("line") else null)))
                            }else onEvent(ChatEvent.Finished(json.optString("status"), json.optString("reason")))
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

    /** One explicitly consented v25 collaboration fixture; never arbitrary app data. */
    fun testStructuredCollaboration(
        endpoint: String,
        paired: PairedDevice,
        onConnection: (HttpURLConnection?) -> Unit
    ): String {
        val requestId = java.util.UUID.randomUUID().toString()
        val taskId = java.util.UUID.randomUUID().toString()
        val connection = open(paired.requireOrigin(endpoint), "/v1/structured-task")
        try {
            onConnection(connection)
            connection.readTimeout = 235_000 // separate from ordinary chat
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Cache-Control", "no-store")
            connection.setRequestProperty("Authorization", "Bearer ${paired.credentials.credential}")
            connection.setRequestProperty("X-Cherry-Device", paired.credentials.deviceId)
            // Existing v1 envelope ceiling; gateway still performs adaptive admission.
            val body = chatBody("ဒီစာရင်းကို စစ်ပေးပါ။ Synthetic: A=pending, B=0. Explain.",
                true, QualityProfile.ANALYSIS, requestId, taskId)
            writeJson(connection, body)
            val httpStatus = connection.responseCode
            if (httpStatus !in 200..299) throw failure(httpStatus, readResponseBody(connection, httpStatus))
            if (!connection.contentType.orEmpty().substringBefore(';').trim().equals("application/json", true))
                throw IOException("unexpected_content_type")
            val response = connection.inputStream.use { input ->
                val bytes = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(4096)
                while (true) {
                    val n = input.read(chunk)
                    if (n < 0) break
                    if (n == 0 || n > 65536 - bytes.size()) throw IOException("gateway_body_too_large")
                    bytes.write(chunk, 0, n)
                }
                JSONObject(bytes.toString("UTF-8"))
            }
            return renderStructuredReceipt(response, requestId, taskId)
        } finally {
            connection.disconnect()
            onConnection(null)
        }
    }

    private fun renderStructuredReceipt(value: JSONObject, requestId: String, taskId: String): String {
        val status = value.getString("status")
        require(status in setOf("task_unverified", "direct_verified_result", "verified_result_with_explanation"))
        require(value.has("explanationAuthoritative") && !value.getBoolean("explanationAuthoritative"))
        val stages = value.getJSONArray("receipts")
        require(stages.length() <= 2)
        val verified = status != "task_unverified"
        val explained = status == "verified_result_with_explanation"
        require(!verified || stages.length() >= 1)
        require(!explained || stages.length() == 2)
        val lines = mutableListOf("Structured v25 route (synthetic only)", "Status: $status",
            "Request: $requestId", "Task: $taskId")
        if (!value.isNull("reason")) lines.add("Reason: ${value.getString("reason")}")
        for (i in 0 until stages.length()) {
            val stage = stages.getJSONObject(i)
            val expectedProvider = if (i == 0) "groq" else "cloudflare"
            val expectedModel = if (i == 0) "openai/gpt-oss-120b" else "@cf/google/gemma-4-26b-a4b-it"
            val id = stage.getString("requestId")
            require(stage.getString("taskId") == taskId && stage.getString("provider") == expectedProvider &&
                stage.getString("model") == expectedModel)
            require(if (i == 0) id == requestId else id != requestId && id.matches(Regex("[A-Za-z0-9_-]{16,80}")))
            val terminal = stage.getString("status")
            require(terminal in setOf("complete", "incomplete", "unknown_terminal", "not_opened"))
            if ((i == 0 && verified) || (i == 1 && explained)) require(terminal == "complete")
            lines.add("$expectedProvider / $expectedModel: $terminal")
            stage.optJSONObject("providerTokens")?.let { usage ->
                val inTokens = usage.getInt("inputTokens")
                val outTokens = usage.getInt("outputTokens")
                require(inTokens >= 0 && outTokens >= 0)
                lines.add("Provider-reported tokens: $inTokens input / $outTokens output")
            }
            lines.add("Stage request: $id")
        }
        if (verified) {
            val result = value.getJSONObject("result")
            val facts = result.getJSONObject("facts")
            require(facts.length() == 2 && facts.getString("aStatus") == "pending" && facts.get("bValue") is Number &&
                (facts.get("bValue") as Number).toDouble() == 0.0)
            val provenance = result.getJSONObject("provenance")
            require(provenance.getString("fixture") == "pendingZero" && provenance.getString("provider") == "groq" &&
                provenance.getString("requestId") == requestId)
            lines.add("Verified facts: A=pending; B=0")
        } else require(value.isNull("result"))
        if (explained) {
            val explanation = value.getString("explanationText")
            require(explanation.isNotBlank())
            lines.add("Gemma explanation (not authoritative):\n$explanation")
        } else require(value.isNull("explanationText"))
        lines.add("Provider-billed quota: not reported. No automatic retry.")
        return lines.joinToString("\n")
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
