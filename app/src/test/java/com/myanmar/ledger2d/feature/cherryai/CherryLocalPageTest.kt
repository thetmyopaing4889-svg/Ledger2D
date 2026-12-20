package com.myanmar.ledger2d.feature.cherryai

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// Pure pagination fixtures must not start LedgerApplication or its WorkManager jobs.
@Config(sdk=[28], manifest=Config.NONE, application=android.app.Application::class)
class CherryLocalPageTest {
    private val snapshot="a".repeat(64)
    private fun result(offset:Int=0,total:Int=12,agent:String="7",digest:String=snapshot):JSONObject {
        val a=JSONObject().put("view","AGENT_ENTRY_HISTORY").put("agentId",agent)
            .put("date","2024-02-29").put("session","MORNING")
        if(offset>0)a.put("offset",offset).put("snapshot",digest)
        val rows=JSONArray((0 until minOf(5,total-offset)).map{JSONObject().put("entryId",(offset+it+1).toString())})
        return JSONObject().put("scope","dashboard_detail").put("status","ok").put("action",a)
            .put("entryCount",total).put("rows",rows).put("snapshot",digest)
            .put("nextOffset",if(offset+5<total)offset+5 else JSONObject.NULL)
    }
    @Test fun localPageContinuesOnlyExactSnapshotAndScope(){
        val page=checkNotNull(CherryLocalPage.from(result(),"local-key","review"))
        assertEquals(5,page.shown)
        assertEquals(5,page.nextAction()?.getInt("offset"))
        assertEquals(snapshot,page.nextAction()?.getString("snapshot"))
        assertNull(page.acceptNext(result(5,agent="8"),"different owner"))
        assertNull(page.acceptNext(result(5,digest="b".repeat(64)),"changed snapshot"))
        assertNull(page.acceptNext(result(5,total=13),"changed count"))
        assertNull(page.acceptNext(result(10),"skipped page"))
        val next=checkNotNull(page.acceptNext(result(5),"next"))
        assertEquals(10,next.shown)
        val last=checkNotNull(next.acceptNext(result(10),"last"))
        assertEquals(12,last.shown)
        assertNull(last.nextAction())
        assertNull(last.acceptNext(result(10),"repeat"))
    }
    @Test fun aiPageTicketBindsOnlyTheExactNextReviewedAction() {
        val page=checkNotNull(CherryLocalPage.from(result(),"local-key","review"))
        fun tickets(a:JSONObject,token:String="abc.def")=CherryPageTicket.parse(JSONArray().put(JSONObject().put("action",a).put("token",token)))
        val expected=checkNotNull(page.nextAction())
        val bound=page.withTicket(tickets(expected))
        assertNotNull(bound.ticket)
        assertTrue(bound.ticket!!.matches(expected))
        assertNull(page.withTicket(tickets(JSONObject(expected.toString()).put("agentId","8"))).ticket)
        assertNull(page.withTicket(tickets(JSONObject(expected.toString()).put("snapshot","b".repeat(64)))).ticket)
        assertNull(page.withTicket(tickets(expected,"bad token")).ticket)
        val next=checkNotNull(bound.acceptNext(result(5),"next"))
        assertNull(next.ticket) // must receive a new terminal ticket, never reuse the old one
        assertTrue(next.turnCoverage.contains("6–10 / 12"))
    }
    @Test fun malformedAndUnavailableNeverOfferContinuation(){
        assertNull(CherryLocalPage.from(result().put("nextOffset",10),"k","review"))
        assertNull(CherryLocalPage.from(result().put("status","unavailable"),"k","review"))
        assertNull(CherryLocalPage.from(result(),"","review"))
        assertNull(CherryLocalPage.from(result().put("rows",JSONArray()),"k","review"))
    }
}
