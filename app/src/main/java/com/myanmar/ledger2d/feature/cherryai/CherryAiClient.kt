package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.io.ByteArrayOutputStream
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
internal data class CherryMessage(val role: String, val content: String, val calendarDay: String? = null)
internal data class CherryEvent(
    val type: String, val text: String = "", val provider: String = "",
    val requestId: String = "", val model: String = "", val from: String = "",
    val reason: String = "", val round: Int = 0, val documents: List<String> = emptyList(),
    val usageStatus: String = "", val inputTokens: Long? = null, val outputTokens: Long? = null,
    val nativeScope: String = "", val nativeStatus: String = "",
    val historySources: List<String> = emptyList(), val historyBytes: Int? = null,
    val protocol: Int? = null, val segment: Int = 0, val attempt: Int? = null,
    val httpStatus: Int? = null, val payloadBytes: Int? = null,
    val evidenceSources: List<String> = emptyList(), val hitCount: Int? = null,
    val readEmpty: Boolean? = null, val routePhase: String = "",
    val inferenceBytes: List<Int>? = null, val memoryNotes: Int? = null,
    val componentBytes: List<Int>? = null, val resolution: String? = null,
    val compoundCounts: List<Int>? = null, val draftState: String? = null
)
// Compare receipt metadata without retaining names, amounts or result objects.
internal data class CherryReadReceipt(val status: String, val empty: Boolean?, val resolution: String?) {
    fun accepts(scope: String, event: JSONObject): Boolean {
        if (event.opt("scope") != scope || event.opt("status") != status || !event.has("readEmpty")) return false
        if (event.opt("readEmpty") != (empty ?: JSONObject.NULL)) return false
        return if (scope in CherryScopedLedgerRead.scopes)
            event.has("resolution") && event.opt("resolution") == (resolution ?: JSONObject.NULL)
        else !event.has("resolution")
    }
}

internal class CherryFailure(val code: String): IOException(code)

internal object CherryActivationFile {
    const val MAX_FILE_BYTES=128
    private val format=Regex("CHERRY_ACTIVATION_V1\\r?\\n([a-f0-9]{64})(?:\\r?\\n)?")
    fun parse(bytes:ByteArray):String {
        if(bytes.size>MAX_FILE_BYTES)throw CherryFailure("invalid_activation_file")
        return format.matchEntire(bytes.toString(StandardCharsets.UTF_8))?.groupValues?.get(1)
            ?:throw CherryFailure("invalid_activation_file")
    }
    fun read(input:InputStream,limit:Int,invalidCode:String):ByteArray {
        val out=ByteArrayOutputStream()
        val buffer=ByteArray(minOf(limit+1,256))
        while(true){
            val count=input.read(buffer)
            if(count<0)break
            if(count==0||out.size()+count>limit)throw CherryFailure(invalidCode)
            out.write(buffer,0,count)
        }
        return out.toByteArray()
    }
}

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
    // Capture once before the request. Never date an old undated question on replay.
    private val relative = Regex("မနေ့က|တစ်နေ့က|တနေ့က|တစ်မြန်နေ့က|တမြန်နေ့က|လွန်ခဲ့တဲ့[၂2]ရက်က|ပြီးခဲ့တဲ့အပတ်|ပြီးခဲ့တဲ့တစ်ပတ်|ပြီးခဲ့တဲ့အပါတ်")
    fun calendarDay(question: String, today: java.time.LocalDate = java.time.LocalDate.now()): String? {
        val compact = question.filterNot { it.isWhitespace() || it == '\u200b' }
        return today.toString().takeIf { relative.containsMatchIn(compact) }
    }

    fun attachReadDays(payload: JSONObject, messages: List<CherryMessage>, day: String?) {
        if (payload.getInt("version") < 16) return
        val days = JSONArray()
        messages.filter { it.role == "user" }.forEach { days.put(it.calendarDay ?: JSONObject.NULL) }
        days.put(day ?: JSONObject.NULL)
        payload.put("readDays", days)
    }

    /** Keep the wire payload and local budget on the same enabled, owner-edited set. */
    fun continuity(state: CherryChatState): JSONObject {
        val notes = JSONArray()
        state.enabledNotes.forEach {
            notes.put(JSONObject().put("id", it.id).put("text", it.text).put("updated", it.updated))
        }
        return JSONObject().put("active", state.active.id)
            .put("previous", state.active.previous ?: JSONObject.NULL)
            .put("memory", notes).put("limit", state.budget)
    }

    fun request(messages: List<CherryMessage>, question: String, id: String, preference: String, deep: Boolean, strict: Boolean = false): JSONObject {
        require(question.isNotBlank() && question.toByteArray().size <= 8000)
        require(preference in listOf("auto", "gemma", "groq"))
        require(messages.size % 2 == 0 && messages.withIndex().all { (i,m) -> m.role == if (i%2==0) "user" else "assistant" })
        // Carry recent complete exchanges. Never carry failed/partial answers.
        if(strict) require(messages.size<=18)
        val recent = messages.takeLast(18).toMutableList()
        fun array(): JSONArray = JSONArray().apply {
            (recent + CherryMessage("user", question)).forEach { put(JSONObject().put("role",it.role).put("content",it.content)) }
        }
        while (recent.isNotEmpty() && (recent.any { it.content.toByteArray().size > 8000 } ||
                    array().toString().toByteArray().size > 16000)) {
            require(!strict) { "conversation_limit" }
            recent.removeAt(0); recent.removeAt(0)
        }
        require(array().toString().toByteArray().size<=16000)
        return JSONObject().put("version",1).put("requestId",id).put("messages",array())
            .put("preference",preference).put("deep",deep)
    }
}

