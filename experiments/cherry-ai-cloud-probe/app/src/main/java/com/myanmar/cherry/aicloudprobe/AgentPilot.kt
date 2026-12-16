package com.myanmar.cherry.aicloudprobe

import com.myanmar.cherry.knowledgeprobe.FullKnowledgeCorpus
import com.myanmar.cherry.knowledgeprobe.LocalKnowledgeLibrary
import java.util.UUID

internal data class PilotRead(val query:String,val collection:String,val document:String?=null,val line:Int?=null)
internal data class PilotNext(val next:String,val round:Int,val read:PilotRead)
internal data class PilotMode(val provider:String,val thinking:String,val label:String) {
    val model get()=if(provider=="cloudflare") "@cf/google/gemma-4-26b-a4b-it" else "openai/gpt-oss-120b"
    companion object {
        val choices=listOf(PilotMode("cloudflare","off","Gemma • Thinking off"),
            PilotMode("cloudflare","on","Gemma • Thinking on"),
            PilotMode("groq","low","GPT-OSS • Low"),PilotMode("groq","medium","GPT-OSS • Medium"),
            PilotMode("groq","high","GPT-OSS • High"))
    }
}

internal class AgentPilot(val question:String,val mode:PilotMode,val arm:String,
    private val consent:()->Boolean,private val canceled:()->Boolean,
    private val open:()->LocalKnowledgeLibrary){
    companion object {
        val arms=linkedMapOf("agent" to "Cherry ကိုယ်တိုင် ရှာဖွေမယ်",
            "A" to "မေးခွန်းသက်သက်","B" to "အချက်အလက်ပါ",
            "C" to "မြန်မာဝေါဟာရပါ","D" to "နမူနာပါ","E" to "မူလ v2 ညွှန်ကြားချက်")
    }
    var estimate:Int?=null
        private set
    var waitMs=0L
        private set
    fun recordBudget(input:Int,output:Int,wait:Long){
        require(input>0 && output==2048 && wait in 0L..61000L && (mode.provider=="groq"||wait==0L))
        estimate=input
        waitMs=wait
    }
    val task=UUID.randomUUID().toString()
    var id=UUID.randomUUID().toString()
        private set
    var round=0
        private set
    private val evidence=mutableListOf<FullKnowledgeCorpus.Chunk>()
    private val seen=mutableSetOf<PilotRead>()
    private val library by lazy { open() }
    private var ready=false

    fun guard(){
        require(consent() && !canceled()){"consent_or_canceled"}
    }
    fun start(){
        guard()
        require(!ready && mode in PilotMode.choices && arm in arms)
        require(question.isNotBlank()&&question.length<=320&&question.toByteArray().size<=1200&&'\u0000' !in question)
        if(arm!="A" && arm!="agent"){
            val r=library.startContextTask(task).prepare(id,question,true,true)
            requireNotNull(r){"no_evidence"}
            // Keep the exact same lookup for B through E.
            fixed=r
        }
        ready=true
    }
    private var fixed:LocalKnowledgeLibrary.ContextualKnowledgeRequest?=null
    fun accept(step:PilotNext){
        guard()
        require(ready && arm=="agent" && step.round==round+1 && step.round<=2)
        require(step.next.matches(Regex("read_[a-f0-9-]{36}")) && step.next!=id)
        val a=step.read
        require(seen.add(a))
        val left=3600-evidence.sumOf{it.end-it.start}
        val limit=minOf(left,if(mode.provider=="groq")1200 else 2400)
        val hits=library.agentRead(a.query,a.collection,a.document,a.line,limit,consent(),canceled)
        for(c in hits)if(c !in evidence && evidence.size<8)evidence.add(c)
        guard()
        id=step.next
        round=step.round
    }
    fun references():String{
        val fixedRefs=fixed?.evidenceReferences()
        return fixedRefs?.joinToString("\n"){ "${it["path"]} ${it["startLine"]}–${it["endLine"]} (${it["review"]})" }
            ?:evidence.joinToString("\n"){ "${it.id} ${it.startLine}–${it.endLine} (${it.doc.reviewQueue})" }
    }
    fun request():Map<String,Any>{
        guard()
        require(ready)
        return mapOf("version" to 5,"baseBuild" to LocalKnowledgeLibrary.BASE_BUILD,
            "product" to LocalKnowledgeLibrary.PRODUCT,"knowledge" to LocalKnowledgeLibrary.KNOWLEDGE,
            "taskId" to task,"requestId" to id,"question" to question,"arm" to arm,
            "thinking" to mode.thinking,"provider" to mode.provider,
            "entries" to (fixed?.wireRequest()?.get("entries")?:evidence.map{mapOf("id" to it.id,"start" to it.start,"text" to it.text)}))
    }
    fun verify(requestId:String,taskId:String,provider:String,model:String){
        require(id==requestId && task==taskId && mode.provider==provider && mode.model==model){"wrong_receipt"}
    }
}
