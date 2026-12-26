package com.myanmar.ledger2d.feature.cherryai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CherryViewportTest {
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
