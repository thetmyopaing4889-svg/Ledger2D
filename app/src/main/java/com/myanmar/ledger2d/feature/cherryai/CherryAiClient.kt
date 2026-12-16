package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection

internal const val CHERRY_ORIGIN = "https://cherry-ai-gateway-dev.thetmyopaing4889.workers.dev"
internal val tokenPattern = Regex("[a-f0-9]{64}")
internal data class CherryMessage(val role: String, val content: String)
internal data class CherryEvent(
    val type: String, val text: String = "", val provider: String = "",
    val requestId: String = "", val model: String = "", val from: String = "",
    val reason: String = "", val round: Int = 0, val documents: List<String> = emptyList(),
    val usageStatus: String = "", val inputTokens: Long? = null, val outputTokens: Long? = null
)
internal class CherryFailure(val code: String): IOException(code)

internal class CherryAccess(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("cherry_ai_access_v1", Context.MODE_PRIVATE)
    private val alias = "cherry_ai_access_v1"
    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        require(create)
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
    fun save(token: String) {
        require(tokenPattern.matches(token))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(true))
        cipher.updateAAD(CHERRY_ORIGIN.toByteArray())
        val data = Base64.encodeToString(cipher.iv + cipher.doFinal(token.toByteArray()), Base64.NO_WRAP)
        check(prefs.edit().putString("ciphertext", data).commit())
    }
    fun load(): String? {
        return runCatching {
            val value = prefs.getString("ciphertext", null) ?: return null
            val bytes = Base64.decode(value, Base64.NO_WRAP)
            require(bytes.size > 28)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            cipher.updateAAD(CHERRY_ORIGIN.toByteArray())
            String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), StandardCharsets.UTF_8)
                .takeIf { tokenPattern.matches(it) }
        }.getOrNull()
    }
    fun clear() { check(prefs.edit().remove("ciphertext").commit()) }
}

internal object CherryConversation {
    fun request(messages: List<CherryMessage>, question: String, id: String, preference: String, deep: Boolean): JSONObject {
        require(question.isNotBlank() && question.toByteArray().size <= 8000)
        require(preference in listOf("auto", "gemma", "groq"))
        require(messages.size % 2 == 0 && messages.withIndex().all { (i,m) -> m.role == if (i%2==0) "user" else "assistant" })
        // Carry recent complete exchanges. Never carry failed/partial answers.
        val recent = messages.takeLast(18).toMutableList()
        fun array(): JSONArray = JSONArray().apply {
            (recent + CherryMessage("user", question)).forEach { put(JSONObject().put("role",it.role).put("content",it.content)) }
        }
        while (recent.isNotEmpty() && (recent.any { it.content.toByteArray().size > 8000 } ||
                    array().toString().toByteArray().size > 16000)) {
            recent.removeAt(0); recent.removeAt(0)
        }
        return JSONObject().put("version",1).put("requestId",id).put("messages",array())
            .put("preference",preference).put("deep",deep)
    }
}

