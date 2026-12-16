package com.myanmar.ledger2d.feature.cherryai

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.json.JSONObject

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=android.app.Application::class)
class CherryChatArchiveTest {
    @get:Rule val folder=TemporaryFolder()
    @Test fun originalTurnsSurviveReopenAndNewChatAndSearch(){
        val root=folder.newFolder();val a=CherryChatArchive(root);val first=a.load().active.id
        a.append(first,"ဒိုင်စာရင်း အရေးကြီး","စာရင်းအဟောင်း")
        val fresh=a.newChat()
        assertNotEquals(first,fresh.active.id);assertEquals(first,fresh.active.previous)
        val reopened=CherryChatArchive(root)
        assertEquals(fresh.active.id,reopened.load().active.id)
        assertEquals("စာရင်းအဟောင်း",reopened.chats().single().messages[1].content)
        assertTrue(reopened.search("ဒိုင်စာရင်း").any{it.chatId==first&&it.role=="user"})
        val result=CherryHistoryRead.read(reopened,fresh.active.id,JSONObject().put("query","ဒိုင်စာရင်း"),1800)
        assertEquals("ok",result.getString("status"))
        assertEquals(first,result.getJSONArray("hits").getJSONObject(0).getString("chatId"))
        assertTrue(result.toString().toByteArray().size<=1800)
        reopened.deleteChat(first)
        assertTrue(reopened.search("ဒိုင်စာရင်း").isEmpty())
        assertNull(reopened.readSource(first,0))
        assertEquals(fresh.active.id,reopened.load().active.id)
    }
    @Test fun explicitMemoryCanBeCorrectedDisabledAndRemovedWithoutRewritingHistory(){
        val root=folder.newFolder();val a=CherryChatArchive(root);val id=a.load().active.id
        a.append(id,"original question","original answer")
        val m=a.saveMemory(null,"first choice").memories.single()
        a.saveMemory(m.id,"corrected choice");a.configure(5000,false)
        val s=CherryChatArchive(root).load()
        assertFalse(s.memoryEnabled);assertEquals(5000,s.budget)
        assertEquals("corrected choice",s.memories.single().text)
        assertEquals("original answer",s.active.messages[1].content)
        a.removeMemory(m.id)
        assertTrue(a.load().memories.isEmpty())
    }
    @Test fun corruptedStateDoesNotResetOriginalArchive(){
        val root=folder.newFolder();val a=CherryChatArchive(root);val id=a.load().active.id
        a.append(id,"q","answer");val f=root.resolve("chat-$id.json");val before=f.readBytes()
        root.resolve("state.json").writeText("bad json")
        assertThrows(Exception::class.java){CherryChatArchive(root).load()}
        assertArrayEquals(before,f.readBytes())
    }
    @Test fun limitsAreExplicitAndStrictModeNeverSilentlyDropsMessages(){
        val messages=listOf(CherryMessage("user","x".repeat(2400)),CherryMessage("assistant","y".repeat(2400)))
        val a=CherryContextBudget.assess(messages,"q",emptyList(),3000)
        assertTrue(a.warning);assertFalse(a.blocked)
        val bigger=messages+listOf(CherryMessage("user","x".repeat(1000)),CherryMessage("assistant","y".repeat(1000)))
        assertTrue(CherryContextBudget.assess(bigger,"q",emptyList(),3000).blocked)
        val over=(1..10).flatMap{listOf(CherryMessage("user","q"),CherryMessage("assistant","a"))}
        assertThrows(IllegalArgumentException::class.java){CherryConversation.request(over,"q","request_123456789","auto",false,strict=true)}
        assertTrue(CherryContextBudget.assess(over,"q",emptyList(),7000).transportLimit)
    }
    @Test fun activeChatCannotBeReadAsOlderOrDeleted(){
        val a=CherryChatArchive(folder.newFolder());val id=a.load().active.id
        a.append(id,"q","a")
        assertThrows(IllegalArgumentException::class.java){a.deleteChat(id)}
        val result=CherryHistoryRead.read(a,id,JSONObject().put("query","q").put("chatId",id),1800)
        assertEquals(0,result.getJSONArray("hits").length())
    }
    @Test fun savedOwnerNoteSurvivesNewChatReopenAndDoesNotRequireAnotherSave(){
        val root=folder.newFolder();val a=CherryChatArchive(root)
        val first=a.load().active.id
        val note="နမူနာအကြိုက်ဆုံးအရောင်က အပြာရောင်"
        a.saveMemory(null,note)
        a.append(first,"q","a")
        val fresh=a.newChat()
        val reopened=CherryChatArchive(root).load()
        assertEquals(fresh.active.id,reopened.active.id)
        assertEquals(first,reopened.active.previous)
        assertTrue(reopened.memoryEnabled)
        assertEquals(note,reopened.memories.single().text)
        assertTrue(reopened.active.messages.isEmpty())
    }

}
