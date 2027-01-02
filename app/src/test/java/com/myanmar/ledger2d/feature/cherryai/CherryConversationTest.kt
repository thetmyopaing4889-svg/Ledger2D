package com.myanmar.ledger2d.feature.cherryai

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=android.app.Application::class)
class CherryConversationTest {
    @Test fun preservesCompleteTurnsAndUserQuestion() {
        val turns=listOf(CherryMessage("user","မင်္ဂလာပါ"),CherryMessage("assistant","မင်္ဂလာပါရှင့်"))
        val body=CherryConversation.request(turns,"History Result Update","request_123456789","auto",false)
        val messages=body.getJSONArray("messages")
        assertEquals(3,messages.length())
        assertEquals("assistant", messages.getJSONObject(1).getString("role"))
        assertEquals("History Result Update",messages.getJSONObject(2).getString("content"))
    }
    @Test fun limitsContextByWholePairs() {
        val turns=(1..12).flatMap{listOf(CherryMessage("user","u".repeat(1000)),CherryMessage("assistant","a".repeat(1000)))}
        val body=CherryConversation.request(turns,"hello","request_123456789","gemma",false)
        val messages=body.getJSONArray("messages")
        assertTrue(messages.toString().toByteArray().size<=16000)
        assertTrue(messages.length()%2==1)
        assertEquals("hello",messages.getJSONObject(messages.length()-1).getString("content"))
    }
    @Test fun previewPackageIsSeparateAndOldDebugRemainsAvailable() {
        val appId = com.myanmar.ledger2d.BuildConfig.APPLICATION_ID
        val expected = when {
            !com.myanmar.ledger2d.BuildConfig.DEBUG -> "com.myanmar.ledger2d"
            !com.myanmar.ledger2d.BuildConfig.CHERRY_AI_PREVIEW -> "com.myanmar.ledger2d.messengerevidence"
            java.lang.Boolean.getBoolean("cherry.test.sideBySide") ->
                "com.myanmar.ledger2d.cherryailite.check" + com.myanmar.ledger2d.BuildConfig.VERSION_CODE
            else -> "com.myanmar.ledger2d.cherryailite"
        }
        assertEquals(expected,appId)
    }
    @Test fun neverAcceptsPartialHistory() {
        assertThrows(IllegalArgumentException::class.java) {
            CherryConversation.request(listOf(CherryMessage("assistant","partial")),"hi","request_123456789","auto",false)
        }
    }
}