internal class CherryAiClient {
    companion object {
        suspend fun verify(token: String) = withContext(Dispatchers.IO) {
            require(tokenPattern.matches(token))
            val c=URL(CHERRY_ORIGIN+"/v1/lite/status").openConnection() as HttpsURLConnection
            try {
                c.instanceFollowRedirects=false
                c.connectTimeout=10000
                c.readTimeout=10000
                c.setRequestProperty("Authorization","Bearer $token")
                when(c.responseCode){
                    200->{
                        val reply=c.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readLine() }
                        if(reply==null||reply.length>1000||JSONObject(reply).optString("status")!="ready")throw CherryFailure("invalid_status")
                    }
                    401->throw CherryFailure("unauthorized")
                    404,503->throw CherryFailure("disabled")
                    else->throw CherryFailure("http_error")
                }
            }finally{c.disconnect()}
        }
    }
    private val active = AtomicReference<HttpsURLConnection?>(null)
    private val canceled = AtomicBoolean(false)
    fun cancel() { canceled.set(true); runCatching { active.getAndSet(null)?.disconnect() } }
    suspend fun ask(token: String, messages: List<CherryMessage>, question: String, preference: String,
                    deep: Boolean, onEvent: suspend (CherryEvent) -> Unit) = withContext(Dispatchers.IO) {
        require(tokenPattern.matches(token))
        val id = UUID.randomUUID().toString()
        onEvent(CherryEvent("request",requestId=id))
        val body = CherryConversation.request(messages, question, id, preference, deep).toString().toByteArray(StandardCharsets.UTF_8)
        val c = URL(CHERRY_ORIGIN + "/v1/lite/chat").openConnection() as HttpsURLConnection
        active.set(c)
        try {
            if(canceled.get()) throw CherryFailure("canceled")
            c.requestMethod = "POST"
            c.instanceFollowRedirects = false
            c.connectTimeout = 15000
            c.readTimeout = 120000
            c.doOutput = true
            c.setRequestProperty("Authorization","Bearer $token")
            c.setRequestProperty("Content-Type","application/json")
            c.setRequestProperty("Accept","text/event-stream")
            c.setFixedLengthStreamingMode(body.size)
            c.outputStream.use { it.write(body) }
            val status = c.responseCode
            if(status != 200) throw CherryFailure(when(status){401->"unauthorized";404,503->"disabled";429->"rate_limited";else->"http_error"})
            if(!c.contentType.orEmpty().startsWith("text/event-stream")) throw CherryFailure("invalid_stream")
            var terminal = false
            var complete = false
            c.inputStream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                val frame = StringBuilder()
                var total = 0
                while(true) {
                    if(canceled.get()) throw CherryFailure("canceled")
                    val line = reader.readLine() ?: break
                    total += line.length
                    if(total>800000 || line.length>65000) throw CherryFailure("stream_limit")
                    if(line.startsWith("data:")) {
                        if(frame.isNotEmpty()) frame.append('\n')
                        frame.append(line.substring(5).trimStart())
                        if(frame.length>65536) throw CherryFailure("stream_limit")
                    }else if(line.isEmpty() && frame.isNotEmpty()){
                        val e=JSONObject(frame.toString());frame.clear()
                        if(terminal || e.optString("requestId")!=id) throw CherryFailure("invalid_stream")
                        val provider=e.optString("provider")
                        val expected=if(provider=="cloudflare") "@cf/google/gemma-4-26b-a4b-it" else if(provider=="groq") "openai/gpt-oss-120b" else ""
                        if(expected.isEmpty() || expected!=e.optString("model")) throw CherryFailure("invalid_stream")
                        val event = CherryEvent(
                            type=e.optString("type"), provider=provider, requestId=id, model=expected,
                            reason=e.optString("reason").takeIf { it.matches(Regex("[a-z0-9_]{1,80}")) }.orEmpty()
                        )
                        when(event.type){
                            "route"->onEvent(event.copy(from=e.optString("from").takeIf { it in listOf("cloudflare","groq") }.orEmpty()))
                            "search"->{
                                val docs=e.optJSONArray("documents") ?: throw CherryFailure("invalid_stream")
                                val ids=(0 until minOf(docs.length(), 53)).map { docs.getString(it) }
                                if(ids.any{!it.matches(Regex("[A-Za-z0-9-]{1,80}"))})throw CherryFailure("invalid_stream")
                                onEvent(event.copy(round=e.optInt("round"),documents=ids))
                            }
                            "usage"->{
                                val input=e.optLong("inputTokens",-1L).takeIf { it>=0 }
                                val output=e.optLong("outputTokens",-1L).takeIf { it>=0 }
                                val actual=e.optString("status")=="actual" && input!=null && output!=null
                                onEvent(event.copy(usageStatus=if(actual)"actual" else "unknown",
                                    inputTokens=if(actual)input else null,outputTokens=if(actual)output else null))
                            }
                            "text_delta"->onEvent(event.copy(type="text",text=e.getString("text")))
                            "finish"->{
                                terminal=true;complete=e.optString("status")=="complete"&&event.reason=="stop"
                                onEvent(event.copy(type="finish"))
                            }
                            "error"->{
                                onEvent(event)
                                throw CherryFailure(e.optString("code","upstream_error").takeIf { it.matches(Regex("[a-z0-9_]{1,80}")) }?:"upstream_error")
                            }
                            else->throw CherryFailure("invalid_stream")
                        }
                    }
                }
                if(frame.isNotEmpty() || !terminal || !complete) throw CherryFailure("incomplete")
            }
        } finally { active.compareAndSet(c,null); c.disconnect() }
    }
}
