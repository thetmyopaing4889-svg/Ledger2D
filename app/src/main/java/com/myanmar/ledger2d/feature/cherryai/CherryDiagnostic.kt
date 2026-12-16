package com.myanmar.ledger2d.feature.cherryai

/** Ephemeral device-observed receipt. Never retains prompt, answer or credentials. */
internal class CherryDiagnostic(private val startedMs: Long, private val preference: String, private val deep: Boolean,
    private val estimatedHistory:Int?=null, private val historyLimit:Int?=null) {
    private var id = ""
    private var firstTextMs: Long? = null
    private var provider = ""
    private var model = ""
    private var finalReason = ""
    private val routeEvents = mutableListOf<String>()
    private val searchEvents = mutableListOf<String>()
    private val nativeEvents = mutableListOf<String>()
    private val usageEvents = mutableListOf<String>()
    fun observe(event: CherryEvent, nowMs: Long){
        if(event.requestId.isNotEmpty())id=event.requestId
        if(event.provider.isNotEmpty()){provider=event.provider;model=event.model}
        when(event.type){
            "route"->if(routeEvents.size<8)routeEvents.add(
                if(event.from.isBlank()) "${event.provider} / ${event.model}"
                else "Fallback: ${event.from} → ${event.provider} (${event.reason.ifBlank{"unknown"}})")
            "search"->if(searchEvents.size<4)searchEvents.add("Read ${if(event.round==0)"preselected" else event.round}: ${event.documents.joinToString(", ").ifBlank{"no matching documents"}}")
            "native_read"->nativeEvents.add("Requested: ${event.nativeScope}")
            "native_result"->nativeEvents.add("Read: ${event.nativeScope} / ${event.nativeStatus}"+
                (event.historyBytes?.let{" / $it bytes / sources: ${event.historySources.joinToString(", ")}"}?:""))
            "context"->nativeEvents.add("Older chat capability: ${event.nativeStatus}")
            "usage"->if(usageEvents.size<8)usageEvents.add(if(event.usageStatus=="actual")
                "${event.provider}: input ${event.inputTokens} / output ${event.outputTokens}"
                else "${event.provider}: unknown")
            "text"->if(firstTextMs==null&&event.text.isNotBlank())firstTextMs=(nowMs-startedMs).coerceAtLeast(0)
            "finish"->finalReason=event.reason
        }
    }
    fun receipt(status: String, nowMs: Long, error: String = ""): String = buildString {
        appendLine("Cherry AI • Last request diagnostics")
        appendLine("Request ID: ${id.ifBlank{"not sent"}}")
        appendLine("Mode: $preference / ${if(deep)"deep" else "normal"}")
        appendLine("Last reported provider: ${provider.ifBlank{"unknown"}}")
        appendLine("Model: ${model.ifBlank{"unknown"}}")
        appendLine("First answer text received (device): ${firstTextMs?.let{"$it ms"}?:"not received"}")
        appendLine("Total elapsed (device): ${(nowMs-startedMs).coerceAtLeast(0)} ms")
        appendLine("Terminal: $status")
        if(finalReason.isNotBlank())appendLine("Finish reason: $finalReason")
        if(error.isNotBlank())appendLine("Detail: $error")
        appendLine("Partial output: ${if(status!="complete"&&firstTextMs!=null)"yes" else "no"}")
        appendLine("Routing:");routeEvents.ifEmpty{listOf("No route reported")}.forEach{appendLine(it)}
        appendLine("Knowledge (Build 2205):");searchEvents.ifEmpty{listOf("No search reported")}.forEach{appendLine(it)}
        appendLine("Native app read:");nativeEvents.ifEmpty{listOf("No native read reported")}.forEach{appendLine(it)}
        if(estimatedHistory!=null)appendLine("Repeated context estimate (UTF-8 byte proxy, not exact tokens): $estimatedHistory / $historyLimit")
        appendLine("Provider-reported tokens (per inference):");usageEvents.ifEmpty{listOf("Unknown / not reported")}.forEach{appendLine(it)}
        append("Quota charge: not exposed; do not infer from token counts.")
    }
}
