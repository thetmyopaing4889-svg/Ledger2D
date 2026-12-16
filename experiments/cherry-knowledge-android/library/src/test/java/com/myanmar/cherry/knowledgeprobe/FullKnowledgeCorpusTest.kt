package com.myanmar.cherry.knowledgeprobe

import java.io.File
import org.junit.Test
import org.junit.Assert.*

class FullKnowledgeCorpusTest {
    private fun corpusFile(name:String)=File("build/generated/cherryKnowledgeAssets/d2a-corpus",name)
    private fun full()=FullKnowledgeCorpus.open{corpusFile(it).inputStream()}
    private fun library()=LocalKnowledgeLibrary.open(
        CuratedReview.open(2205,CuratedReview.PRODUCT,CuratedReview.KNOWLEDGE){localReviewAsset(it).inputStream()},full())
    private fun reject(block:()->Unit){try{block();fail("expected rejection")}catch(_:IllegalArgumentException){}}
    private val task="contextual-task-0001"
    private val req="contextual-request-0001"

    @Test fun allPinnedDocumentBodiesAndChunksAreVerified(){
        assertEquals(KnowledgeCatalogPins.documents.map{it.path.substringAfterLast('/').removeSuffix(".md")}.toSet(),full().ids)
        assertEquals(53,full().ids.size)
    }
    @Test fun changedBodyOrManifestFailsClosed(){
        reject { FullKnowledgeCorpus.open{name->
            val b=corpusFile(name).readBytes()
            if(name=="foundation.md")b[0]=(b[0].toInt() xor 1).toByte()
            b.inputStream()
        } }
        reject { FullKnowledgeCorpus.open{name->
            if(name=="manifest.tsv")corpusFile(name).readText().replaceFirst("\t0\t","\t1\t").byteInputStream()
            else corpusFile(name).inputStream()
        } }
    }
    @Test fun actualQuestionAndVersionedEvidenceAcrossFullCorpus(){
        val t=library().startContextTask(task,setOf("history-recovery","workflow-settings-recovery")){0}
        val r=requireNotNull(t.prepare(req,"History Result Update ဘယ်လိုအလုပ်လုပ်လဲ",true,true,3600))
        assertEquals("History Result Update ဘယ်လိုအလုပ်လုပ်လဲ",r.wireRequest()["question"])
        assertEquals(4,r.wireRequest()["version"])
        assertEquals("app-knowledge-v2",r.wireConsent()["scope"]);assertEquals(true,r.wireConsent()["groq"])
        val references=r.evidenceReferences()
        assertTrue(references.isNotEmpty())
        assertTrue(references.all{it["path"] in setOf("docs/cherry-knowledge-2205/history-recovery.md","docs/cherry-knowledge-2205/workflow-settings-recovery.md")})
        assertTrue(references.all{it["review"]=="qualified-review"})
        @Suppress("UNCHECKED_CAST") val entries=r.wireRequest()["entries"] as List<Map<String,Any>>
        assertTrue(entries.sumOf{(it["text"] as String).toByteArray().size}<=3600)
        assertTrue(entries.all{it.keys==setOf("id","start","text")})
        reject{t.prepare("contextual-request-0002","History Result Update",true,true)}
    }
    @Test fun accessBeyondPriorThreeTopicsAndSourceKnowledgeBoundary(){
        val l=library()
        for((topic,q) in listOf("quick-entry" to "Quick Entry parser","backup-restore" to "backup restore",
            "database-context" to "database schema","theme-presentation" to "dark mode theme")){
            val t=l.startContextTask(task,setOf(topic)){0}
            val r=requireNotNull(t.prepare(req,q,true,false))
            assertTrue(r.evidenceReferences().all{it["path"]=="docs/cherry-knowledge-2205/$topic.md"})
            assertEquals(false,r.wireConsent()["groq"])
        }
        reject{l.startContextTask(task,setOf("arbitrary-source.kt")){0}}
    }
    @Test fun noMatchConsentCancellationAndDeadline(){
        val l=library()
        assertNull(l.startContextTask(task){0}.prepare(req,"zzqxxv nonexistentwidget",true,false))
        reject{l.startContextTask(task){0}.prepare(req,"backup restore",false,true)}
        val canceled=l.startContextTask(task){0};canceled.cancel()
        reject{canceled.prepare(req,"backup restore",true,true)}
        var now=0L;val t=l.startContextTask(task){now};now=5000
        reject{t.prepare(req,"backup restore",true,true)}
    }

