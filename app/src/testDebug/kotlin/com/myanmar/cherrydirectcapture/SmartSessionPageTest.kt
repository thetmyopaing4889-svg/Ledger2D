package com.myanmar.cherrydirectcapture

import android.app.Application
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.feature.cherryai.ImportTarget
import com.myanmar.cherrydirectcapture.SmartSessionPage.Move
import com.myanmar.cherrydirectcapture.SmartSessionPage.Message
import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class SmartSessionPageTest {
    private val t=ImportTarget(1,2,LocalDate.of(2026,1,1),DrawSession.MORNING,"VIBER","Chat B")
    private val evening=t.copy(session=DrawSession.EVENING)
    private val cursor=SmartSessionPage()
    private fun messages(vararg values:String)=values.mapIndexed{i,s->Message(i+1,t.date.atTime(LocalTime.parse(s)))}
    private fun step(target:ImportTarget,vararg values:String):SmartSessionPage.Decision {
        val rows=messages(*values)
        val d=cursor.decide(target,rows)
        if(d.indices.isNotEmpty()||d.move!=Move.STOP)cursor.commit(SmartSessionPage.Page(d,rows,"0/1"))
        return d
    }

    @Test fun refusesAmbiguousResultsAndUntrustedLists(){
        assertTrue(SmartNavigation.listId(t.pkg,t.pkg+":id/chat_search_results"))
        assertFalse(SmartNavigation.listId(t.pkg,t.pkg+":id/message_search_results"))
        assertFalse(SmartNavigation.listId("other","other:id/chat_search_results"))
        assertTrue(SmartNavigation.uniqueResult(t.chat,t.chat,t.chat,1,1,1,false))
        for(count in listOf(-1,0,2))assertFalse(SmartNavigation.uniqueResult(t.chat,t.chat,t.chat,count,1,1,false))
        assertFalse(SmartNavigation.uniqueResult(t.chat,t.chat,"chat b",1,1,1,false))
        assertFalse(SmartNavigation.uniqueResult(t.chat,"Chat",t.chat,1,1,1,false))
        assertFalse(SmartNavigation.uniqueResult(t.chat,t.chat,t.chat,1,1,1,true))
        assertFalse(SmartNavigation.uniqueResult(t.chat,t.chat,t.chat,1,1,2,false))
    }

    @Test fun newestFirstSkipsFutureAndPreservesIndependentRepeats(){
        val after=step(evening,"16:30","16:59")
        assertTrue(after.indices.isEmpty())
        assertEquals(Move.OLDER,after.move)
        assertEquals(listOf(1,2),step(evening,"12:00","12:00","16:30").indices)
        val last=step(evening,"11:59","12:00")
        assertEquals(listOf(2),last.indices)
        assertEquals(Move.STOP,last.move)
        assertTrue(step(evening,"11:00","12:00").indices.isEmpty())
    }

    @Test fun startingTooEarlySearchesForwardAndRejectsReplays(){
        assertEquals(Move.NEWER,step(evening,"08:30","09:00").move)
        assertEquals(Move.STOP,step(evening,"08:30","09:00").move)
        assertEquals(Move.STOP,step(evening,"08:10","08:59").move)
        assertEquals(Move.STOP,step(evening,"13:25","12:01").move)
        val inside=step(evening,"11:50","13:14","16:30")
        assertEquals(listOf(2),inside.indices)
        assertEquals(Move.STOP,inside.move)
    }

    @Test fun previousDayDoesNotBleedIntoMidnight(){
        val rows=listOf(Message(1,t.date.minusDays(1).atTime(23,59)),Message(2,t.date.atStartOfDay()),
            Message(3,t.date.atTime(11,59)),Message(4,t.date.atTime(12,0)))
        val d=cursor.decide(t,rows)
        assertEquals(Move.STOP,d.move)
        assertEquals(listOf(2,3),d.indices)
    }

    private fun node(id:String,value:String,path:String,y:Int)=JSONObject()
        .put("view_id",id).put("text",value).put("path",path)
        .put("bounds",JSONArray().put(5).put(y).put(260).put(y+10))
    private fun pane(pkg:String)=node(pkg+":id/conversation_recycler_view","","0/1",0)
        .put("bounds",JSONArray().put(0).put(0).put(300).put(500))
        .put("scrollable",true).put("visible",true).put("class","androidx.recyclerview.widget.RecyclerView")
    private fun viber():JSONArray{
        val id=t.pkg+":id/"
        return JSONArray().put(node(id+"title",t.chat,"0/0/1",1).put("parent_id",id+"toolbar"))
            .put(node(id+"date_header","1.1.2026","0/1/0",30))
            .put(node(id+"textMessageView","20 1001","0/1/1/0/1",100))
            .put(node(id+"timestampView","11:59","0/1/1/0/2",115))
            .put(node(id+"textMessageView","21 1002","0/1/2/0/1",200))
            .put(node(id+"timestampView","12:00","0/1/2/0/2",215))
    }
    @Test fun viberNeedsOrderedEvidenceInTheSamePane(){
        val nodes=viber()
        val diagnostic=JSONObject().put("node_metadata",JSONArray().put(pane(t.pkg)))
        fun page()=cursor.analyze(t,nodes,diagnostic,1)
        assertEquals(listOf(3),page()?.decision?.indices)
        nodes.getJSONObject(0).put("text","Other")
        assertNull(page())
        nodes.getJSONObject(0).put("text",t.chat)
        nodes.getJSONObject(1).put("path","0/2/0")
        assertNull(page())
        nodes.getJSONObject(1).put("path","0/1/0")
        diagnostic.put("node_metadata_incomplete",true)
        assertNull(page())
        diagnostic.put("node_metadata_incomplete",false)
        nodes.getJSONObject(3).put("text","")
        assertNull(page())
    }

    @Test fun messengerRequiresSingleListAndExplicitDayAndTime(){
        val target=t.copy(source="MESSENGER")
        val id=target.pkg+":id/"
        val nodes=JSONArray().put(node(id+"message","20 1001","0/1/2/3/1",55)
            .put("messenger_scoped_v1",true).put("chat_title",t.chat).put("sender","Test"))
        val markers=JSONArray().put(node(id+"date_header","2026-01-01","0/1/0",20))
            .put(node(id+"message_time","10:00","0/1/2/3/2",66))
        val dump=JSONArray().put(pane(target.pkg))
        val d=JSONObject().put("node_dump",dump).put("session_markers",markers)
        fun inspect()=cursor.analyze(target,nodes,d,1)
        assertEquals(listOf(1),inspect()?.decision?.indices)
        markers.getJSONObject(1).put("path","0/1/2/4/2")
        assertNull(inspect())
        markers.getJSONObject(1).put("path","0/1/2/3/2")
        dump.put(pane(target.pkg))
        assertNull(inspect())
    }

    @Test fun initialSelectionUsesRealCaptureIdAndNeverOverridesReviewEdits(){
        val app=RuntimeEnvironment.getApplication()
        val store=CaptureStore(app)
        try{
            store.clear()
            val batch=store.beginBatch(t.pkg)
            val nodes=viber()
            val d=JSONObject().put("node_metadata",JSONArray().put(pane(t.pkg)))
            val page=checkNotNull(cursor.analyze(t,nodes,d,1))
            d.put("session_indices",JSONArray(page.decision.indices))
            val id=store.saveBatchCapture(batch,t.pkg,nodes,d)
            store.stopBatch(batch)
            val rows=store.review(batch)
            fun row(data:JSONArray,n:Int)=(0 until data.length()).map{data.getJSONObject(it)}
                .single{it.optString("source")==id.toString()+":"+n}
            assertTrue(row(rows,3).getBoolean("include"))
            assertFalse(row(rows,5).getBoolean("include"))
            assertTrue(row(rows,5).getBoolean("outside_session"))
            row(rows,5).put("include",true)
            store.saveReview(batch,rows)
            assertTrue(row(store.review(batch),5).getBoolean("include"))
        }finally{store.clear();store.close()}
    }
}
