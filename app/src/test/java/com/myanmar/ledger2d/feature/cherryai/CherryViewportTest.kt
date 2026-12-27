package com.myanmar.ledger2d.feature.cherryai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CherryViewportTest {
    @Test fun unsentTextReturnsOnceToTheSameChatOnly(){
        val nav=CherryOrigin()
        val question="  မပို့ရသေးတဲ့ မေးခွန်း  "
        nav.unsent.hold("a",question)
        assertEquals(question,nav.unsent.take("a"))
        assertEquals("",nav.unsent.take("a"))
        for(target in listOf("b",null)){
            nav.unsent.hold("a",question)
            assertEquals("",nav.unsent.take(target))
            assertEquals("",nav.unsent.take("a"))
        }
        nav.unsent.hold("a",question)
        nav.unsent.hold("a","")
        assertEquals("",nav.unsent.take("a"))
        assertEquals("",CherryOrigin().unsent.take("a"))
    }
    @Test fun nextPageRequiresASeparateChoiceToIncludeADraft(){
        val text="  ကိန်းဂဏန်းတွေ ရှင်းပြပေးပါ  "
        val page=cherryNextPageQuestion("",false)
        assertTrue(page.isNotBlank())
        assertEquals(page,cherryNextPageQuestion(text,false))
        assertEquals(page,cherryNextPageQuestion(" ",true))
        assertEquals(text.trim(),cherryNextPageQuestion(text,true))
    }

    @Test fun keyboardConsumesOnlyItsRemainingOverlap(){
        // Same keyboard, edge-to-edge vs partially and fully resized hosts.
        for(height in listOf(2048,1984,1700,1300)){
            assertEquals(1300,height-cherryBottomOverlap(2048,height,748,64))
        }
        assertEquals(64,cherryBottomOverlap(2048,2048,0,64))
        assertEquals(0,cherryBottomOverlap(2048,1984,0,64))
        assertEquals(64,cherryBottomOverlap(2048,2048,44,64))
        assertEquals(320,cherryBottomOverlap(320,320,740,0))
    }
    @Test fun legacyResizeAndModernWindowBoundsDoNotDoubleApplyIme(){
        val h=CherryWindowHeight()
        assertEquals(2048,h.resolve(null,2048,2048,0,64))
        for(visible in listOf(1800,1600,1300)){
            val keyboard=2048-visible
            val full=h.resolve(null,visible,visible,keyboard,64)
            assertEquals(0,cherryBottomOverlap(full,visible,keyboard,64))
        }
        assertEquals(1300,h.resolve(1300,2048,1300,340,64))
        assertEquals(1400,h.resolve(null,1400,1400,0,64))
    }

    @Test fun scopedReadsNeverWaitForATapAndCannotAuthorizeWrites(){
        kotlinx.coroutines.runBlocking {
            var prompted=0
            suspend fun permit(scope:String,view:String="")=cherryPermitScopedRead(scope,view){prompted++;false}
            for(scope in listOf("agent_report","customer_statement","session_summary","entry_candidates")){
                assertTrue(permit(scope))
            }
            for(view in listOf("AGENT_PROFILE","CUSTOMER_PROFILE","AGENT_DIGIT_GROUPS","QUICK_REVIEW")){
                assertTrue(permit("dashboard_detail",view))
            }
            for(scope in listOf("entry_mutation","directory_profile","payout_change","unknown")){
                assertTrue(!permit(scope))
            }
            assertEquals(0,prompted)
            assertTrue(!permit("dashboard_detail","SCREEN_HANDOFF"))
            assertTrue(!permit("dashboard_detail","SMART_IMPORT"))
            assertEquals(2,prompted)
        }
    }

    @Test fun ownerWaitIsSeparateFromReadAndDoesNotLeakIntoNextCall(){
        val d=CherryDiagnostic(0,"auto",false)
        fun event(name:String,ms:Long,scope:String="dashboard_detail")=
            d.observe(CherryEvent(name,nativeScope=scope,nativeStatus="ok"),ms)
        event("local_read_started",3087)
        event("review_wait_started",3097)
        event("review_wait_ended",16197)
        event("local_read_finished",16210)
        event("local_read_started",16212,"directory_identity")
        event("local_read_finished",16239,"directory_identity")
        val r=d.receipt("complete",16772)
        assertTrue(r.contains("Owner review wait (device): 13100 ms"))
        assertTrue(r.contains("Elapsed excluding review: 3672 ms"))
        assertTrue(r.contains("Phone read: dashboard_detail / ok / 23 ms"))
        assertTrue(r.contains("Phone read: directory_identity / ok / 27 ms"))
    }
}