    @Test fun contextOnlyMatchesFullLibraryWithoutCuratedBodies(){
        val isolated=LocalKnowledgeLibrary.openContextOnly(full())
        assertTrue(isolated.candidates().none{it.localBodyAvailable})
        reject{isolated.startLocalTask(task,setOf("session-terms")){0}}
        for(q in listOf("ပိတ်ရက်ဆိုတာ ဘာလဲ","History Result Update ဘယ်လိုအလုပ်လုပ်လဲ","Quick Entry parser")){
            val expected=requireNotNull(library().startContextTask(task){0}.prepare(req,q,true,true))
            val actual=requireNotNull(isolated.startContextTask(task){0}.prepare(req,q,true,true))
            assertEquals(expected.wireRequest(),actual.wireRequest())
            assertEquals(expected.wireConsent(),actual.wireConsent())
            assertEquals(expected.evidenceReferences(),actual.evidenceReferences())
        }
    }

    @Test fun burmeseAliasReusesExactReviewedLineRanges(){
        val l=library()
        val r=requireNotNull(l.startContextTask(task,setOf("myanmar-domain-glossary")){0}
            .prepare(req,"ပိတ်ရက်ဆိုတာ ဘာလဲ",true,true))
        assertTrue(r.evidenceReferences().any{
            it["path"]=="docs/cherry-knowledge-2205/myanmar-domain-glossary.md" &&
            (it["startLine"] as Int)<=13 && (it["endLine"] as Int)>=9
        })
    }

    @Test fun firstAndLaterWithEntryProtectionFitTogether(){
        val l=LocalKnowledgeLibrary.openContextOnly(full())
        for(q in listOf("History Result Update ကို ပထမအကြိမ်နှိပ်တာနဲ့ နောက်တစ်ကြိမ်ထပ်နှိပ်တာ ဘာကွာလဲ။ ရှိပြီးသားစာရင်းတွေ ဘာဖြစ်မလဲ။",
            "အတိတ်ရလဒ်များ အပ်ဒိတ်လုပ်ရန် ထပ်နှိပ်ရင် စာရင်းပျက်မလား")){
            val r=requireNotNull(l.startContextTask(task){0}.prepare(req,q,true,true))
            val refs=r.evidenceReferences()
            assertEquals(listOf(8,12,13),refs.map{it["startLine"]})
            assertTrue(refs.all{it["path"]=="docs/cherry-knowledge-2205/history-recovery.md"})
            @Suppress("UNCHECKED_CAST") val entries=r.wireRequest()["entries"] as List<Map<String,Any>>
            assertEquals(2309,entries.sumOf{(it["text"] as String).toByteArray().size})
        }
    }
    @Test fun heldOutIntentCoverageAndIsolation(){
        val f=full()
        for((q,id,line) in listOf(
            Triple("အမြန်စာရင်း အတည်ပြုရင် သိမ်းပြီးပြီလား","quick-entry",10),
            Triple("ရှင်းတမ်းမှာ ပေါက်ဂဏန်းမဝင်ရင် သုညလား","statement-dashboard",8),
            Triple("Calendar မှာ ပိတ်ရက်ပြလား","workflow-live-result-calendar",17),
            Triple("Restore လုပ်မယ်ဆိုရင်","backup-restore",18),
            Triple("History Update မှာ ဒေတာမစုံတာ ဘာလဲ","workflow-settings-recovery",22))){
            val c=f.select(q,f.ids,emptyList(),1200).first()
            assertEquals(id,c.id);assertTrue(line in c.startLine..c.endLine)
        }
        val constrained=f.select("History Result Update ထပ်နှိပ်မယ်",setOf("quick-entry"),emptyList(),1200)
        assertTrue(constrained.all{it.id=="quick-entry"})
        val multi=f.select("History update နဲ့ restore ဘာကွာလဲ",f.ids,emptyList(),2400)
        assertEquals(listOf("history-recovery","backup-restore"),multi.take(2).map{it.id})
    }
}