/** Retry only the idempotent status GET, once, on known transient transport errors.
 * Never reuse this for activation or Chat POST, which may already have executed. */
internal suspend fun <T> retryStatusRead(onRetry:suspend ()->Unit={},operation:suspend ()->T):T{
    return try{operation()}catch(e:IOException){
        if(e !is java.net.SocketTimeoutException && e !is java.net.SocketException)throw e
        currentCoroutineContext().ensureActive()
        onRetry()
        delay(250)
        operation()
    }
}

internal class CherryAiClient {
    companion object {
        suspend fun activate(grant:String,onHttp:suspend (Int)->Unit = {}):String = withContext(Dispatchers.IO) {
            if(!tokenPattern.matches(grant))throw CherryFailure("invalid_activation_file")
            val c=URL(CHERRY_ORIGIN+"/v1/lite/activate").openConnection() as HttpsURLConnection
            try {
                c.instanceFollowRedirects=false
                c.connectTimeout=10000;c.readTimeout=10000
                c.requestMethod="POST";c.doOutput=true
                c.setRequestProperty("Content-Type","application/json")
                val body=JSONObject().put("grant",grant).toString().toByteArray(StandardCharsets.UTF_8)
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use{it.write(body)}
                val http=c.responseCode
                onHttp(http)
                when(http){
                    200->{
                        val bytes=c.inputStream.use{CherryActivationFile.read(it,512,"invalid_activation_reply")}
                        val reply=JSONObject(bytes.toString(StandardCharsets.UTF_8))
                        val credential=reply.optString("credential")
                        if(reply.optString("status")!="ready"||!tokenPattern.matches(credential))throw CherryFailure("invalid_activation_reply")
                        credential
                    }
                    400,401->throw CherryFailure("invalid_activation_file")
                    409->throw CherryFailure("activation_used")
                    410->throw CherryFailure("activation_expired")
                    404,503->throw CherryFailure("activation_unavailable")
                    else->throw CherryFailure("activation_http_error")
                }
            }finally{c.disconnect()}
        }
        suspend fun verify(token: String, onRetry:suspend ()->Unit={}, onHttp: suspend (Int)->Unit = {}): Int = withContext(Dispatchers.IO) {
            require(tokenPattern.matches(token))
            retryStatusRead(onRetry){
            val c=URL(CHERRY_ORIGIN+"/v1/lite/status?capabilities=history&historyBatch=1&typedReads=1&directoryReads=1&agentLoop=1&compoundReads=1&entryDraft=1&entryConfirm=1&entryBatch=1&entryMutation=1&directoryProfile=1&directoryProfileConfirm=1&customerStatement=1&readDays=1&agentReport=1").openConnection() as HttpsURLConnection
            try {
                c.instanceFollowRedirects=false
                c.connectTimeout=10000
                c.readTimeout=10000
                c.setRequestProperty("Authorization","Bearer $token")
                val http=c.responseCode
                onHttp(http)
                when(http){
                    200->{
                        val reply=c.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readLine() }
                        if(reply==null||reply.length>1000||JSONObject(reply).optString("status")!="ready")throw CherryFailure("invalid_status")
                        JSONObject(reply).optInt("version",1).takeIf { it in 1..17 } ?: throw CherryFailure("invalid_status")
                    }
                    401->throw CherryFailure("unauthorized")
                    404,503->throw CherryFailure("disabled")
                    else->throw CherryFailure("http_error")
                }
            }finally{c.disconnect()}
            }
        }
    }
    private val active = AtomicReference<HttpsURLConnection?>(null)
    private val canceled = AtomicBoolean(false)
    fun cancel() { canceled.set(true); runCatching { active.getAndSet(null)?.disconnect() } }
    suspend fun ask(token: String, messages: List<CherryMessage>, question: String, preference: String,
                    deep: Boolean, nativeRead: suspend (String) -> JSONObject,
                    typedRead:suspend (String,JSONObject)->JSONObject,
                    chatState:CherryChatState, historyRead:suspend (JSONObject,Int,Int)->JSONObject,
                    questionDay: String? = null,
                    onEvent: suspend (CherryEvent) -> Unit) = withContext(Dispatchers.IO) {
        require(tokenPattern.matches(token))
        val id = UUID.randomUUID().toString()
        onEvent(CherryEvent("request",requestId=id))
        onEvent(CherryEvent("status_check"))
        val version = try{
            verify(token,onRetry={onEvent(CherryEvent("status_retry"))}){http->onEvent(CherryEvent("status_http",httpStatus=http))}
        }catch(e:java.net.SocketTimeoutException){throw CherryFailure("status_timeout")}
        catch(e:java.net.SocketException){throw CherryFailure("status_transport_error")}
        onEvent(CherryEvent("status_ready",protocol=version))
        val payload = CherryConversation.request(messages, question, id, preference, deep, strict=true).put("version",version)
        CherryConversation.attachReadDays(payload, messages, questionDay)
        val memory=chatState.enabledNotes
        val used=CherryContextBudget.estimateHistory(messages)+CherryContextBudget.estimateMemory(memory)
        val available=((chatState.budget-used-8)*2).coerceIn(0,1800)
        if(version>=3){
            payload.put("continuity", CherryConversation.continuity(chatState))
        }
        onEvent(CherryEvent("context",protocol=version,nativeStatus=if(version>=3)"history_enabled" else "history_not_supported",historyBytes=if(version>=3)available else null))
        var continuationCount = 0
        var visible = false
        val statementIdentities = CherryCustomerStatement.Identities(refresh = version >= 16)
        var expectedReceipt: CherryReadReceipt? = null
        var expectedNativeScope:String?=null
        var expectedCompoundCounts:List<Int>?=null
        var expectedDraftState:String?=null
        val nativeScopes=setOf("agents","customers","both")+
            (if(version>=3)setOf("history") else emptySet())+
            (if(version>=6)CherryNativeRead.typedScopes else if(version>=5)CherryNativeRead.v5Scopes else emptySet())+
            (if(version>=8)setOf(CherryCompoundRead.scope) else emptySet())+
            (if(version>=9)setOf(CherryEntryDraft.scope) else emptySet())+
            (if(version>=11)setOf(CherryEntryBatch.scope) else emptySet())+
            (if(version>=12)setOf(CherryEntryMutation.scope,CherryEntryMutation.readScope) else emptySet())+
            (if(version>=13)setOf(CherryDirectoryProfile.scope) else emptySet())+
            (if(version>=15)setOf(CherryCustomerStatement.scope) else emptySet())+
            (if(version>=17)setOf(CherryAgentReport.scope) else emptySet())
        while (true) {
        val body = payload.toString().toByteArray(StandardCharsets.UTF_8)
        val continued=continuationCount>0
        val segment=continuationCount+1
        if(version>=7 && (segment>13 || body.size>92000)) throw CherryFailure("agent_transport_limit")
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
            onEvent(CherryEvent("post_started",segment=segment,payloadBytes=body.size))
            c.outputStream.use { it.write(body) }
            val status = c.responseCode
            onEvent(CherryEvent("chat_http",segment=segment,httpStatus=status))
            if(status != 200) throw CherryFailure(when(status){401->"unauthorized";404,503->"disabled";429->"rate_limited";else->"http_error"})
            if(!c.contentType.orEmpty().startsWith("text/event-stream")) throw CherryFailure("invalid_stream")
            var terminal = false
            var complete = false
            var grant: String? = null
            var readScope: String? = null
            var historyAction:JSONObject?=null
            var historyBytes=0
            val historyMaxHits=if(version>=4)6 else 2
            var typedAction:JSONObject?=null
            var receiptAccepted=!continued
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
                            segment=segment, attempt=e.optInt("attempt",-1).takeIf{it in 1..16},
                            reason=e.optString("reason").takeIf { it.matches(Regex("[a-z0-9_]{1,80}")) }.orEmpty()
                        )
                        when(event.type){
                            "route"->{
                                val sizes=e.optJSONObject("inputBytes")
                                val measured=listOf("payload","fixedInstruction","systemMessage","tools").map{sizes?.optInt(it,-1)?:-1}
                                    .takeIf{values->values.all{it in 0..1000000}&&values[0]>=values[2]&&values[2]>=values[1]}
                                val components=e.optJSONObject("componentBytes")
                                val componentSizes=listOf("priorMessages","question","confirmedNotes","knowledge","nativeResult")
                                    .map{components?.optInt(it,-1)?:-1}.takeIf{it.all{n->n in 0..1000000}}
                                onEvent(event.copy(from=e.optString("from").takeIf { it in listOf("cloudflare","groq") }.orEmpty(),
                                    routePhase=e.optString("phase").takeIf{it in setOf("attempt","fallback")}.orEmpty(),inferenceBytes=measured,
                                    memoryNotes=e.optInt("memoryNotes",-1).takeIf{it in 0..8},componentBytes=componentSizes))
                            }
                            "search"->{
                                val docs=e.optJSONArray("documents") ?: throw CherryFailure("invalid_stream")
                                val ids=(0 until minOf(docs.length(), 53)).map { docs.getString(it) }
                                if(ids.any{!it.matches(Regex("[A-Za-z0-9-]{1,80}"))})throw CherryFailure("invalid_stream")
                                // Optional diagnostics only; older servers omit line metadata.
                                val refs=e.optJSONArray("sources")
                                val sourceRefs=(0 until minOf(refs?.length()?:0,16)).mapNotNull{i->
                                    val ref=refs?.optJSONObject(i)?:return@mapNotNull null
                                    val doc=ref.optString("doc")
                                    val start=ref.optInt("start",-1);val end=ref.optInt("end",-1)
                                    if(doc in ids&&start in 1..100000&&end in start..100000)"$doc:$start-$end" else null
                                }
                                onEvent(event.copy(round=e.optInt("round"),documents=ids,evidenceSources=sourceRefs,
                                    hitCount=e.optInt("hitCount",-1).takeIf{it in 0..1000}))
                            }
                            "usage"->{
                                val input=e.optLong("inputTokens",-1L).takeIf { it>=0 }
                                val output=e.optLong("outputTokens",-1L).takeIf { it>=0 }
                                val actual=e.optString("status")=="actual" && input!=null && output!=null
                                onEvent(event.copy(usageStatus=if(actual)"actual" else "unknown",
                                    inputTokens=if(actual)input else null,outputTokens=if(actual)output else null))
                            }
                            "native_read"->{
                                val scope=e.optString("scope")
                                val value=e.optString("grant")
                                if(version<2||(version<7&&continued)||visible||scope !in nativeScopes||
                                    (version>=7&&(!receiptAccepted||continuationCount>=12))||
                                    value.length>(if(version>=7)56000 else 6500)||!value.matches(Regex("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")))
                                    throw CherryFailure("invalid_stream")
                                if(scope=="history"){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    val budget=e.optInt("historyBytes",-1)
                                    if(budget !in 160..available||!CherryHistoryRead.validAction(action)||
                                        (version>=4&&e.optInt("historyMaxHits",-1)!=historyMaxHits))
                                        throw CherryFailure("invalid_stream")
                                    historyAction=action;historyBytes=budget
                                }else if(scope==CherryCompoundRead.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!CherryCompoundRead.validAction(action))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope in setOf(CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope,CherryDirectoryProfile.scope)){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!when(scope){CherryDirectoryProfile.scope->CherryDirectoryProfile.validAction(action);CherryEntryBatch.scope->CherryEntryBatch.validAction(action);CherryEntryMutation.scope->CherryEntryMutation.validAction(action);else->CherryEntryDraft.validAction(action)})throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope==CherryEntryMutation.readScope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!CherryEntryMutation.validRead(action))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope == CherryAgentReport.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!statementIdentities.permitsReport(action))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope == CherryCustomerStatement.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!statementIdentities.permits(action))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope in CherryNativeRead.typedScopes){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!CherryNativeRead.validTypedAction(scope,action))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }
                                terminal=true;grant=value;readScope=scope
                                onEvent(event.copy(nativeScope=scope,historyBytes=if(scope=="history")historyBytes else null))
                            }
                            "native_result"->{
                                val scope=e.optString("scope")
                                val outcome=e.optString("status")
                                if(!continued||scope!=expectedNativeScope||scope !in nativeScopes||outcome !in setOf("ok","unavailable")||(version>=7&&receiptAccepted))
                                    throw CherryFailure("invalid_stream")
                                if ((version >= 16 || scope == CherryCustomerStatement.scope) &&
                                    expectedReceipt?.accepts(scope, e) != true) throw CherryFailure("invalid_stream")
                                receiptAccepted=true
                                val sources=if(scope=="history"){
                                    val a=e.optJSONArray("sources")?:throw CherryFailure("invalid_stream")
                                    if(a.length()>historyMaxHits)throw CherryFailure("invalid_stream")
                                    (0 until a.length()).map{a.getString(it)}.also{ ids->
                                        if(ids.any{!it.matches(Regex("[a-f0-9-]{36}:[0-9]{1,10}"))})throw CherryFailure("invalid_stream")
                                    }
                                }else emptyList()
                                val returned=e.optInt("historyBytes",-1).takeIf{it>=0}
                                if(scope=="history"&&(returned==null||returned>available))throw CherryFailure("invalid_stream")
                                val counts=if(scope==CherryCompoundRead.scope&&outcome=="ok"){
                                    val a=e.optJSONObject("compoundCounts")?:throw CherryFailure("invalid_stream")
                                    if(a.keys().asSequence().toSet()!=setOf("ok","unavailable","blocked"))throw CherryFailure("invalid_stream")
                                    listOf("ok","unavailable","blocked").map{key->(a.opt(key) as? Int)?.takeIf{it in 0..6}?:throw CherryFailure("invalid_stream")}
                                        .also{if(it!=expectedCompoundCounts||it.sum() !in 2..6)throw CherryFailure("invalid_stream")}
                                }else null
                                if(scope==CherryCompoundRead.scope&&counts!=expectedCompoundCounts)throw CherryFailure("invalid_stream")
                                val draftState=if(scope in setOf(CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope,CherryDirectoryProfile.scope)&&outcome=="ok")e.optString("draftState").takeIf{it in setOf("ready","blocked","rejected")}?:throw CherryFailure("invalid_stream") else null
                                if(scope in setOf(CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope,CherryDirectoryProfile.scope)&&draftState!=expectedDraftState)throw CherryFailure("invalid_stream")
                                onEvent(event.copy(draftState=draftState,compoundCounts=counts,nativeScope=scope,nativeStatus=outcome,historySources=sources,historyBytes=returned,readEmpty=e.opt("readEmpty") as? Boolean,
                                    resolution=if(scope in CherryScopedLedgerRead.scopes)e.optString("resolution").takeIf{it in setOf("not_found","matched","ambiguous")} else null))
                            }
                            "tool_discovery"->{
                                val round=e.optInt("round",-1);val count=e.optInt("hitCount",-1)
                                if(version<7||!receiptAccepted||visible||round !in 1..12||count !in 1..100)
                                    throw CherryFailure("invalid_stream")
                                onEvent(event.copy(round=round,hitCount=count))
                            }
                            "text_delta"->{
                                if(version>=7&&!receiptAccepted)throw CherryFailure("invalid_stream")
                                visible=true;onEvent(event.copy(type="text",text=e.getString("text")))
                            }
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
                if(frame.isNotEmpty() || !terminal || (!complete && grant==null) || (version>=7&&!receiptAccepted)) throw CherryFailure("incomplete")
            }
            if(complete) return@withContext
            val scope=readScope ?: throw CherryFailure("invalid_stream")
            val continuation=grant ?: throw CherryFailure("invalid_stream")
            // Close each segment before its verified read; never replay a Chat POST.
            active.compareAndSet(c,null)
            c.disconnect()
            if(canceled.get())throw CherryFailure("canceled")
            onEvent(CherryEvent("local_read_started",segment=segment,nativeScope=scope))
            val result=when(scope){
                "history"->historyRead(historyAction?:throw CherryFailure("invalid_stream"),historyBytes,historyMaxHits)
                CherryCompoundRead.scope->CherryCompoundRead.execute(typedAction?:throw CherryFailure("invalid_stream")){type,args->
                    if(type in setOf("agents","customers","both"))nativeRead(type) else typedRead(type,args)
                }
                CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope,CherryEntryMutation.readScope,CherryDirectoryProfile.scope->typedRead(scope,typedAction?:throw CherryFailure("invalid_stream"))
                CherryAgentReport.scope, CherryCustomerStatement.scope,
                in CherryNativeRead.typedScopes->typedRead(scope,typedAction?:throw CherryFailure("invalid_stream"))
                else->nativeRead(scope)
            }
            val outcome=result.optString("status").takeIf{it in setOf("ok","unavailable")}.orEmpty()
            val empty=if(outcome!="ok")null else if(scope=="history")result.optJSONArray("hits")?.let{it.length()==0}
                else if(scope in setOf(CherryCompoundRead.scope,CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope,CherryEntryMutation.readScope,CherryDirectoryProfile.scope))null
                else if(scope == CherryAgentReport.scope || scope == CherryCustomerStatement.scope || scope in CherryNativeRead.typedScopes)CherryNativeRead.typedReadEmpty(scope,result)
                else listOf("agents","customers").filter{result.has(it)}.takeIf{it.isNotEmpty()}?.all{result.optLong(it,-1)==0L}
            if (version >= 15) statementIdentities.observe(result, typedAction)
            expectedReceipt = CherryReadReceipt(outcome, empty, CherryScopedLedgerRead.resolution(result))
            expectedCompoundCounts=CherryCompoundRead.counts(result)
            expectedDraftState=if(scope==CherryDirectoryProfile.scope&&outcome=="ok")result.getString("state") else CherryEntryDraft.state(result)
            onEvent(CherryEvent("local_read_finished",draftState=expectedDraftState,compoundCounts=expectedCompoundCounts,segment=segment,nativeScope=scope,nativeStatus=outcome,readEmpty=empty,
                resolution=CherryScopedLedgerRead.resolution(result)))
            if(canceled.get())throw CherryFailure("canceled")
            payload.put("grant",continuation).put("nativeResult",result)
            expectedNativeScope=scope
            continuationCount++
        } finally { active.compareAndSet(c,null); c.disconnect() }
        }
    }
}
