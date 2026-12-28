package com.myanmar.ledger2d.feature.cherryai

/** Ephemeral device-observed receipt. Never retains prompt, answer or credentials. */
internal class CherryDiagnostic(private val startedMs: Long, private val preference: String, private val deep: Boolean,
    private val estimatedHistory:Int?=null, private val historyLimit:Int?=null,
    private val context: ContextInfo?=null, private val build:String="unknown") {
    data class ContextInfo(val historyMessages:Int,val historyUnits:Int,val memoryEnabled:Boolean,
        val memoryNotes:Int,val memoryUnits:Int,val questionBytes:Int,val transportLimit:Boolean)
    private var id = ""
    private var firstTextMs: Long? = null
    private var provider = ""
    private var model = ""
    private var finalReason = ""
    private var protocol:Int?=null
    private var postAttempts=0
    private var toolDiscoveryCount=0
    private var nativeReadCount=0
    private var knowledgeToolCount=0
    private var reviewStart:Long?=null
    private var reviewWait=0L
    private var readWait=0L
    private var localReadStarted:Long?=null
    private var archiveState="not attempted"
    private var modelFinish=false
    private var answerReceived=false
    private val attempts=linkedMapOf<String,String>()
    private val reportedUsage=mutableSetOf<String>()
    private var memoryDelivery="not reported"
    private var historyAllowance:Int?=null
    private var lastStage="preflight"
    private val routeEvents = mutableListOf<String>()
    private val searchEvents = mutableListOf<String>()
    private val nativeEvents = mutableListOf<String>()
    private val usageEvents = mutableListOf<String>()
    private val inferenceSizes = mutableListOf<String>()
    private val contextSizes = linkedMapOf<String,Pair<String,List<Int>>>()
    private val inputUsage = mutableMapOf<String,Long>()
    private val outputUsage = mutableMapOf<String,Long>()
    private val timeline = mutableListOf<String>()
    private fun elapsed(now:Long)=(now-startedMs).coerceAtLeast(0)
    private fun stage(name:String, now:Long, detail:String="") {
        lastStage=name
        if(timeline.size<(if((protocol?:0)>=7)160 else 64))timeline.add("+${elapsed(now)} ms | $name"+if(detail.isBlank())"" else " | $detail")
    }
    private fun inference(event:CherryEvent)=if(event.attempt!=null)" [HTTP ${event.segment} / attempt ${event.attempt}]" else ""
    private fun outcome(event:CherryEvent)=event.nativeStatus.ifBlank{"unknown"}+
        (event.draftState?.let{" / preview "+it+" (not saved)"}?:"")+
        (event.resolution?.let{" / "+it}?: "")+
        (event.compoundCounts?.takeIf{it.size==3}?.let{" / returned ${it[0]}, unavailable ${it[1]}, blocked ${it[2]}"}?:"")+
        readExtent(event)

    private fun readExtent(event: CherryEvent): String {
        if ((protocol ?: 0) < 16) return when(event.readEmpty) {
            true -> " / empty or zero"
            false -> " / nonempty"
            null -> ""
        }
        if (event.nativeStatus != "ok" || event.readEmpty == null) return ""
        // Only structural facts. Keep monetary values and people out of diagnostics.
        return when (event.nativeScope) {
            "history" -> if (event.readEmpty) " / no hits" else " / hits"
            "directory_identity" -> ""
            "agent_report" -> if (event.readEmpty) " / no report rows" else " / report rows present"
            "customer_statement", "session_summary" -> if (event.readEmpty) " / no entries" else " / entries present"
            "agents", "customers", "both" -> if (event.readEmpty) " / zero count" else " / nonzero count"
            "draw_result", "draw_calendar" -> if (event.readEmpty) " / no draw evidence" else " / draw evidence present"
            else -> ""
        }
    }
    fun observe(event: CherryEvent, nowMs: Long){
        if(event.requestId.isNotEmpty())id=event.requestId
        if(event.provider.isNotEmpty()){provider=event.provider;model=event.model}
        when(event.type){
            "request"->stage("Request ID allocated",nowMs)
            "activation_file"->stage("Activation file selected",nowMs)
            "activation_http"->stage("Activation HTTP",nowMs,"${event.httpStatus?:"unknown"}")
            "activation_ready"->stage("Activation exchange completed",nowMs)
            "status_check"->stage("Gateway status check started",nowMs)
            "status_retry"->stage("Gateway status GET retry",nowMs,"transient transport failure; no Chat POST replay")
            "status_http"->stage("Gateway status HTTP",nowMs,"${event.httpStatus?:"unknown"}")
            "status_ready"->{protocol=event.protocol;stage("Gateway ready",nowMs,"protocol ${protocol?:"unknown"}")}
            "context"->{
                protocol=event.protocol?:protocol
                memoryDelivery=if((protocol?:0)>=3)"eligible in payload" else "not supported by negotiated protocol"
                historyAllowance=event.historyBytes
                stage("Context prepared",nowMs,event.nativeStatus)
            }
            "post_started"-> {
                postAttempts++
                stage(if(event.segment>=2)"Continuation POST attempted" else "Chat POST attempted",nowMs,
                    "HTTP ${event.segment} / ${event.payloadBytes?:"unknown"} request bytes")
            }
            "chat_http"->stage("Chat HTTP response",nowMs,"HTTP ${event.segment} / status ${event.httpStatus?:"unknown"}")
            "route"->{
                val entry=if(event.from.isBlank()) "${event.provider} / ${event.model}"+inference(event)
                    else "Fallback: ${event.from} → ${event.provider} (${event.reason.ifBlank{"unknown"}})"+inference(event)
                if(event.routePhase=="attempt"&&event.attempt!=null) {
                    attempts[inference(event)]=event.provider
                    event.memoryNotes?.let{n->
                        memoryDelivery="Gateway composed model input with $n note(s); not proof of model recall"
                    }
                    event.componentBytes?.takeIf{it.size==5}?.let{b->contextSizes[inference(event)]=event.provider to b}
                    event.inferenceBytes?.takeIf{it.size==4}?.let{b->
                        inferenceSizes.add("${event.provider}"+inference(event)+": provider payload ${b[0]} / fixed instruction ${b[1]} / composed system ${b[2]} / tool schema ${b[3]} bytes"+(event.stablePrefixBytes?.let{" / stable system prefix $it bytes (not cache hits)"}?:"")+
                            (event.contextCompaction?.takeIf{it.size==2}?.let{" / exact repeated excerpts ${it[0]} / net compacted ${it[1]} bytes"}?:""))
                    }
                }
                if(routeEvents.size<16)routeEvents.add(entry)
                stage(if(event.from.isBlank())"Provider route" else "Provider fallback",nowMs,entry)
            }
            "search"->{
                if(event.round>0)knowledgeToolCount++
                val label=if(event.round==0)"Server preselection" else "AI-requested search ${event.round}"
                val docs=event.documents.joinToString(", ").ifBlank{"no matching documents"}
                val refs=event.evidenceSources.joinToString(", ").ifBlank{"line references not reported"}
                if(searchEvents.size<(if((protocol?:0)>=7)16 else 8))searchEvents.add("$label: $docs / passages: ${event.hitCount?:"unknown"} / $refs")
                stage(label,nowMs,"documents: ${event.documents.size}")
            }
            "tool_discovery"->{
                toolDiscoveryCount++
                stage("AI tool catalogue requested",nowMs,"available tools: ${event.hitCount?:"unknown"}")
            }
            "native_read"->{
                nativeReadCount++
                nativeEvents.add("Requested: ${event.nativeScope}"+(event.historyBytes?.let{" / allowance $it bytes"}?:""))
                stage("Read requested",nowMs,event.nativeScope)
            }
            "review_wait_started"->{reviewStart=nowMs;stage("Phone review pending",nowMs,event.nativeScope)}
            "review_wait_ended"->{
                reviewStart?.let {
                    val wait=(nowMs-it).coerceAtLeast(0)
                    reviewWait+=wait
                    readWait+=wait
                    stage("Phone review ended",nowMs,event.nativeScope+" / $wait ms")
                }
                reviewStart=null
            }
            "local_read_started"->{readWait=0L;localReadStarted=nowMs;stage("Phone read started",nowMs,event.nativeScope)}
            "local_read_finished"->{
                val duration=localReadStarted?.let{(nowMs-it-readWait).coerceAtLeast(0)}
                if(readWait>0)nativeEvents.add("Phone review wait: $readWait ms (excluded from phone read)")
                nativeEvents.add("Phone read: ${event.nativeScope} / ${outcome(event)} / ${duration?.let{"$it ms"}?:"duration unknown"}")
                stage("Phone read finished",nowMs,event.nativeScope+" / "+outcome(event))
            }
            "native_result"->{
                nativeEvents.add("Gateway accepted read: ${event.nativeScope} / ${outcome(event)}"+
                    (event.historyBytes?.let{" / $it bytes / sources: ${event.historySources.joinToString(", ").ifBlank{"none"}}"}?:""))
                stage("Gateway accepted read",nowMs,event.nativeScope+" / "+outcome(event))
            }
            "usage"->{
                val entry=if(event.usageStatus=="actual"&&event.inputTokens!=null&&event.outputTokens!=null)
                    "${event.provider}: input ${event.inputTokens} / output ${event.outputTokens}"+
                        (if((protocol?:0)>=44&&event.provider=="groq")" / cached input ${event.cachedInputTokens?.takeIf{it in 0L..event.inputTokens}?:"unknown"}" else "")
                    else "${event.provider}: unknown"
                if(event.attempt!=null){
                    reportedUsage.add(inference(event))
                    if(event.usageStatus=="actual"&&event.inputTokens!=null&&event.outputTokens!=null){
                        inputUsage[inference(event)]=event.inputTokens
                        outputUsage[inference(event)]=event.outputTokens
                    }else{
                        inputUsage.remove(inference(event));outputUsage.remove(inference(event))
                    }
                }
                if(usageEvents.size<16)usageEvents.add(entry+inference(event))
                stage("Provider usage reported",nowMs,entry+inference(event))
            }
            "text"->if(firstTextMs==null&&event.text.isNotBlank()){
                firstTextMs=elapsed(nowMs);stage("First answer text received",nowMs)
            }
            "finish"->{finalReason=event.reason;modelFinish=event.reason=="stop";stage("Gateway finish",nowMs,event.reason)}
            "error"->stage("Gateway error event",nowMs)
            "answer_received"->{answerReceived=true;stage("Complete answer received",nowMs)}
            "archive_start"->{archiveState="saving";stage("Archive save started",nowMs)}
            "archive_saved"->{archiveState="saved";stage("Archive saved",nowMs)}
            "archive_failed"->{archiveState="failed";stage("Archive save failed",nowMs)}
            "access_saved"->stage("Connection settings saved",nowMs)
            "preflight_blocked"->stage("Preflight blocked",nowMs)
        }
    }
    fun receipt(status: String, nowMs: Long, error: String = ""): String = buildString {
        appendLine("Cherry AI • Last attempt diagnostics (Preview)")
        appendLine("App build: $build")
        appendLine("Request ID: ${id.ifBlank{"not allocated"}}")
        appendLine("Chat POST attempts (device): $postAttempts")
        if((protocol?:0)>=7){
            appendLine("Observed inference attempts: ${attempts.size}")
            appendLine("Tool requests: native $nativeReadCount / Knowledge $knowledgeToolCount / discovery $toolDiscoveryCount")
        }
        appendLine("Mode: $preference / ${if(deep)"deep" else "normal"}")
        appendLine("Terminal: $status")
        appendLine("Last observed stage: $lastStage")
        if(finalReason.isNotBlank())appendLine("Finish reason: $finalReason")
        if(error.isNotBlank())appendLine("Detail: $error")
        appendLine("Gateway answer stop observed: ${if(modelFinish)"yes" else "no"}")
        appendLine("Complete answer validated by device: ${if(answerReceived)"yes" else "no"}")
        appendLine("Archive persistence: $archiveState")
        appendLine("Partial output: ${if(status!="complete"&&!answerReceived&&firstTextMs!=null)"yes" else "no"}")
        appendLine("First answer text received (device): ${firstTextMs?.let{"$it ms"}?:"not received"}")
        appendLine("Total elapsed (device): ${elapsed(nowMs)} ms")
        if(reviewWait>0){
            appendLine("Owner review wait (device): $reviewWait ms")
            appendLine("Elapsed excluding review: ${(elapsed(nowMs)-reviewWait).coerceAtLeast(0)} ms")
        }
        appendLine()
        appendLine("CONNECTION & ROUTING")
        appendLine("Negotiated protocol: ${protocol?:"unknown"}")
        appendLine("Saved draw / working context read: ${protocol?.let{if(it>=5)"available" else "not supported"}?:"unknown"}")
        appendLine("Exact directory identity / session summary: ${protocol?.let{if(it>=6)"available" else "not supported"}?:"unknown"}")
        appendLine("Compound read capability: ${protocol?.let{if(it>=8)"available" else "not supported"}?:"unknown"}")
        appendLine("Native directory profile preview: ${protocol?.let{if(it>=14)"available (phone confirmation)" else if(it>=13)"available (not saved)" else "not negotiated"}?:"unknown"}")
        appendLine("Native entry corrections: ${protocol?.let{if(it>=12)"available (phone confirmation)" else "not negotiated"}?:"unknown"}")
        appendLine("Native batch entry: ${protocol?.let{if(it>=11)"2–6 messages (one scope)" else "not negotiated"}?:"unknown"}")
        appendLine("Local owner confirmation: ${protocol?.let{if(it>=10)"available (phone only)" else "not negotiated"}?:"unknown"}")
        appendLine("Native entry draft preview: ${protocol?.let{if(it>=9)"available (not saved)" else "not supported"}?:"unknown"}")
        appendLine("Directory read capability: ${protocol?.let{if(it>=2)"available" else "not supported"}?:"unknown"}")
        appendLine("Agent report / commission review: ${protocol?.let{if(it>=17)"available" else "not negotiated"}?:"unknown"}")
        appendLine("Chat completion previews: ${protocol?.let{if(it>=36)"available (owner confirmation)" else "not negotiated"}?:"unknown"}")
        appendLine("Session rules: ${protocol?.let{if(it>=35)"available (owner confirmation)" else "not negotiated"}?:"unknown"}")
        appendLine("Payout change: ${protocol?.let{if(it>=34)"available (owner confirmation)" else "not negotiated"}?:"unknown"}")
        appendLine("Commission bulk: ${protocol?.let{if(it>=33)"available (owner confirmation)" else "not negotiated"}?:"unknown"}")
        appendLine("Commission forward schedule: ${protocol?.let{if(it>=32)"available (owner confirmation)" else "not negotiated"}?:"unknown"}")
        appendLine("Commission draw override: ${protocol?.let{if(it>=31)"available (owner confirmation)" else "not negotiated"}?:"unknown"}")
        appendLine("Native screen handoff: ${protocol?.let{if(it>=30)"available (owner opens)" else "not negotiated"}?:"unknown"}")
        appendLine("Historical detail / Rules Library: ${protocol?.let{if(it>=29)"available (scoped read)" else "not negotiated"}?:"unknown"}")
        appendLine("Historical analytics / success archive: ${protocol?.let{if(it>=28)"available (scoped read)" else "not negotiated"}?:"unknown"}")
        appendLine("App settings / history recovery: ${protocol?.let{if(it>=27)"available (scoped read)" else "not negotiated"}?:"unknown"}")
        appendLine("Home weekly summary / Today Ledger: ${protocol?.let{if(it>=26)"available (scoped read)" else "not negotiated"}?:"unknown"}")
        appendLine("Saved draw calendar / Home commission: ${protocol?.let{if(it>=25)"available" else "not negotiated"}?:"unknown"}")
        appendLine("Model-first intent / reviewed financial reads: ${protocol?.let{if(it>=24)"available" else "not negotiated"}?:"unknown"}")
        val features=listOf(45 to "Customer workspace",46 to "Quick Review digit detail",
            47 to "Quick Review plan and warning pages",48 to "Customer digit view",
            49 to "Home weekly grid",50 to "History statistics",51 to "Research evidence",
            52 to "Better Data archive detail",53 to "Reviewed next page",54 to "Extended dashboard reads",55 to "Smart Import target")
        for((minimum,label) in features){
            val capability=protocol?.let{if(it>=minimum)"available" else "not negotiated"}?:"unknown"
            appendLine("$label: $capability")
        }
        appendLine("Deferred tool discovery: ${protocol?.let{if(it>=44)"available" else "not negotiated"}?:"unknown"}")
        appendLine("Agent draw report: ${protocol?.let{if(it>=43)"available" else "not negotiated"}?:"unknown"}")
        appendLine("Commission detail: ${protocol?.let{if(it>=42)"available (customer-draw pages)" else "not negotiated"}?:"unknown"}")
        appendLine("Optional settlement rebate: ${protocol?.let{if(it>=41)"owner chooses missing rate" else "not negotiated"}?:"unknown"}")
        appendLine("Agent entry history: ${protocol?.let{if(it>=40)"available (recorded customer pages)" else "not negotiated"}?:"unknown"}")
        appendLine("Latest voucher selection: ${protocol?.let{if(it>=39)"available (up to 20, snapshot recheck)" else "not negotiated"}?:"unknown"}")
        appendLine("Recorded entry history: ${protocol?.let{if(it>=38)"available (scoped read and snapshot paging)" else "not negotiated"}?:"unknown"}")
        appendLine("Extended period reports: ${protocol?.let{if(it>=37)"available (up to 366 days, bounded rows)" else "not negotiated"}?:"unknown"}")
        appendLine("Period account / draw breakdown: ${protocol?.let{if(it>=23)"available (scoped read)" else "not negotiated"}?:"unknown"}")
        appendLine("Reviewed directory / agent digit ledger: ${protocol?.let{if(it>=22)"available (scoped read)" else "not negotiated"}?:"unknown"}")
        appendLine("Quick Review scenario summary: ${protocol?.let{if(it>=21)"available (scoped read)" else "not negotiated"}?:"unknown"}")
        appendLine("Reviewed scope / latest selection / dashboard detail: ${protocol?.let{if(it>=18)"available (scoped read)" else "not negotiated"}?:"unknown"}")
        appendLine("Voucher preview: ${protocol?.let{if(it>=19)"available (owner export only)" else "not negotiated"}?:"unknown"}")
        appendLine("Settlement JPEG preview: ${protocol?.let{if(it>=20)"available (owner export and rebate choice)" else "not negotiated"}?:"unknown"}")
        appendLine("Customer statement read: ${protocol?.let{if(it>=15)"available" else "not negotiated"}?:"unknown"}")
        appendLine("Relative read days: ${protocol?.let{if(it>=16)"available" else "not negotiated"}?:"unknown"}")
        appendLine("Older chat batch limit: ${protocol?.let{when{it>=4->"6";it==3->"2";else->"not supported"}}?:"unknown"}")
        appendLine("Older chat capability: ${protocol?.let{if(it>=3)"available" else "not supported"}?:"unknown"}")
        appendLine("Last reported provider: ${provider.ifBlank{"unknown"}}")
        appendLine("Model: ${model.ifBlank{"unknown"}}")
        routeEvents.ifEmpty{listOf("No route reported")}.forEach{appendLine(it)}
        appendLine()
        appendLine("KNOWLEDGE (BUILD 2205)")
        searchEvents.ifEmpty{listOf("No search reported (not proof that evidence was used)")}.forEach{appendLine(it)}
        appendLine()
        appendLine("NATIVE APP / HISTORY READ")
        nativeEvents.ifEmpty{listOf("No native read reported")}.forEach{appendLine(it)}
        appendLine()
        appendLine("CONTEXT & MEMORY")
        if(estimatedHistory!=null)appendLine("Repeated context estimate (UTF-8 byte proxy, not exact tokens): $estimatedHistory / $historyLimit")
        context?.let{
            appendLine("Prior messages: ${it.historyMessages} / estimated units: ${it.historyUnits}")
            appendLine("Memory enabled: ${it.memoryEnabled} / eligible notes: ${it.memoryNotes} / estimated units: ${it.memoryUnits}")
            appendLine("Current question bytes: ${it.questionBytes}")
            appendLine("Transport limit reached: ${it.transportLimit}")
        }
        appendLine("Memory context: $memoryDelivery")
        appendLine("Older-chat retrieval allowance bytes: ${historyAllowance?:"not reported"}")
        appendLine("Measured provider input sizes (UTF-8 bytes, overlapping components, not tokens):")
        inferenceSizes.ifEmpty{listOf("Not reported by this gateway")}.forEach{appendLine(it)}
        appendLine("Context calibration samples (component UTF-8 bytes paired with total provider input tokens):")
        if(contextSizes.isEmpty())appendLine("Not reported by this gateway")
        contextSizes.forEach{(attempt,sample)->
            val (source,b)=sample
            appendLine("$source$attempt: prior text ${b[0]} / question ${b[1]} / confirmed notes JSON ${b[2]} / Knowledge JSON ${b[3]} / native result JSON ${b[4]} bytes; total actual input tokens ${inputUsage[attempt]?:"unknown"}")
        }
        appendLine("Components overlap the measured system/payload. No per-component token count or quota conversion inferred.")
        appendLine(if((protocol?:0)>=44)"Instruction/evidence token breakdown: not exposed. Groq cached input is provider-reported per inference when present; unknown is not zero." else "Instruction / evidence / cached token breakdown: not exposed")
        appendLine()
        appendLine("PROVIDER-REPORTED TOKENS (PER INFERENCE)")
        usageEvents.ifEmpty{listOf("Unknown / not reported")}.forEach{appendLine(it)}
        attempts.filterKeys{it !in reportedUsage}.forEach{(attempt,source)->appendLine("$source: unknown (no usage event)$attempt")}
        if((protocol?:0)>=7){
            val known=attempts.keys.filter{it in inputUsage&&it in outputUsage}
            if(known.isNotEmpty())appendLine("Sum of reported usage: input ${known.sumOf{inputUsage.getValue(it)}} / output ${known.sumOf{outputUsage.getValue(it)}} / ${known.size} of ${attempts.size} attempts")
            if(known.size!=attempts.size||attempts.isEmpty())appendLine("Full request provider token total: unknown (one or more attempts lack actual usage)")
        }
        appendLine("Quota charge: not exposed; do not infer from token counts.")
        appendLine()
        appendLine("DEVICE TIMELINE")
        timeline.ifEmpty{listOf("No stage observed")}.forEach{appendLine(it)}
        appendLine("+${elapsed(nowMs)} ms | Receipt finalized")
        append("Observed events only; answer correctness must be checked separately.")
    }
}

