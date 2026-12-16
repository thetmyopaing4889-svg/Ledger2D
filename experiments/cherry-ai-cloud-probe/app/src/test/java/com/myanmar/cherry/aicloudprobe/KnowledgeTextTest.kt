package com.myanmar.cherry.aicloudprobe

import org.junit.Assert.assertEquals
import org.junit.Test

class KnowledgeTextTest {
    @Test fun completedLines(){
        assertEquals("အနှစ်ချုပ်\n• စာရင်း 00\n",KnowledgeText.display("**အနှစ်ချုပ်**\n* **စာရင်း** 00\n"))
    }
    @Test fun preserveExactExpressions(){
        for(s in listOf("30 * 1000 = 30000","x**2 + y**2","**မပြီး","`**code**`","00 R1000","(-5000)"))
            assertEquals(s,KnowledgeText.display(s))
    }
}
