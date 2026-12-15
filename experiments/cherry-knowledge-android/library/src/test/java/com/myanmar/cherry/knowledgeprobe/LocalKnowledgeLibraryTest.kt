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
}
