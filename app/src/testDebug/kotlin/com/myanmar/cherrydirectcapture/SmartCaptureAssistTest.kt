package com.myanmar.cherrydirectcapture

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.BuildConfig
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.feature.cherryai.*
import com.myanmar.ledger2d.feature.main.DirectEntryJournal
import com.myanmar.ledger2d.feature.main.DirectForm
import kotlinx.coroutines.runBlocking
import org.json.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class SmartCaptureAssistTest {
    private val t=ImportTarget(1,2,LocalDate.of(2026,1,1),DrawSession.MORNING,"VIBER","Separate chat")
    private fun action()=JSONObject().put("view","SMART_IMPORT").put("agentId","1").put("customerId","2")
        .put("date","2026-01-01").put("session","MORNING").put("sourceApp","VIBER").put("chatName",t.chat)
    @Test fun demandsAllSixAndNoGuessing(){
        assertEquals(t,ImportTarget.from(action()))
        for(key in ImportTarget.fields)assertNull(ImportTarget.from(action().apply{remove(key)}))
        for(bad in listOf(action().put("save",true),action().put("date","2026-01-03"),action().put("sourceApp","other"),
            action().put("chatName"," "),action().put("agentId",1)))assertFalse(CherryDashboardRead.validAction(bad))
        assertFalse(SmartSession.free(DirectForm(1,2,t.date.toString(),t.session,captureToken="older")))
    }
    @Test fun halfOpenLocalTimesAndUnknownEvidence(){
        val evening=t.copy(session=DrawSession.EVENING)
        fun state(target:ImportTarget,v:String)=SessionEvidence.classify(target,t.date,SessionEvidence.time(v)).name
        assertEquals("INSIDE",state(t,"12:00 AM"))
        assertEquals("INSIDE",state(t,"၁၁:၅၉:၅၉"))
        assertEquals("OUTSIDE",state(t,"12:00 PM"))
        assertEquals("INSIDE",state(evening,"12:00"))
        assertEquals("OUTSIDE",state(evening,"16:30"))
        assertEquals("UNKNOWN",state(evening,"24:67"))
        assertEquals("UNKNOWN",SessionEvidence.classify(t,null,LocalTime.MIDNIGHT).name)
        assertNull(SessionEvidence.day("31.02.2026",1))
        assertNull(SessionEvidence.day("Today",0))
    }
    private fun row(i:Int)=JSONObject().put("body","12 100").put("original","12 100").put("source","7:"+i)
        .put("sent_time","09:15").put("include",true)
    @Test fun suggestionsAreOptInAndRespectRepeatMultiplicity(){
        val evidence=ImportSnapshot(t,"A/B",listOf(ImportRecord(1,1,"12 100")))
        fun node(type:String,y:Int)=JSONObject().put("view_id",t.pkg+":id/"+type).put("text","1.1.2026")
            .put("bounds",JSONArray().put(0).put(y).put(90).put(y+8))
        val nodes=JSONArray().put(node("date_header",0)).put(node("message",10)).put(node("message",20)).put(node("message",30))
        val raw=JSONArray().put(JSONObject().put("capture",7).put("nodes",nodes))
        val rows=JSONArray().put(row(2)).put(row(3)).put(row(4).put("sent_time","12:00"))
        val review=SmartCompare("si_test",evidence,raw,rows)
        assertEquals(2,review.exclusions())
        assertTrue(rows.getJSONObject(0).getBoolean("include"))
        review.applyTo(rows)
        assertFalse(rows.getJSONObject(0).getBoolean("include"))
        assertTrue(rows.getJSONObject(1).getBoolean("include"))
        assertFalse(rows.getJSONObject(2).getBoolean("include"))
        nodes.put(0,node("message",0))
        assertEquals(0,SmartCompare("si_test",evidence,raw,JSONArray().put(row(2))).exclusions())
    }
    @Test fun expiresAndOnlyTargetsNativeSearch(){
        val session=SmartSession.Active("si_test",ImportSnapshot(t,"A",emptyList()),17)
        assertTrue(session.validAt(17))
        assertFalse(session.validAt(16))
        assertFalse(session.validAt(17+900000L))
        assertTrue(SmartSearchPolicy.permits(t.pkg,t.pkg+":id/search_input","Search"))
        assertFalse(SmartSearchPolicy.permits(t.pkg,t.pkg+":id/message","Search"))
        assertFalse(SmartSearchPolicy.permits(t.pkg,t.pkg+":id/search_input","Message"))
        assertFalse(SmartSearchPolicy.permits("other","android:id/search_src_text","Search"))
    }
    @Test fun messengerRequiresAVisibleDayAndSingleSiblingTimestamp(){
        val target=t.copy(source="MESSENGER")
        val id=target.pkg+":id/"
        assertNull(SessionEvidence.marker(id+"message","09:00",""))
        assertNull(SessionEvidence.marker(id+"message_time","09:00","10:00"))
        assertEquals("09:00",SessionEvidence.marker(id+"message_time","09:00",""))
        fun node(type:String,body:String,path:String,y:Int)=JSONObject().put("view_id",id+type)
            .put("text",body).put("path",path).put("bounds",JSONArray().put(0).put(y).put(50).put(y+5))
        val message=node("message","12 100","0/1/2/3/1",20)
        val stamp=node("message_time","09:00","0/1/2/3/2",30)
        val metadata=JSONArray().put(node("date_header","2026-01-01","0/1/2/0",1)).put(stamp)
        val diagnostic=JSONObject().put("session_markers",metadata)
        val raw=JSONArray().put(JSONObject().put("capture",7).put("nodes",JSONArray().put(message)).put("diagnostic",diagnostic))
        val snapshot=ImportSnapshot(target,"A/B",listOf(ImportRecord(3,1,"12 100")))
        fun exclusions()=SmartCompare("si_test",snapshot,raw,JSONArray().put(row(1))).exclusions()
        assertEquals(1,exclusions())
        diagnostic.put("node_dump_truncated",true)
        assertEquals(0,exclusions())
        diagnostic.put("node_dump_truncated",false)
        metadata.put(stamp)
        assertEquals(0,exclusions())
    }
    @Test fun exactDrawCountOnlyAndNoSilentHandoff()=runBlocking {
        val app=RuntimeEnvironment.getApplication<Application>()
        val db=Room.inMemoryDatabaseBuilder(app,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val c=AppContainer(db)
            val a=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val h=db.customerDao().upsert(CustomerEntity(agentId=a,name="B",createdAt=1,updatedAt=1))
            val target=t.copy(agent=a,customer=h)
            val entry=BetEntryEntity(customerId=h,agentId=a,drawDate=t.date,drawSession=t.session,sourceText="private",createdAt=1,updatedAt=1)
            db.betDao().insertEntry(entry)
            db.betDao().insertEntry(entry.copy(drawSession=DrawSession.EVENING))
            db.betDao().insertEntry(entry.copy(drawDate=t.date.plusDays(1)))
            val result=CherryDashboardRead.read(c,action().put("agentId",a.toString()).put("customerId",h.toString()))
            assertEquals(1,result.getInt("existingCount"))
            assertFalse(result.toString().contains("private"))
            assertNull(target.copy(agent=a+1).names(c))
            if(BuildConfig.CHERRY_AI_PREVIEW){
                DirectEntryJournal.clear(app)
                val start=SmartSession.begin(app,target.snapshot(c))
                app.getSharedPreferences("direct_capture_scope",Context.MODE_PRIVATE).edit().putString("token",start.captureToken).commit()
                assertTrue(SmartCompare.allows(app,t.pkg,t.chat))
                assertFalse(SmartCompare.allows(app,t.pkg,"B"))
                assertFalse(SmartCompare.allows(app,"com.facebook.orca",t.chat))
                assertTrue(runCatching{SmartSession.begin(app,target.snapshot(c))}.isFailure)
                val raw=JSONArray().put(JSONObject().put("package",t.pkg).put("nodes",JSONArray()))
                assertNull(SmartCompare.create(app,t.pkg,"other",raw,JSONArray()))
                SmartCompare.invalidate(app)
                assertFalse(SmartCompare.allows(app,t.pkg,t.chat))
                assertFalse(DirectEntryJournal.acceptSourceReview(app,"b",t.chat,JSONArray().put(row(2)),t.pkg,true))
                DirectEntryJournal.cancelCapture(app)
                val restarted=SmartSession.begin(app,target.snapshot(c))
                app.getSharedPreferences("direct_capture_scope",Context.MODE_PRIVATE).edit().putString("token",restarted.captureToken).commit()
                val rows=JSONArray().put(row(2))
                assertFalse(DirectEntryJournal.acceptSourceReview(app,"b","B",rows,t.pkg,true))
                assertFalse(DirectEntryJournal.acceptSourceReview(app,"b",t.chat,rows,t.pkg,false))
                assertTrue(DirectEntryJournal.acceptSourceReview(app,"b",t.chat,rows,t.pkg,true))
                assertNull(SmartSession.current(checkNotNull(restarted.captureToken)))
                assertEquals(1,target.snapshot(c).entries.size)
            }
        }finally{DirectEntryJournal.clear(app);db.close()}
    }
}
