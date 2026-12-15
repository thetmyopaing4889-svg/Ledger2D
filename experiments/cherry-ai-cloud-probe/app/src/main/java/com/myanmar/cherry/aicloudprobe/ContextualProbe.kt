package com.myanmar.cherry.aicloudprobe

import com.myanmar.cherry.knowledgeprobe.LocalKnowledgeLibrary
import java.util.UUID

/** A single owner-initiated read-only Knowledge request. No synthetic fallback. */
internal object ContextualProbe {
    fun prepare(question:String, allowed:Boolean, canceled:()->Boolean,
        library:()->LocalKnowledgeLibrary):LocalKnowledgeLibrary.ContextualKnowledgeRequest? {
        require(allowed){"knowledge_consent_required"}
        require(question.isNotBlank()&&question.length<=320&&
            question.toByteArray(Charsets.UTF_8).size<=1200&&'\u0000' !in question){"question"}
        if(canceled()) return null
        val source=library()
        if(canceled()) return null
        val task=source.startContextTask(UUID.randomUUID().toString())
        try {
            val request=task.prepare(UUID.randomUUID().toString(),question,true,true)
            return request.takeUnless{canceled()}
        } finally {
            task.cancel()
        }
    }
}
