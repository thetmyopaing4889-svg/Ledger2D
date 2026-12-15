package com.myanmar.cherry.knowledgeprobe

import java.io.File
import org.junit.Test
import org.junit.Assert.*

class LocalKnowledgeLibraryTest {
    private fun library()=LocalKnowledgeLibrary.open(CuratedReview.open(2205,CuratedReview.PRODUCT,CuratedReview.KNOWLEDGE){
        localReviewAsset(it).inputStream()
    })
    private fun reject(block:()->Unit){try{block();fail("expected rejection")}catch(_:IllegalArgumentException){}}
    private val id="shared-task-00000001"
    @Test fun canonicalCatalog(){val l=library();assertEquals(53,l.documents().size)
        assertEquals(27,l.candidates().size);assertEquals(22,l.candidates().count{it.kind==LocalKnowledgeLibrary.Kind.KNOWLEDGE})
        assertEquals(22,l.candidates().count{it.localBodyAvailable})
        assertTrue(l.documents().all{it.egress=="denied"});assertTrue(l.candidates().all{it.runtime=="not-approved"})}
    @Test fun reusableLocalRead(){val t=library().startLocalTask(id,setOf("session-terms")){0}
        val m=t.question(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"ပိတ်ရက်");assertEquals(LocalKnowledgeLibrary.Status.CANDIDATE,m.status)
        val e=t.read(LocalKnowledgeLibrary.Kind.KNOWLEDGE,m.candidates.single().id)
        assertTrue(e.text.contains("OFF"));assertTrue(e.evidenceOnly);assertEquals("denied",e.egress)}
    @Test fun indexedNotReadable(){val t=library().startLocalTask(id,setOf("entry-import-states")){0}
        assertEquals(LocalKnowledgeLibrary.Status.INDEX_ONLY,t.search(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"entry-import-states").status)
        reject{t.read(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"entry-import-states")}}
    @Test fun scopeAndKind(){val t=library().startLocalTask(id,setOf("session-terms")){0}
        reject{t.read(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"theme-language")}
        reject{t.read(LocalKnowledgeLibrary.Kind.SOURCE,"session-terms")}}
    @Test fun deadlineAndCancel(){var now=0L;val t=library().startLocalTask(id,setOf("session-terms")){now}
        now=5000;reject{t.read(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"session-terms")}
        val u=library().startLocalTask(id,setOf("session-terms")){0};u.cancel();reject{u.question(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"ပိတ်ရက်")}}
    @Test fun unknownScope(){reject{library().startLocalTask(id,setOf("unreviewed-id")){0}}}
    @Test fun expandedKnowledgeAllReadable(){
        val lib=library()
        val all=lib.candidates().filter{it.localBodyAvailable&&it.kind==LocalKnowledgeLibrary.Kind.KNOWLEDGE}
        assertEquals(19,all.size)
        for(c in all){
            val task=lib.startLocalTask(id,setOf(c.id)){0}
            val e=task.read(c.kind,c.id)
            assertEquals(localReviewAsset(c.id+".txt").readText(),e.text)
            assertEquals("denied",e.egress);assertTrue(e.candidate.caveat.isNotBlank())
        }
    }
    @Test fun historyQuestionUsesExistingText(){
        val t=library().startLocalTask(id,setOf("history-update-states")){0}
        val result=t.question(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"history result update ဘယ်လိုအလုပ်လုပ်လဲ")
        assertEquals(LocalKnowledgeLibrary.Status.CANDIDATE,result.status)
        assertTrue(t.read(LocalKnowledgeLibrary.Kind.KNOWLEDGE,result.candidates.single().id).text.contains("archive"))
    }
    @Test fun restrictedEntriesRemainIndexOnly(){
        val lib=library()
        assertEquals(setOf("entry-import-states","backup-confirmation","profile-draft-save","external-closure-projection","calendar-session-display"),
            lib.candidates().filter{!it.localBodyAvailable}.map{it.id}.toSet())
    }

    @Test fun reviewedReleaseUsesExactLocalTextAndVersion() {
        val lib=library()
        for(topic in listOf("home-summary-states","theme-language","session-terms")){
            val t=lib.startLocalTask(id,setOf(topic)){0}
            val r=t.prepareReviewedKnowledge("release-request-0001",topic,true,false)
            assertEquals(3,r.version);assertEquals(2205,r.baseBuild)
            assertEquals(CuratedReview.PRODUCT,r.product);assertEquals(CuratedReview.KNOWLEDGE,r.knowledge)
            assertEquals(topic,r.id);assertEquals(id,r.taskId)
            assertEquals(localReviewAsset(topic+".txt").readText(),r.text)
            assertEquals("reviewed-knowledge-v1",r.consentScope)
            assertTrue(r.cloudflareConsent);assertFalse(r.groqConsent)
            assertEquals(setOf("version","requestId","taskId","baseBuild","product","knowledge","id","text"),r.wireRequest().keys)
            assertEquals(r.text,r.wireRequest()["text"])
            assertEquals(mapOf("version" to 1,"cloudflare" to true,"groq" to false,"scope" to "reviewed-knowledge-v1"),r.wireConsent())
            reject{t.prepareReviewedKnowledge("release-request-0002",topic,true,true)}
        }
    }
    @Test fun releaseRequiresExplicitConsentAndScope(){
        val lib=library()
        val t=lib.startLocalTask(id,setOf("session-terms")){0}
        reject{t.prepareReviewedKnowledge("release-request-0001","session-terms",false,true)}
        reject{t.prepareReviewedKnowledge("release-request-0001","theme-language",true,true)}
        reject{t.prepareReviewedKnowledge(id,"session-terms",true,true)}
        val r=t.prepareReviewedKnowledge("release-request-0001","session-terms",true,true)
        assertTrue(r.groqConsent)
    }
    @Test fun noOtherKnowledgeOrSourceMayBeReleased(){
        val lib=library()
        for(c in lib.candidates().filter{it.id !in setOf("home-summary-states","theme-language","session-terms")}){
            val t=lib.startLocalTask(id,setOf(c.id)){0}
            reject{t.prepareReviewedKnowledge("release-request-0001",c.id,true,true)}
        }
    }
    @Test fun canceledAndExpiredReleaseFails(){
        val lib=library();var now=0L
        val a=lib.startLocalTask(id,setOf("session-terms")){now}
        a.cancel();reject{a.prepareReviewedKnowledge("release-request-0001","session-terms",true,true)}
        val b=lib.startLocalTask(id,setOf("session-terms")){now}
        now=5000;reject{b.prepareReviewedKnowledge("release-request-0001","session-terms",true,true)}
    }
}
