package com.myanmar.ledger2d.feature.cherryai

import java.io.ByteArrayOutputStream
import javax.crypto.KeyGenerator
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=android.app.Application::class)
class CherryIntegratedUiTest {
    @get:Rule val folder=TemporaryFolder()

    @Test fun tailMeasuresAnOversizedAnswerInsteadOfJumpingToItsFirstLine(){
        assertEquals(720,cherryTailGap(2,3,1120,400))
        assertNull(cherryTailGap(1,3,1120,400))
        assertNull(cherryTailGap(0,0,0,0))
        assertEquals(0,cherryTailGap(2,3,310,400))
    }
    private fun dashboard(view:String):JSONObject{
        val a=JSONObject().put("view",view).put("agentId","7").put("date","2026-12-26").put("session","MORNING")
        return JSONObject().put("scope","dashboard_detail").put("status","ok").put("observedAt",100L).put("action",a)
    }
    @Test fun dashboardCardsPreserveUnconfirmedRateAndCommissionPrecision(){
        val agent=dashboard("AGENT_PROFILE").put("profileRate","80").put("payoutRate",JSONObject.NULL).put("customerCount",0)
        val card=checkNotNull(CherryReportCard.from(agent,"Test"))
        assertEquals(listOf("80","—"),card.totals.map{it.second})
        assertEquals("0",card.details.single().second)
        agent.getJSONObject("action").put("session","unknown")
        assertNull(CherryReportCard.from(agent,"Test"))
        val customer=dashboard("CUSTOMER_PROFILE").put("profileBps",1425).put("commissionBps",0)
        customer.getJSONObject("action").put("customerId","3")
        assertEquals(listOf("14.25%","0%"),checkNotNull(CherryReportCard.from(customer,"Test")).totals.map{it.second})
        assertNull(CherryReportCard.from(customer.put("commissionBps",10001),"Test"))
    }
    @Test fun statementChartUsesActualCompletedAndPendingCounts(){
        val a=JSONObject().put("customerId","4").put("agentId","8").put("start","2026-12-10").put("end","2026-12-14")
        val result=JSONObject().put("scope","customer_statement").put("action",a).put("observedAt",10L).put("status","ok")
            .put("draws",4).put("completed",1).put("pending",3).put("stake","3000").put("payout","0")
            .put("completedStake","1000").put("winningStake","0").put("customerWinLoss","-1000")
        val card=checkNotNull(CherryReportCard.from(result,"Test"))
        assertEquals(0.25f,checkNotNull(card.split).fraction,0.0001f)
        assertEquals("-1,000 ကျပ်",card.totals.last().second)
        assertNull(CherryReportCard.from(result.put("pending",4),"Test"))
        assertNull(CherryReportCard.from(result.put("status","unavailable"),"Test"))
    }
    @Test fun familyDataRoundTripsLocallyAndRejectsInvalidRows(){
        val key=KeyGenerator.getInstance("AES").apply{init(256)}.generateKey()
        val member=CherryFamilyMember("နမူနာ","အဖွဲ့ဝင်")
        val data=CherryFamilyProfile.seal(key,listOf(member))
        assertEquals(listOf(member),CherryFamilyProfile.open(key,data))
        assertFalse(member.copy(name=" ").valid())
        assertFalse(member.copy(relation="a".repeat(61)).valid())
        assertTrue(runCatching{CherryFamilyProfile.seal(key,listOf(member,member))}.isFailure)
    }
    @Test fun protectedBackupRestoresOnlyHistoryWithOptionalDisabledNotes(){
        val first=CherryChatArchive(folder.newFolder())
        first.append(first.load().active.id,"စမ်းသပ်ချက်","နမူနာ","2026-12-26")
        first.saveMemory(null,"သီးသန့်")
        assertTrue(first.portable(false).notes.isEmpty())
        val source=first.portable(true)
        val bytes=ByteArrayOutputStream().also{CherryPortableCodec.save(source,"test-only-secret".toCharArray(),it)}.toByteArray()
        assertTrue(runCatching{CherryPortableCodec.open(bytes.inputStream(),"wrong-example".toCharArray())}.isFailure)
        val data=CherryPortableCodec.open(bytes.inputStream(),"test-only-secret".toCharArray())
        assertEquals(source,data)
        val second=CherryChatArchive(folder.newFolder())
        val previous=second.load()
        val restored=second.merge(data,previous,true)
        assertEquals(previous.active,restored.active)
        assertFalse(restored.memoryEnabled)
        assertTrue(restored.enabledNotes.isEmpty())
        assertEquals("သီးသန့်",restored.memories.single().text)
        assertEquals("2026-12-26",second.chats().single().messages.first().calendarDay)
        assertEquals(0,second.additions(data).size)
        second.merge(data,restored,false)
        assertEquals(1,second.chats().size)
    }
    @Test fun portableRestoreNeverOverwritesNewerChatsOrNotes(){
        val archive=CherryChatArchive(folder.newFolder())
        val id=archive.load().active.id
        val before=archive.append(id,"first","answer")
        val saved=archive.portable(false)
        val current=archive.append(id,"second","answer")
        assertTrue(runCatching{archive.merge(saved,before,false)}.isFailure)
        assertEquals(current,archive.merge(saved,current,false))
        val incomplete=saved.copy(chats=listOf(before.active.copy(messages=before.active.messages.take(1))))
        assertTrue(runCatching{archive.merge(incomplete,current,false)}.isFailure)
        assertEquals(current,archive.load())
    }
}
