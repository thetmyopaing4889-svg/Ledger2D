package com.myanmar.cherry.knowledgeprobe

import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class CuratedQuestionTest {
    private val root=File("src/main/assets/d2a-curated")
    private val all=setOf("home-summary-states","theme-language","session-terms","control-dimensions","label-catalog-boundary","device-calendar")
    private fun task(scope:Set<String> = all,destination:Destination=Destination.LOCAL)=
        CuratedReview.open(2205,CuratedReview.PRODUCT,CuratedReview.KNOWLEDGE) {
            ByteArrayInputStream(localReviewAsset(it).readBytes())
        }.task(destination,scope)
    private fun candidate(kind:FixtureKind,query:String,id:String){
        val r=task().question(kind,query)
        assertEquals(CuratedReview.QuestionStatus.CANDIDATE,r.status)
        assertEquals(listOf(id),r.ids)
        assertEquals("partial-candidate",r.review);assertEquals("denied",r.egress)
    }
    private fun reject(block:()->Unit){try{block();fail("expected rejection")}catch(_:IllegalArgumentException){}}
    @Test fun summaryQuestion()=candidate(FixtureKind.KNOWLEDGE,"စာရင်းမရှိသေးပါဆိုတာ ဘာကိုဆိုလိုတာလဲ","home-summary-states")
    @Test fun fontQuestion()=candidate(FixtureKind.KNOWLEDGE,"မြန်မာ ဖောင့်ကို ဘယ်လိုသုံးထားလဲ","theme-language")
    @Test fun closureQuestion()=candidate(FixtureKind.KNOWLEDGE,"ပိတ်ရက်နဲ့ ရလဒ်မရသေးတာ တူလား","session-terms")
    @Test fun geometryQuestion()=candidate(FixtureKind.SOURCE,"selector အမြင့် ဘယ်လောက်သတ်မှတ်ထားလဲ","control-dimensions")
    @Test fun labelQuestion()=candidate(FixtureKind.SOURCE,"UiLabelCatalog က parser လား","label-catalog-boundary")
    @Test fun calendarQuestion()=candidate(FixtureKind.SOURCE,"Home က ဖုန်းရက်စွဲကို ဘယ်ကယူတာလဲ","device-calendar")
    @Test fun unknownDoesNotGuess(){
        val r=task().question(FixtureKind.KNOWLEDGE,"ဒီနေ့ စုစုပေါင်း ဘယ်လောက်လဲ")
        assertEquals(CuratedReview.QuestionStatus.UNAVAILABLE,r.status);assertTrue(r.ids.isEmpty())
    }
    @Test fun multipleDoesNotChoose(){
        val r=task().question(FixtureKind.KNOWLEDGE,"မြန်မာဖောင့် နဲ့ ပိတ်ရက် အကြောင်းပြောပါ")
        assertEquals(CuratedReview.QuestionStatus.AMBIGUOUS,r.status)
        assertEquals(setOf("theme-language","session-terms"),r.ids.toSet())
    }
    @Test fun scopeDoesNotLeak(){
        val r=task(setOf("theme-language")).question(FixtureKind.KNOWLEDGE,"ပိတ်ရက်")
        assertEquals(CuratedReview.QuestionStatus.UNAVAILABLE,r.status);assertTrue(r.ids.isEmpty())
    }
    @Test fun wrongKindDoesNotLeak(){
        assertTrue(task().question(FixtureKind.KNOWLEDGE,"UiLabelCatalog").ids.isEmpty())
    }
    @Test fun cloudCannotUseQuestions(){for(d in listOf(Destination.CLOUDFLARE,Destination.GROQ))reject{task(destination=d)}}
    @Test fun canceledAndOversized(){
        val t=task();t.cancel();reject{t.question(FixtureKind.KNOWLEDGE,"ပိတ်ရက်")}
        reject{task().question(FixtureKind.KNOWLEDGE,"x".repeat(321))}
    }
    @Test fun questionConsumesBudget(){
        val t=task();repeat(12){t.question(FixtureKind.KNOWLEDGE,"ပိတ်ရက်")}
        reject{t.question(FixtureKind.KNOWLEDGE,"ပိတ်ရက်")}
    }
}
