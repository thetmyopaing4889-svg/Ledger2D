package com.myanmar.cherry.aicloudprobe

import com.myanmar.cherry.knowledgeprobe.FullKnowledgeCorpus
import com.myanmar.cherry.knowledgeprobe.LocalKnowledgeLibrary
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ContextualProbeTest {
    private fun library()=LocalKnowledgeLibrary.openContextOnly(FullKnowledgeCorpus.open { name ->
        File("build/generated/cherryKnowledgeAssets/d2a-corpus",name).inputStream()
    })
    @Test fun actualQuestionAndContextOnlyWireEnvelope() {
        val question="History Result Update ဘယ်လိုအလုပ်လုပ်လဲ"
        val request=requireNotNull(ContextualProbe.prepare(question,true,{false},::library))
        assertNotEquals(request.requestId,request.taskId)
        val wire=request.wireRequest()
        assertEquals(setOf("version","requestId","taskId","baseBuild","product","knowledge","question","entries"),wire.keys)
        assertEquals(4,wire["version"])
        assertEquals(2205,wire["baseBuild"])
        assertEquals(question,wire["question"])
        assertEquals(request.requestId,wire["requestId"])
        assertEquals(request.taskId,wire["taskId"])
        assertEquals(mapOf("version" to 1,"cloudflare" to true,"groq" to true,"scope" to "app-knowledge-v2"),request.wireConsent())
        assertTrue(request.evidenceReferences().isNotEmpty())
        assertTrue(request.evidenceReferences().all{(it["path"] as String).startsWith("docs/cherry-knowledge-2205/")})
        @Suppress("UNCHECKED_CAST") val entries=wire["entries"] as List<Map<String,Any>>
        assertTrue(entries.isNotEmpty()&&entries.all{it.keys==setOf("id","start","text")})
        assertTrue(entries.sumOf{(it["text"] as String).toByteArray(Charsets.UTF_8).size}<=2400)
    }
    @Test fun noConsentNoOpen() {
        try {
            ContextualProbe.prepare("backup restore",false,{false}){error("must not open")}
            fail("expected consent denial")
        } catch(_:IllegalArgumentException){}
    }
    @Test fun canceledAndNoMatchDoNotProduceEnvelope() {
        assertNull(ContextualProbe.prepare("backup restore",true,{true}){error("must not open")})
        var canceled=false
        assertNull(ContextualProbe.prepare("backup restore",true,{canceled}){library().also{canceled=true}})
        assertNull(ContextualProbe.prepare("zzqxxv nonexistentwidget",true,{false},::library))
    }
    @Test fun invalidQuestionNoOpen(){
        for(question in listOf("", "a".repeat(321), "bad\u0000question")){
            try{
                ContextualProbe.prepare(question,true,{false}){error("must not open")}
                fail("expected denial")
            }catch(_:IllegalArgumentException){}
        }
    }
}
