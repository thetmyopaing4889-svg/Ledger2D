package com.myanmar.cherry.knowledgeprobe

import java.io.File
import org.junit.Test
import org.junit.Assert.*

class LocalKnowledgeLibraryTest {
    private fun library()=LocalKnowledgeLibrary.open(CuratedReview.open(2205,CuratedReview.PRODUCT,CuratedReview.KNOWLEDGE){
        File("src/main/assets/d2a-curated",it).inputStream()
    })
    private fun reject(block:()->Unit){try{block();fail("expected rejection")}catch(_:IllegalArgumentException){}}
    private val id="shared-task-00000001"
    @Test fun canonicalCatalog(){val l=library();assertEquals(53,l.documents().size)
        assertEquals(27,l.candidates().size);assertEquals(22,l.candidates().count{it.kind==LocalKnowledgeLibrary.Kind.KNOWLEDGE})
        assertEquals(6,l.candidates().count{it.localBodyAvailable})
        assertTrue(l.documents().all{it.egress=="denied"});assertTrue(l.candidates().all{it.runtime=="not-approved"})}
    @Test fun reusableLocalRead(){val t=library().startLocalTask(id,setOf("session-terms")){0}
        val m=t.question(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"ပိတ်ရက်");assertEquals(LocalKnowledgeLibrary.Status.CANDIDATE,m.status)
        val e=t.read(LocalKnowledgeLibrary.Kind.KNOWLEDGE,m.candidates.single().id)
        assertTrue(e.text.contains("OFF"));assertTrue(e.evidenceOnly);assertEquals("denied",e.egress)}
    @Test fun indexedNotReadable(){val t=library().startLocalTask(id,setOf("history-update-states")){0}
        assertEquals(LocalKnowledgeLibrary.Status.INDEX_ONLY,t.search(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"history-update-states").status)
        reject{t.read(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"history-update-states")}}
    @Test fun scopeAndKind(){val t=library().startLocalTask(id,setOf("session-terms")){0}
        reject{t.read(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"theme-language")}
        reject{t.read(LocalKnowledgeLibrary.Kind.SOURCE,"session-terms")}}
    @Test fun deadlineAndCancel(){var now=0L;val t=library().startLocalTask(id,setOf("session-terms")){now}
        now=5000;reject{t.read(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"session-terms")}
        val u=library().startLocalTask(id,setOf("session-terms")){0};u.cancel();reject{u.question(LocalKnowledgeLibrary.Kind.KNOWLEDGE,"ပိတ်ရက်")}}
    @Test fun unknownScope(){reject{library().startLocalTask(id,setOf("unreviewed-id")){0}}}
}
