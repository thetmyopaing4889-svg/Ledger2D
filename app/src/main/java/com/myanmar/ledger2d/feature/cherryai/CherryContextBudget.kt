package com.myanmar.ledger2d.feature.cherryai

/** Provisional configurable byte-based proxy, not either provider's tokenizer or quota units.
 * Full system instruction, current question and model output are NOT capped by this history limit. */
internal object CherryContextBudget {
    const val MIN=3000
    const val DEFAULT=6000
    const val MAX=7000
    data class Assessment(val estimated:Int,val limit:Int,val transportLimit:Boolean) {
        val warning get()=estimated.toLong()*100>=limit.toLong()*80
        val blocked get()=estimated>=limit||transportLimit
    }
    fun estimate(text:String)=((text.toByteArray(Charsets.UTF_8).size+1)/2)+8
    fun estimateHistory(messages:List<CherryMessage>)=messages.sumOf{estimate(it.content)}
    fun estimateMemory(memories:List<CherryMemory>)=memories.sumOf{estimate(it.text)+20}
    fun assess(messages:List<CherryMessage>,question:String,memories:List<CherryMemory>,limit:Int):Assessment {
        require(limit in MIN..MAX)
        val size=estimateHistory(messages)+estimateMemory(memories)
        val transport=messages.size>18||messages.any{it.content.toByteArray().size>8000}||
            runCatching{CherryConversation.request(messages,question,"budget_preview_123", "auto",false,strict=true)}.isFailure
        return Assessment(size,limit,transport)
    }
}
