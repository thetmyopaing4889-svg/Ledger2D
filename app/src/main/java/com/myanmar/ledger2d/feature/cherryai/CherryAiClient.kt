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
// Declare wire compatibility only. Credentials, routing and pricing stay at the Gateway.
internal fun cherryProviderModel(provider:String, version:Int):String? = when(provider){
    "cloudflare" -> "@cf/google/gemma-4-26b-a4b-it"
    "groq" -> "openai/gpt-oss-120b"
    "sandbase" -> if(version==55) "deepseek/deepseek-v4.1-flash-1214:free" else null
    else -> null
}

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
    val compoundCounts: List<Int>? = null, val draftState: String? = null,
    val stablePrefixBytes:Int? = null, val cachedInputTokens:Long? = null,
    val contextCompaction:List<Int>? = null, val retryMs:Long? = null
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

    fun captureCalendarDay(today: java.time.LocalDate = java.time.LocalDate.now()): String = today.toString()

    fun attachReadDays(payload: JSONObject, messages: List<CherryMessage>, day: String?, question: String? = null) {
        val version = payload.getInt("version")
        if (version < 16) return
        fun compatible(text: String?, stored: String?): String? =
            if (version >= 24 || text == null || stored == null) stored
            else runCatching { calendarDay(text, java.time.LocalDate.parse(stored)) }.getOrNull()
        val days = JSONArray()
        messages.filter { it.role == "user" }.forEach { days.put(compatible(it.content,it.calendarDay) ?: JSONObject.NULL) }
        days.put(compatible(question,day) ?: JSONObject.NULL)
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
            val c=URL(CHERRY_ORIGIN+"/v1/lite/status?capabilities=history&historyBatch=1&typedReads=1&directoryReads=1&agentLoop=1&compoundReads=1&entryDraft=1&entryConfirm=1&entryBatch=1&entryMutation=1&directoryProfile=1&directoryProfileConfirm=1&customerStatement=1&readDays=1&agentReport=1&reviewedReads=1&voucherPreview=1&settlementPreview=1&quickReview=1&dashboardInventory=1&periodBreakdown=1&modelIntent=1&operationsRead=1&drawOverview=1&settingsRead=1&historyAnalytics=1&detailAnalytics=1&screenHandoff=1&commissionChange=1&commissionSchedule=1&commissionBulk=1&payoutChange=1&sessionRuleChange=1&completionPreview=1&extendedPeriod=1&recordedEntryRead=1&latestVoucher=1&allCustomerHistory=1&optionalSettlementRebate=1&commissionDetail=1&drawReport=1&deferredTools=1&customerWorkspaceReport=1&quickReviewDetail=1&quickReviewPlan=1&customerDigitView=1&homeWeeklyGrid=1&historyStatistics=1&researchDetail=1&successDetail=1&pageResume=1&extendedViews=1&smartImport=1").openConnection() as HttpsURLConnection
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
                        JSONObject(reply).optInt("version",1).takeIf { it in 1..55 } ?: throw CherryFailure("invalid_status")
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
                    reviewedRead: suspend (String,JSONObject)->JSONObject = { scope,_-> JSONObject().put("scope",scope).put("status","unavailable") },
                    pageResume:CherryPageTicket?=null,
                    onPageTickets:(List<CherryPageTicket>)->Unit={},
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
        CherryConversation.attachReadDays(payload, messages, questionDay, question)
        if(pageResume!=null){
            if(version<53)throw CherryFailure("page_resume_unsupported")
            payload.put("pageResume",pageResume.token)
        }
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
            (if(version>=17)setOf(CherryAgentReport.scope) else emptySet())+
            (if(version>=18)setOf(CherryDashboardRead.scope) else emptySet())+
            (if(version>=19)setOf(CherryVoucherPreview.scope) else emptySet())+
            (if(version>=20)CherrySettlementPreview.scopes else emptySet())+
            (if(version>=25)setOf(CherryNativeRead.calendarScope) else emptySet())+
            (if(version>=31)setOf(CherryCommissionChange.scope) else emptySet())+
            (if(version>=34)setOf(CherryPayoutChange.scope) else emptySet())+
            (if(version>=35)setOf(CherrySessionRule.scope) else emptySet())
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
            if(version==55)c.setRequestProperty("X-Cherry-Providers","v1")
            c.setFixedLengthStreamingMode(body.size)
            onEvent(CherryEvent("post_started",segment=segment,payloadBytes=body.size))
            c.outputStream.use { it.write(body) }
            val status = c.responseCode
            onEvent(CherryEvent("chat_http",segment=segment,httpStatus=status))
            if(status != 200) throw CherryFailure(when(status){401->"unauthorized";404,503->"disabled";429->"rate_limited";else->"http_error"})
            if(!c.contentType.orEmpty().startsWith("text/event-stream")) throw CherryFailure("invalid_stream")
            var terminal = false
            var complete = false
            var pageTickets=emptyList<CherryPageTicket>()
            var grant: String? = null
            var readScope: String? = null
            var historyAction:JSONObject?=null
            var historyBytes=0
            val historyMaxHits=if(version>=4)6 else 2
            var typedAction:JSONObject?=null
            var reviewScope=false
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
                        val expected=cherryProviderModel(provider,version) ?: throw CherryFailure("invalid_stream")
                        if(expected!=e.optString("model")) throw CherryFailure("invalid_stream")
                        val event = CherryEvent(
                            type=e.optString("type"), provider=provider, requestId=id, model=expected,
                            segment=segment, attempt=e.optInt("attempt",-1).takeIf{it in 1..16},
                            retryMs=when(val wait=e.opt("retryMs")){
                                is Int->wait.toLong()
                                is Long->wait
                                else->null
                            }?.takeIf{it in 1L..86_400_000L},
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
                                onEvent(event.copy(from=e.optString("from").takeIf { cherryProviderModel(it,version)!=null }.orEmpty(),
                                    routePhase=e.optString("phase").takeIf{it in setOf("attempt","fallback")}.orEmpty(),inferenceBytes=measured,
                                    memoryNotes=e.optInt("memoryNotes",-1).takeIf{it in 0..8},componentBytes=componentSizes,
                                    stablePrefixBytes=if(version>=44&&measured!=null)sizes?.optInt("stablePrefix",-1)?.takeIf{it in measured[1]..measured[2]} else null,
                                    contextCompaction=if(version>=44)e.optJSONObject("contextCompaction")?.let{c->
                                        listOf(c.optInt("repeated",-1),c.optInt("savedBytes",-1)).takeIf{it[0] in 0..100&&it[1] in 0..1000000&&(it[0]==0)==(it[1]==0)}
                                    } else null))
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
                                val cachedRaw=e.opt("cachedInputTokens")
                                val cached=when(cachedRaw){is Int->cachedRaw.toLong();is Long->cachedRaw;else->null}
                                onEvent(event.copy(usageStatus=if(actual)"actual" else "unknown",
                                    inputTokens=if(actual)input else null,outputTokens=if(actual)output else null,
                                    cachedInputTokens=if(version>=44&&provider=="groq"&&actual&&input!=null)cached?.takeIf{it in 0L..input} else null))
                            }
                            "native_read"->{
                                val scope=e.optString("scope")
                                val value=e.optString("grant")
                                if(pageResume!=null&&(scope!=CherryDashboardRead.scope||continuationCount!=0||e.optJSONObject("action")?.let(pageResume::matches)!=true))throw CherryFailure("invalid_stream")
                                if(version<2||(version<7&&continued)||visible||scope !in nativeScopes||
                                    (version>=7&&(!receiptAccepted||continuationCount>=12))||
                                    value.length>(if(version>=7)56000 else 6500)||!value.matches(Regex("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")))
                                    throw CherryFailure("invalid_stream")
                                val reviewedScopes=if(version>=24)setOf(CherryAgentReport.scope,CherryCustomerStatement.scope,"session_summary",CherryEntryMutation.readScope,CherryDashboardRead.scope)
                                    else setOf(CherryAgentReport.scope,CherryEntryMutation.readScope,CherryDashboardRead.scope)
                                if(version>=24&&e.has("reviewScope")!=(scope in reviewedScopes))throw CherryFailure("invalid_stream")
                                if(e.has("reviewScope")){
                                    if(version<18||scope !in reviewedScopes||e.opt("reviewScope")!=true)throw CherryFailure("invalid_stream")
                                    reviewScope=true
                                }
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
                                    if(!CherryEntryMutation.validRead(action,recorded=version>=38,latestExtended=version>=39))throw CherryFailure("invalid_stream")
                                    if(action.has("latestCount")||version>=24){
                                        val pair=JSONObject().put("agentId",action.getString("agentId")).put("customerId",action.getString("customerId"))
                                            .put("start",action.getString("date")).put("end",action.getString("date")).put("session",action.getString("session"))
                                        if(version<18||!reviewScope||!statementIdentities.permits(pair))throw CherryFailure("invalid_stream")
                                    }else if(reviewScope)throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope==CherrySessionRule.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(version<35||!CherrySessionRule.valid(action)||!(if(CherrySessionRule.customer(action))statementIdentities.permits(CherrySessionRule.identity(action)) else statementIdentities.permitsAgent(action.getString("agentId"))))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope==CherryPayoutChange.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(version<34||!CherryPayoutChange.valid(action)||!statementIdentities.permitsAgent(action.getString("agentId")))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope==CherryCommissionChange.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!CherryCommissionChange.valid(action,allowForward=version>=32,allowBulk=version>=33)||!(if(CherryCommissionChange.bulk(action))statementIdentities.permitsAgent(action.getString("agentId")) else statementIdentities.permits(CherryCommissionChange.identity(action))))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope in CherrySettlementPreview.scopes){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    val identity=CherrySettlementPreview.identityAction(scope,action)
                                    val allowed=if(scope==CherrySettlementPreview.agentScope)statementIdentities.permitsReport(identity) else statementIdentities.permits(identity)
                                    if(!CherrySettlementPreview.validAction(scope,action,proposal=version>=36,optionalRate=version>=41)||!allowed)throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope==CherryVoucherPreview.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!CherryVoucherPreview.validAction(action,bound=version>=39)||!statementIdentities.permits(CherryVoucherPreview.identityAction(action)))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope==CherryDashboardRead.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!reviewScope||!CherryDashboardRead.validAction(action)||version<21&&action.optString("view")=="QUICK_REVIEW")throw CherryFailure("invalid_stream")
                                    val identity=CherryDashboardRead.identityAction(action)
                                    if(action.optString("view")==CherryAgentEntryHistory.view&&version<40)throw CherryFailure("invalid_stream")
                                    if(action.optString("view")==CherryAgentDrawReport.view&&version<43)throw CherryFailure("invalid_stream")
                                    val customerWorkspace=action.optString("view") in CherryCustomerWorkspaceReport.views
                                    if(action.optString("view")==ImportTarget.VIEW&&version<55)throw CherryFailure("invalid_stream")
                                    if(action.optString("view") in CherryDashboardRead.extendedViews&&version<54)throw CherryFailure("invalid_stream")
                                    if(action.optString("view") in CherrySuccessDetail.views&&version<52)throw CherryFailure("invalid_stream")
                                    if(action.optString("view") in CherryResearchDetail.views&&version<51)throw CherryFailure("invalid_stream")
                                    if(action.optString("view") in CherryHistoryStatistics.views&&version<50)throw CherryFailure("invalid_stream")
                                    if(action.optString("view")==CherryHomeWeeklyGrid.view&&version<49)throw CherryFailure("invalid_stream")
                                    if(action.optString("view")==CherryCustomerDigitView.view&&version<48)throw CherryFailure("invalid_stream")
                                    if(action.optString("view") in setOf(CherryQuickReview.planView,CherryQuickReview.warningPage)&&version<47)throw CherryFailure("invalid_stream")
                                    if(action.optString("view") in CherryQuickReview.detailViews&&version<46)throw CherryFailure("invalid_stream")
                                    if(customerWorkspace&&version<45)throw CherryFailure("invalid_stream")
                                    val commissionDetail=action.optString("view")==CherryCommissionDetail.view
                                    if(commissionDetail&&version<42)throw CherryFailure("invalid_stream")
                                    val inventory=action.optString("view") in CherryDashboardInventory.views
                                    if(inventory&&version<22)throw CherryFailure("invalid_stream")
                                    val period=action.optString("view") in CherryPeriodBreakdown.views
                                    if(period&&(version<23||!CherryPeriodBreakdown.valid(action,extended=version>=37)))throw CherryFailure("invalid_stream")
                                    val home=action.optString("view")=="HOME_COMMISSION"
                                    if(home&&version<25)throw CherryFailure("invalid_stream")
                                    val overview=action.optString("view") in CherryDrawOverview.views||action.optString("view")==CherryHomeWeeklyGrid.view
                                    if(overview&&version<26)throw CherryFailure("invalid_stream")
                                    val settings=action.optString("view") in CherrySettingsRead.views
                                    if(settings&&version<27)throw CherryFailure("invalid_stream")
                                    val handoff=action.optString("view")==CherryScreenHandoff.view
                                    if(handoff&&version<30)throw CherryFailure("invalid_stream")
                                    val analytics=action.optString("view") in CherryHistoryAnalytics.views
                                    if(action.optString("view") in CherryHistoryAnalytics.detailViews&&version<29)throw CherryFailure("invalid_stream")
                                    if(analytics&&version<28)throw CherryFailure("invalid_stream")
                                    val allowed=if(pageResume!=null)pageResume.matches(action) else if(home||overview||settings||analytics||handoff)true else if(customerWorkspace){
                                        val i=CherryCustomerWorkspaceReport.identity(action)
                                        if(action.has("customerId"))statementIdentities.permits(i) else statementIdentities.permitsReport(i.put("view","REPORT"))
                                    }else if(commissionDetail){
                                        val i=CherryCommissionDetail.identity(action)
                                        if(action.has("customerId"))statementIdentities.permits(i) else statementIdentities.permitsReport(i.put("view","COMMISSION"))
                                    }else if(period){
                                        if(action.has("customerId")){
                                            val pair=JSONObject().put("agentId",action.getString("agentId")).put("customerId",action.getString("customerId"))
                                                .put("start",action.getString("start")).put("end",action.getString("end"))
                                            if(action.has("session"))pair.put("session",action.getString("session"))
                                            statementIdentities.permits(pair,if(version>=37)366L else 31L)
                                        }else !action.has("agentId")||statementIdentities.permitsAgent(action.getString("agentId"))
                                    }else if(inventory)!action.has("agentId")||statementIdentities.permitsAgent(action.getString("agentId"))
                                        else if(action.has("customerId"))statementIdentities.permits(identity.put("customerId",action.getString("customerId")))
                                        else statementIdentities.permitsReport(identity.put("view","REPORT"))
                                    if(!allowed)throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope == CherryAgentReport.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!statementIdentities.permitsReport(action))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if(scope == CherryCustomerStatement.scope){
                                    val action=e.optJSONObject("action")?:throw CherryFailure("invalid_stream")
                                    if(!statementIdentities.permits(action))throw CherryFailure("invalid_stream")
                                    typedAction=action
                                }else if((scope in CherryNativeRead.typedScopes||scope==CherryNativeRead.calendarScope)){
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
                                val draftState=if(scope in setOf(CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope,CherryDirectoryProfile.scope,CherryVoucherPreview.scope,CherrySettlementPreview.agentScope,CherrySettlementPreview.customerScope,CherryCommissionChange.scope,CherryPayoutChange.scope,CherrySessionRule.scope)&&outcome=="ok")e.optString("draftState").takeIf{it in setOf("ready","blocked","rejected")}?:throw CherryFailure("invalid_stream") else null
                                if(scope in setOf(CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope,CherryDirectoryProfile.scope,CherryVoucherPreview.scope,CherrySettlementPreview.agentScope,CherrySettlementPreview.customerScope,CherryCommissionChange.scope,CherryPayoutChange.scope,CherrySessionRule.scope)&&draftState!=expectedDraftState)throw CherryFailure("invalid_stream")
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
                                if(version>=53&&complete)pageTickets=CherryPageTicket.parse(e.optJSONArray("pageTickets"))
                                onEvent(event.copy(type="finish"))
                            }
                            "error"->{
                                val code=e.optString("code","upstream_error").takeIf { it.matches(Regex("[a-z0-9_]{1,80}")) }?:"upstream_error"
                                onEvent(event.copy(reason=code))
                                throw CherryFailure(code)
                            }
                            else->throw CherryFailure("invalid_stream")
                        }
                    }
                }
                if(frame.isNotEmpty() || !terminal || (!complete && grant==null) || (version>=7&&!receiptAccepted)) throw CherryFailure("incomplete")
            }
            if(complete){
                if(pageResume!=null&&continuationCount!=1)throw CherryFailure("invalid_stream")
                onPageTickets(pageTickets);return@withContext
            }
            val scope=readScope ?: throw CherryFailure("invalid_stream")
            val continuation=grant ?: throw CherryFailure("invalid_stream")
            // Close each segment before its verified read; never replay a Chat POST.
            active.compareAndSet(c,null)
            c.disconnect()
            if(canceled.get())throw CherryFailure("canceled")
            onEvent(CherryEvent("local_read_started",segment=segment,nativeScope=scope))
            val result=if(reviewScope) reviewedRead(scope,typedAction?:throw CherryFailure("invalid_stream")) else when(scope){
                "history"->historyRead(historyAction?:throw CherryFailure("invalid_stream"),historyBytes,historyMaxHits)
                CherryCompoundRead.scope->{
                    val compoundRead:suspend ()->JSONObject={CherryCompoundRead.execute(typedAction?:throw CherryFailure("invalid_stream")){type,args->
                    if(type in setOf("agents","customers","both"))nativeRead(type)
                    else if(version>=24&&type=="session_summary"){
                        if(canceled.get())throw kotlinx.coroutines.CancellationException("review canceled")
                        try{reviewedRead(type,args)}
                        catch(e:kotlinx.coroutines.CancellationException){throw e}
                        catch(e:Exception){throw kotlinx.coroutines.CancellationException("review interrupted")}
                    }else typedRead(type,args)
                    }}
                    // All reviews share one bounded continuation window.
                    if(version>=24)kotlinx.coroutines.withTimeout(95000){compoundRead()} else compoundRead()
                }
                CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope,CherryEntryMutation.readScope,CherryDirectoryProfile.scope,CherryVoucherPreview.scope,CherrySettlementPreview.agentScope,CherrySettlementPreview.customerScope,CherryCommissionChange.scope,CherryPayoutChange.scope,CherrySessionRule.scope->typedRead(scope,typedAction?:throw CherryFailure("invalid_stream"))
                CherryAgentReport.scope, CherryCustomerStatement.scope,
                CherryNativeRead.calendarScope, in CherryNativeRead.typedScopes->typedRead(scope,typedAction?:throw CherryFailure("invalid_stream"))
                else->nativeRead(scope)
            }
            val outcome=result.optString("status").takeIf{it in setOf("ok","unavailable")}.orEmpty()
            val empty=if(outcome!="ok")null else if(scope=="history")result.optJSONArray("hits")?.let{it.length()==0}
                else if(scope in setOf(CherryCompoundRead.scope,CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope,CherryEntryMutation.readScope,CherryDirectoryProfile.scope,CherryDashboardRead.scope,CherryVoucherPreview.scope,CherrySettlementPreview.agentScope,CherrySettlementPreview.customerScope,CherryCommissionChange.scope,CherryPayoutChange.scope,CherrySessionRule.scope))null
                else if(scope == CherryAgentReport.scope || scope == CherryCustomerStatement.scope || (scope in CherryNativeRead.typedScopes||scope==CherryNativeRead.calendarScope))CherryNativeRead.typedReadEmpty(scope,result)
                else listOf("agents","customers").filter{result.has(it)}.takeIf{it.isNotEmpty()}?.all{result.optLong(it,-1)==0L}
            if (version >= 15) statementIdentities.observe(result, typedAction)
            expectedReceipt = CherryReadReceipt(outcome, empty, CherryScopedLedgerRead.resolution(result))
            expectedCompoundCounts=CherryCompoundRead.counts(result)
            expectedDraftState=if(scope in setOf(CherryDirectoryProfile.scope,CherryVoucherPreview.scope,CherrySettlementPreview.agentScope,CherrySettlementPreview.customerScope,CherryCommissionChange.scope,CherryPayoutChange.scope,CherrySessionRule.scope)&&outcome=="ok")result.getString("state") else CherryEntryDraft.state(result)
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
