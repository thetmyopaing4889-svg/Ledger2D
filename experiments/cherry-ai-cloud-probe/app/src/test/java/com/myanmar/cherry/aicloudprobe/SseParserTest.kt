package com.myanmar.cherry.aicloudprobe

import java.io.BufferedReader
import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SseParserTest {
    @Test fun parsesMultipleJsonEventsAndDoneMarker() {
        val values = mutableListOf<String>()
        val source = "data: {\"type\":\"start\"}\r\n\r\ndata: {\"type\":\"text_delta\",\"text\":\"က\"}\n\ndata: [DONE]\n\n"
        SseParser.read(BufferedReader(StringReader(source))) { values += it }
        assertEquals(listOf("{\"type\":\"start\"}", "{\"type\":\"text_delta\",\"text\":\"က\"}", "[DONE]"), values)
    }

    @Test fun joinsMultilineDataAndIgnoresComments() {
        val values = mutableListOf<String>()
        SseParser.read(BufferedReader(StringReader(": heartbeat\ndata: first\ndata: second\n\n"))) { values += it }
        assertEquals(listOf("first\nsecond"), values)
    }

    @Test fun rejectsAnEventTruncatedBeforeBlankLine() {
        assertThrows(java.io.EOFException::class.java) {
            SseParser.read(BufferedReader(StringReader("data: {\"type\":\"start\"}"))) { }
        }
    }
}
