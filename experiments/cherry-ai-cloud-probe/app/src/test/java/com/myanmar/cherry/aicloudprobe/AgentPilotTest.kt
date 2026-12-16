package com.myanmar.cherry.aicloudprobe

import com.myanmar.cherry.knowledgeprobe.FullKnowledgeCorpus
import com.myanmar.cherry.knowledgeprobe.LocalKnowledgeLibrary
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class AgentPilotTest {
    private val source by lazy {
        LocalKnowledgeLibrary.openContextOnly(FullKnowledgeCorpus.open { name ->
            File("build/generated/cherryKnowledgeAssets/d2a-corpus",name).inputStream()
        })
    }
    private val mode=PilotMode.choices.first()
    private var consent=true
    private var canceled=false
    private fun pilot(arm:String="agent")=AgentPilot("History Result Update ဘာကွာလဲ",mode,arm,{consent},{canceled}){source}
    private fun step(i:Int,q:String,c:String="knowledge",doc:String?=null,line:Int?=null)=
        PilotNext("read_"+java.util.UUID.randomUUID(),i,PilotRead(q,c,doc,line))
    private fun reject(f:()->Unit){try{f();fail("accepted invalid input")}catch(_:IllegalArgumentException){}}

    @Test fun ordinaryConversationRequiresNoFileOrHit(){
        for(arm in listOf("A","agent")){
            val a=AgentPilot("မင်္ဂလာပါ",mode,arm,{true},{false}){error("unexpected read")}
            a.start()
            assertTrue((a.request()["entries"] as List<*>).isEmpty())
        }
    }
    @Test fun controlsShareTheSamePinnedEvidence(){
        val all=listOf("B","C","D","E").map{val a=pilot(it);a.start();a.request()["entries"]}
        assertEquals(1,all.distinct().size)
        assertEquals(3,(all.first() as List<*>).size)
    }
    @Test fun allDocumentsCanBeAddressedOnlyThroughTheirPinnedIds(){
        val docs=source.documents()
        assertEquals(53,docs.size)
        for(doc in docs){
            val id=doc.path.substringAfterLast('/').removeSuffix(".md")
            val batch=source.agentRead("read","knowledge",id,1,1200,true){false}
            assertEquals(id,batch.single().id)
            assertEquals(doc.blob,batch.single().doc.blob)
        }
        reject{source.agentRead("read","knowledge","../private",1,1200,true){false}}
        reject{source.agentRead("read","glossary","history-recovery",8,1200,true){false}}
    }
    @Test fun twoReadsPreserveEarlierEvidenceAndNeverExceedBudget(){
        val a=pilot();a.start();a.accept(step(1,"History Result Update"))
        val before=a.request()["entries"] as List<*>
        assertEquals(3,before.size)
        a.accept(step(2,"winner","glossary"))
        val after=a.request()["entries"] as List<*>
        assertEquals(before,after.take(3))
        assertTrue(a.references().contains("myanmar-domain-glossary"))
        assertTrue(after.size<=8 && after.sumOf{((it as Map<*,*>)["text"] as String).toByteArray().size}<=3600)
        reject{a.accept(step(3,"Quick Entry"))}
    }
    @Test fun emptyLookupAndWrongIdentityNeverTurnIntoFakeEvidence(){
        val a=pilot();a.start();a.accept(step(1,"qqxzzyyxxnonexistent"))
        assertTrue(a.references().isEmpty())
        reject{a.verify("other",a.task,mode.provider,mode.model)}
        reject{a.verify(a.id,a.task,"groq",mode.model)}
        a.verify(a.id,a.task,mode.provider,mode.model)
        reject{a.accept(step(2,"qqxzzyyxxnonexistent"))}
    }
    @Test fun onlyApprovedReadActionsAndCurrentConsent(){
        val a=pilot();a.start()
        consent=false
        reject{a.request()};reject{a.accept(step(1,"restore"))}
        consent=true
        reject{a.accept(step(1,"write","database"))}
        canceled=true
        reject{a.accept(step(1,"history update"))}
    }
}