// Protocol errors only. Never display rejected input, credentials or raw responses.
internal fun cherryProviderFailure(code:String?):String? = when(code) {
    "no_free_provider","free_policy_blocked" -> "အခမဲ့ AI ဝန်ဆောင်မှုကို လောလောဆယ် သုံးလို့မရပါ။ App ထဲက စာရင်းတွေကို ဆက်သုံးနိုင်ပါတယ်။"
    "groq_http_413" -> "Groq က မေးခွန်းနဲ့ တွဲပို့တဲ့ အချက်အလက်ပမာဏကို လက်မခံပါ။ Auto နဲ့ ပြန်စမ်းနိုင်ပါတယ်။"
    "groq_http_400","groq_http_422" -> "Groq က တောင်းဆိုချက်ကို လက်မခံပါ။ Auto နဲ့ ပြန်စမ်းနိုင်ပါတယ်။"
    "upstream_rejected" -> "AI ဝန်ဆောင်မှုက တောင်းဆိုချက်ကို လက်မခံပါ။ အသေးစိတ်ကို Diagnostics မှာ ကြည့်နိုင်ပါတယ်။"
    "upstream_auth","groq_key_format","groq_key_missing" -> "AI ဝန်ဆောင်မှုဘက်က ချိတ်ဆက်ခွင့်ကို စစ်ဆေးဖို့ လိုပါတယ်။"
    "upstream_timeout" -> "AI ဝန်ဆောင်မှုကို စောင့်ချိန် ကျော်သွားပါတယ်။"
    else -> null
}
