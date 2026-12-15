package com.myanmar.cherry.knowledgeprobe
import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class CuratedReviewTest {
    private val root=File("src/main/assets/d2a-curated")
    private val ids=setOf("home-summary-states","theme-language","session-terms","control-dimensions","label-catalog-boundary","device-calendar")
    private fun open(replace:Map<String,ByteArray> = emptyMap(),build:Int=2205)=
        CuratedReview.open(build,CuratedReview.PRODUCT,CuratedReview.KNOWLEDGE) {
            ByteArrayInputStream(replace[it]?:localReviewAsset(it).readBytes())
        }
    private fun task()=open().task(Destination.LOCAL,ids)
    private fun reject(block:()->Unit){try{block();fail("expected rejection")}catch(_:IllegalArgumentException){}}
    @Test fun allSix(){val t=task();for(id in ids){
        val k=if(id in setOf("control-dimensions","label-catalog-boundary","device-calendar"))FixtureKind.SOURCE else FixtureKind.KNOWLEDGE
        val r=t.read(k,id);assertEquals("partial-candidate",r.status);assertTrue(r.evidenceOnly)
        assertEquals("denied",r.egress);assertEquals("not-approved",r.runtime);assertTrue(r.pin.caveat.isNotBlank())
        assertEquals(root.resolve(id+".txt").readText(),r.text)
    }}
    @Test fun burmeseSearch(){assertTrue(task().search(FixtureKind.KNOWLEDGE,"ပိတ်ရက်").contains("session-terms"))}
    @Test fun sourceSearch(){assertEquals(listOf("control-dimensions"),task().search(FixtureKind.SOURCE,"selectorMinHeight"))}
    @Test fun wrongVersion()=reject{open(build=2206)}
    @Test fun tamper()=reject{open(mapOf("theme-language.txt" to "tamper".toByteArray()))}
    @Test fun appendedByte()=reject{open(mapOf("session-terms.txt" to (root.resolve("session-terms.txt").readBytes()+0.toByte())))}
    @Test fun cloudDenied(){for(d in listOf(Destination.CLOUDFLARE,Destination.GROQ))reject{open().task(d,ids)}}
    @Test fun excludedId()=reject{open().task(Destination.LOCAL,setOf("entry-import-states"))}
    @Test fun scopedRead()=reject{open().task(Destination.LOCAL,setOf("theme-language")).read(FixtureKind.KNOWLEDGE,"session-terms")}
    @Test fun wrongKind()=reject{task().read(FixtureKind.SOURCE,"theme-language")}
    @Test fun cancelStopsRead(){val t=task();t.cancel();reject{t.read(FixtureKind.KNOWLEDGE,"theme-language")}}
    @Test fun payloadBound(){val t=task();repeat(5){t.read(FixtureKind.KNOWLEDGE,"theme-language")};reject{t.read(FixtureKind.KNOWLEDGE,"theme-language")}}
}
