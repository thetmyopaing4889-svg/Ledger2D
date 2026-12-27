package com.myanmar.ledger2d.feature.cherryai

import org.junit.Assert.*
import org.junit.Test

class CherryCheck69Test {
    @Test fun keyboardPanAndResizeCanHappenTogether(){
        val full=2048
        val nav=36
        // Measured keyboard top 1300. The old field ended at y=589
        // with a 23px design margin when the host had moved 688px up.
        val reserved=cherryBottomOverlap(full,full,748,nav)
        assertEquals(589,full-reserved-688-23)
        assertEquals(1277,full-reserved-688+cherryViewportTop(reserved,-688)-23)
        for(ime in listOf(36,100,430,748,851,748,340,36)){
            for(resize in listOf(0,ime/2,ime)){
                val height=full-resize
                val unused=cherryBottomOverlap(full,height,ime,nav)
                for(pan in listOf(0,unused/2,unused)){
                    val top=cherryViewportTop(unused,-pan)
                    assertEquals(0,top-pan)
                    assertEquals(full-ime,top+height-unused-pan)
                }
            }
        }
        assertEquals(0,cherryViewportTop(748,80))
        assertEquals(748,cherryViewportTop(748,-1000))
    }
    @Test fun providerRefusalsDoNotTellTheUserToReconnect(){
        for(code in listOf("upstream_rejected","groq_http_400","groq_http_413","groq_http_422","upstream_auth")){
            val message=checkNotNull(cherryProviderFailure(code))
            assertFalse(message.contains("ပြန်ချိတ်"))
            assertFalse(message.contains("ထပ်မေးကြည့်"))
        }
        assertNull(cherryProviderFailure("unauthorized"))
        assertNull(cherryProviderFailure("untrusted raw response"))
    }
}
