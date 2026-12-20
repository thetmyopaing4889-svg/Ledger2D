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


    @Test fun expandedRecapSharesBudgetAcrossPriorUserQuestionsAndKeepsLegacyLimit(){
        val root=folder.newFolder();val a=CherryChatArchive(root);val old=a.load().active.id
        repeat(7){i->a.append(old,"မေးခွန်း $i "+ "အကြောင်း ".repeat(90),"answer $i")}
        val fresh=a.newChat();a.append(fresh.active.id,"active only","active answer")
        val action=JSONObject().put("query","").put("chatId",old)
        val legacy=CherryHistoryRead.read(a,fresh.active.id,action,1800)
        assertTrue(legacy.getJSONArray("hits").length()<=2)
        val batch=CherryHistoryRead.read(a,fresh.active.id,action,1800,6)
        assertEquals("ok",batch.getString("status"))
        val hits=batch.getJSONArray("hits")
        assertEquals(6,hits.length())
        assertTrue(batch.toString().toByteArray().size<=1800)
        for(i in 0 until hits.length()){
            val hit=hits.getJSONObject(i)
            assertEquals(old,hit.getString("chatId"))
            assertEquals("user",hit.getString("role"))
            assertEquals(12-i*2,hit.getInt("index"))
            assertTrue(hit.getString("text").startsWith("မေးခွန်း"))
        }
        val small=CherryHistoryRead.read(a,fresh.active.id,action,160,6)
        assertTrue(small.toString().toByteArray().size<=160)
        assertTrue(small.getString("status")=="unavailable"||small.getJSONArray("hits").length()>=1)
        assertEquals(14,CherryChatArchive(root).chats().single{it.id==old}.messages.size)
    }
    @Test fun expandedSearchPreservesSourceScopeAndMatchesLateTerm(){
        val a=CherryChatArchive(folder.newFolder());val old=a.load().active.id
        a.append(old,"x".repeat(900)+" actual unique term "+ "y".repeat(900),"old answer")
        val fresh=a.newChat();a.append(fresh.active.id,"unique term","active answer")
        val result=CherryHistoryRead.read(a,fresh.active.id,JSONObject().put("query","unknown unique"),1800,6)
        val hits=result.getJSONArray("hits")
        assertEquals(1,hits.length())
        assertEquals(old,hits.getJSONObject(0).getString("chatId"))
        assertTrue(hits.getJSONObject(0).getString("text").contains("unique"))
        val scoped=CherryHistoryRead.read(a,fresh.active.id,JSONObject().put("query","").put("chatId",old).put("index",1),1800,6)
        assertEquals(1,scoped.getJSONArray("hits").length())
        assertEquals(1,scoped.getJSONArray("hits").getJSONObject(0).getInt("index"))
    }

    private fun task() = CherryCheckpoint(java.util.UUID.randomUUID().toString(),
        CherryCheckpointKind.TASK, "ရှင်းတမ်းစစ်ရန်", "ပထမနေ့ စစ်ပြီး", "ဒုတိယနေ့ စစ်မယ်")

    @Test fun taskSurvivesNewChatAndRestartWithoutBecomingHistoryOrOwnerMemory() {
        val root = folder.newFolder()
        val archive = CherryChatArchive(root)
        val active = archive.load().active
        archive.append(active.id, "hello", "answer")
        archive.saveMemory(null, "preference")
        val note = task()
        archive.updateCheckpoint(null, note)
        val decision = CherryCheckpoint(java.util.UUID.randomUUID().toString(),
            CherryCheckpointKind.DECISION, "separate private decision")
        archive.updateCheckpoint(null, decision)
        archive.configure(5000, false)
        val fresh = archive.newChat()
        val reopened = CherryChatArchive(root)
        assertEquals(listOf(decision, note), reopened.checkpoints())
        val draft = reopened.checkpointDraft(note, "")
        assertTrue(draft.contains(note.goal) && draft.contains(note.progress) && draft.contains(note.nextStep))
        assertFalse(draft.contains(decision.goal))
        assertTrue(draft.toByteArray().size <= 8000)
        assertThrows(IllegalArgumentException::class.java) { reopened.checkpointDraft(note, "unsent") }
        assertEquals(fresh, reopened.load())
        assertEquals("preference", fresh.memories.single().text)
        assertTrue(reopened.search("separate private decision").isEmpty())
        assertTrue(reopened.load().active.messages.isEmpty())
    }

    @Test fun staleCompletedAndDeletedTasksCannotBeResumedOrResurrected() {
        val archive = CherryChatArchive(folder.newFolder())
        archive.load()
        val note = archive.updateCheckpoint(null, task()).single()
        val edited = archive.updateCheckpoint(note, note.copy(nextStep = "verify again")).single()
        assertThrows(IllegalStateException::class.java) { archive.updateCheckpoint(note, null) }
        assertThrows(IllegalStateException::class.java) { archive.checkpointDraft(note, "") }
        val done = archive.updateCheckpoint(edited, edited.copy(done = true)).single()
        assertThrows(IllegalArgumentException::class.java) { archive.checkpointDraft(done, "") }
        val open = archive.updateCheckpoint(done, done.copy(done = false)).single()
        assertTrue(archive.checkpointDraft(open, "").contains("verify again"))
        archive.updateCheckpoint(open, null)
        assertThrows(IllegalStateException::class.java) { archive.updateCheckpoint(open, open) }
        assertTrue(archive.checkpoints().isEmpty())
    }

    @Test fun invalidCheckpointOrCorruptStoreDoesNotOverwriteDataOrDisableChat() {
        val root = folder.newFolder()
        val archive = CherryChatArchive(root)
        val state = archive.load()
        val note = task()
        assertThrows(IllegalArgumentException::class.java) { archive.updateCheckpoint(null, note.copy(nextStep = "")) }
        assertThrows(IllegalArgumentException::class.java) { archive.updateCheckpoint(null, note.copy(goal = "က".repeat(401))) }
        val file = root.resolve("checkpoints-v1.json")
        file.writeText("broken")
        assertThrows(Exception::class.java) { archive.updateCheckpoint(null, note) }
        assertEquals("broken", file.readText())
        assertEquals(state, archive.load())
    }

    @Test fun memoryPayloadFollowsCorrectionsToggleAndRemovalAcrossRestart() {
        val root = folder.newFolder()
        val a = CherryChatArchive(root)
        val old = a.load().active.id
        a.append(old, "old transcript", "assistant guess")
        val note = a.saveMemory(null, "old choice").memories.single()
        a.saveMemory(note.id, "ပြင်ထားတဲ့အကြိုက်")
        val fresh = a.newChat().active.id
        fun payload() = CherryConversation.continuity(CherryChatArchive(root).load())
        val updated = payload()
        assertEquals(fresh, updated.getString("active"))
        assertEquals(old, updated.getString("previous"))
        assertEquals("ပြင်ထားတဲ့အကြိုက်", updated.getJSONArray("memory").getJSONObject(0).getString("text"))
        assertFalse(updated.toString().contains("old choice"))
        assertFalse(updated.toString().contains("assistant guess"))
        a.configure(5000, false)
        assertEquals(0, payload().getJSONArray("memory").length())
        assertEquals(0, CherryContextBudget.estimateMemory(a.load().enabledNotes))
        a.configure(5000, true)
        assertEquals(note.id, payload().getJSONArray("memory").getJSONObject(0).getString("id"))
        a.removeMemory(note.id)
        assertEquals(0, payload().getJSONArray("memory").length())
        assertEquals("old transcript", a.readSource(old, 0)?.text)
    }

    @Test fun unavailableSourceIsDifferentFromNoMatchesOnBothProtocols() {
        val a = CherryChatArchive(folder.newFolder())
        val old = a.load().active.id
        a.append(old, "original", "reply")
        val fresh = a.newChat().active.id
        val search = JSONObject().put("query", "absent").put("chatId", old)
        val missing = JSONObject().put("query", "").put("chatId", old).put("index", 4)
        for (limit in listOf(2, 6)) {
            val empty = CherryHistoryRead.read(a, fresh, search, 1800, limit)
            assertEquals("ok", empty.getString("status"))
            assertEquals(0, empty.getJSONArray("hits").length())
            assertEquals("unavailable", CherryHistoryRead.read(a, fresh, missing, 1800, limit).getString("status"))
        }
        a.deleteChat(old)
        for (limit in listOf(2, 6)) {
            val deleted = CherryHistoryRead.read(a, fresh, search, 1800, limit)
            assertEquals("unavailable", deleted.getString("status"))
            assertFalse(deleted.has("hits"))
        }
    }

    @Test fun staleRequestCannotReadTheNewActiveChat() {
        val a = CherryChatArchive(folder.newFolder())
        val first = a.load().active.id
        a.append(first, "old chat", "old answer")
        val next = a.newChat().active.id
        a.append(next, "active private question", "active private answer")
        val action = JSONObject().put("query", "private")
        val result = CherryHistoryRead.read(a, first, action, 1800, 6)
        assertEquals("unavailable", result.getString("status"))
        assertFalse(result.toString().contains("private"))
    }

    @Test fun scopedSearchSurvivesAnUnrelatedUnreadableArchive() {
        val root = folder.newFolder()
        val a = CherryChatArchive(root)
        val broken = a.load().active.id
        a.append(broken, "same", "old")
        val wanted = a.newChat().active.id
        a.append(wanted, "same", "new")
        val current = a.newChat().active.id
        root.resolve("chat-$broken.json").writeText("bad json")
        val action = JSONObject().put("query", "same").put("chatId", wanted)
        val hit = CherryHistoryRead.read(a, current, action, 1800, 6).getJSONArray("hits").getJSONObject(0)
        assertEquals(wanted, hit.getString("chatId"))
        action.put("chatId", broken)
        assertEquals("unavailable", CherryHistoryRead.read(a, current, action, 1800, 6).getString("status"))
        assertEquals("bad json", root.resolve("chat-$broken.json").readText())
    }

    @Test fun tightBurmeseSearchKeepsTheMatchAndLatestCorrectionOrReportsUnavailable() {
        val root = folder.newFolder()
        val a = CherryChatArchive(root)
        val old = a.load().active.id
        val query = "အကြိုက်ဆုံးအရောင်"
        repeat(6) { i -> a.append(old, "က".repeat(400) + query + " $i " + "ခ".repeat(300), "reply") }
        val current = a.newChat().active.id
        val action = JSONObject().put("query", query).put("chatId", old)
        for (limit in listOf(2, 6)) {
            val result = CherryHistoryRead.read(CherryChatArchive(root), current, action, 360, limit)
            assertTrue(result.toString().toByteArray().size <= 360)
            val hits = result.getJSONArray("hits")
            assertEquals(10, hits.getJSONObject(0).getInt("index"))
            assertTrue(hits.getJSONObject(0).getString("text").contains("$query 5"))
            for (i in 0 until hits.length()) assertTrue(hits.getJSONObject(i).getString("text").contains(query))
            val small = CherryHistoryRead.read(a, current, action, 160, limit)
            assertEquals("unavailable", small.getString("status"))
        }
        assertEquals(12, a.chats().single().messages.size)
    }

    @Test fun legacyRecapPreservesQuestionWhenTheLongReplyCannotFit() {
        val a = CherryChatArchive(folder.newFolder())
        val old = a.load().active.id
        a.append(old, "မေးခွန်း ".repeat(100), "အဖြေ ".repeat(100))
        val active = a.newChat().active.id
        val action = JSONObject().put("query", "").put("chatId", old)
        val result = CherryHistoryRead.read(a, active, action, 260, 2)
        assertTrue(result.toString().toByteArray().size <= 260)
        val hit = result.getJSONArray("hits").getJSONObject(0)
        assertEquals("user", hit.getString("role"))
        assertTrue(hit.getString("text").startsWith("မေးခွန်း"))
    }

    @Test fun relativeDaySurvivesCompletionAndReopenWithoutChangingMessageText() {
        val root = folder.newFolder()
        val archive = CherryChatArchive(root)
        val id = archive.load().active.id
        val question = "မနေ့က ညနေပွဲ ရှင်းတမ်း"
        val day = CherryConversation.calendarDay(question, java.time.LocalDate.of(2024,3,1))
        archive.append(id, question, "ထိုးသား ဘယ်သူလဲရှင့်", day)
        val reopened = CherryChatArchive(root)
        val messages = reopened.load().active.messages
        assertEquals(question, messages.first().content)
        assertEquals("2024-03-01", messages.first().calendarDay)
        assertNull(messages.last().calendarDay)
        val reply = "ထိုးသား #၁၂ ပါ"
        val payload = CherryConversation.request(messages,reply,"calendar-test-1234","auto",false,true)
        payload.put("version",15)
        CherryConversation.attachReadDays(payload,messages,null)
        assertFalse(payload.has("readDays"))
        payload.put("version",16)
        CherryConversation.attachReadDays(payload,messages,CherryConversation.calendarDay(reply))
        val days = payload.getJSONArray("readDays")
        assertEquals(2, days.length())
        assertEquals("2024-03-01", days.getString(0))
        assertTrue(days.isNull(1))
        assertEquals(2, payload.getJSONArray("messages").getJSONObject(0).length())
        assertTrue(reopened.newChat().active.messages.isEmpty())
    }

    @Test fun legacyRelativeQuestionsRemainUndatedAndNewDatesUseTheSubmissionDay() {
        val root = folder.newFolder()
        val archive = CherryChatArchive(root)
        archive.append(archive.load().active.id,"မနေ့က မနက်ပွဲ","အဖြေ")
        val messages = CherryChatArchive(root).load().active.messages
        val payload = JSONObject().put("version",16)
        for (q in listOf("ပြီးခဲ့တဲ့ အပတ်", "တစ်နေ့က", "လွန်ခဲ့တဲ့ ၂ ရက်က", "တစ်မြန်နေ့က")) {
            CherryConversation.attachReadDays(payload,messages,
                CherryConversation.calendarDay(q,java.time.LocalDate.of(2027,1,1)))
            val days = payload.getJSONArray("readDays")
            assertTrue(days.isNull(0))
            assertEquals("2027-01-01", days.getString(1))
        }
        assertNull(CherryConversation.calendarDay("၂၀၂၆-၁၂-၁၈ ညနေပွဲ"))
    }
    @Test fun approvedRolloverKeepsExactRecentPairsAndOriginalSource(){
        val root=folder.newFolder();val a=CherryChatArchive(root)
        val original=a.load().active.id
        a.saveMemory(null,"Owner confirmed")
        repeat(7){i->a.append(original,"question $i","answer $i","2024-02-29")}
        val previous=a.load().active.messages
        val next=a.continueChat(original,"follow-up")
        assertEquals(original,next.active.previous)
        assertNotEquals(original,next.active.id)
        assertEquals(previous.takeLast(6),next.active.messages)
        assertEquals(previous,a.chats().first{it.id==original}.messages)
        assertEquals("Owner confirmed",next.enabledNotes.single().text)
        assertEquals(next.active.messages,CherryChatArchive(root).load().active.messages)
        assertThrows(IllegalStateException::class.java){a.continueChat(original,"stale")}
        val older=CherryHistoryRead.read(a,next.active.id,JSONObject().put("query","question 0").put("chatId",original),1800,6)
        assertEquals("ok",older.getString("status"))
        assertTrue(older.getJSONArray("hits").length()>0)
    }
    @Test fun rolloverNeverCutsLargePairOrSkipsPastIt(){
        val a=CherryChatArchive(folder.newFolder());val id=a.load().active.id
        a.configure(3000,true)
        a.append(id,"small question","small answer")
        a.append(id,"large question","z".repeat(9000))
        val old=a.load().active.messages
        val next=a.continueChat(id,"next")
        assertTrue(next.active.messages.isEmpty())
        assertEquals(old,a.chats().first{it.id==id}.messages)
    }
}
