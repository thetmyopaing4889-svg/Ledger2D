package com.myanmar.ledger2d.feature.cherryai

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=android.app.Application::class)
class CherryPortraitTest {
    @Test fun focusKeyboardAndSmallDisplaysKeepConversationSpace(){
        assertEquals(148,cherryStageHeight(740,false,false,1f))
        assertEquals(170,cherryStageHeight(1240,false,false,1f))
        assertEquals(0,cherryStageHeight(740,true,false,1f))
        assertEquals(0,cherryStageHeight(740,false,true,1f))
        assertEquals(90,cherryStageHeight(0,false,false,1f))
        assertEquals(76,cherryStageHeight(480,false,false,1f))
        assertEquals(0,cherryStageHeight(411,false,false,1f))
        assertEquals(0,cherryStageHeight(740,false,false,2f))
    }
    @Test fun motionHonoursForegroundSystemBatteryAndHeat(){
        assertTrue(cherryCanAnimate(false,true,true,false,1))
        assertFalse(cherryCanAnimate(true,true,true,false,0))
        assertFalse(cherryCanAnimate(false,false,true,false,0))
        assertFalse(cherryCanAnimate(false,true,false,false,0))
        assertFalse(cherryCanAnimate(false,true,true,true,0))
        assertFalse(cherryCanAnimate(false,true,true,false,2))
    }
    @Test fun staticExpressionsDoNotTickAndOnlyCompletionNods(){
        for(state in CherryActivity.entries){
            assertEquals(cherryPose(state,0f,false),cherryPose(state,3.61f,false))
            assertEquals(state==CherryActivity.Done,cherryPose(state,.29f,true).smileEyes)
            assertEquals(state==CherryActivity.Done,cherryPose(state,.29f,true).bloom>.99f)
        }
        assertFalse(cherryPose(CherryActivity.Done,2f,true).smileEyes)
        assertTrue(cherryPose(CherryActivity.Idle,3.61f,true).open<.01f)
        assertTrue(cherryPose(CherryActivity.Typing,0f,false).tilt<0)
        assertTrue(cherryPose(CherryActivity.Failed,0f,false).curve<0)
    }
    @Test fun directEntryNeverExpandsPastItsMeasuredDestination(){
        for(start in listOf(42f,46f))for(end in listOf(40f,76f,148f,170f)){
            val samples=(-1..101).map{cherryTravelDiameter(start,end,it/100f)}
            assertEquals(start,samples.first(),.001f)
            assertEquals(end,samples.last(),.001f)
            assertEquals((start+end)/2,samples[51],.001f)
            assertTrue(samples.zipWithNext().all{(a,b)->if(start<end)b>=a else b<=a})
        }
    }
    @Test fun focusMovesDownForTextAndAcrossForThought(){
        val rest=cherryPose(CherryActivity.Idle,0f,false)
        val reading=cherryPose(CherryActivity.Typing,0f,false)
        val thinking=cherryPose(CherryActivity.Waiting,0f,false)
        assertTrue(reading.gaze>rest.gaze&&thinking.gaze<rest.gaze)
        assertTrue(thinking.glance>0f&&cherryPose(CherryActivity.Waiting,1.5f,true).glance<0f)
        assertFalse(cherryPose(CherryActivity.Tool,.29f,true).smileEyes)
        assertEquals(0f,cherryPose(CherryActivity.Done,0f,false).bloom,0f)
    }
    private fun report()=JSONObject().put("scope","agent_report").put("status","ok").put("observedAt",123L)
        .put("action",JSONObject().put("view","REPORT").put("agentId","1")
            .put("start","2026-01-01").put("end","2026-01-01"))
        .put("draws",1).put("stake","9007199254740993").put("commission","0")
        .put("completed",0).put("pending",1).put("payout",JSONObject.NULL)
        .put("userReceives",JSONObject.NULL).put("userPays",JSONObject.NULL)

    @Test fun exactAmountsKeepUnknownDistinctFromZero(){
        val card=checkNotNull(CherryReportCard.from(report(),"Test"))
        assertEquals("9,007,199,254,740,993 ကျပ်",card.totals.first().second)
        assertEquals("0 ကျပ်",card.totals.last().second)
        assertEquals(3,card.details.count{it.second=="—"})
    }
    @Test fun noDataDoesNotInventTotals(){
        val card=checkNotNull(CherryReportCard.from(report().put("draws",0),"Test"))
        assertEquals("မရှိသေးပါ",card.totals.single().second)
        assertTrue(card.details.isEmpty())
    }
    @Test fun commissionRequiresItsOwnRows(){
        val r=report()
        r.getJSONObject("action").put("view","COMMISSION")
        assertNull(CherryReportCard.from(r,"Test"))
        r.put("rows",1).put("confirmed",0).put("orphans",0).put("conflicts",1)
            .put("gross","50").put("rebate",JSONObject.NULL).put("net",JSONObject.NULL)
        val card=checkNotNull(CherryReportCard.from(r,"Test"))
        assertEquals(listOf("50 ကျပ်","—","—"),card.totals.map{it.second})
        assertEquals("1",card.details.last().second)
    }
    @Test fun invalidResultsStayOutOfCards(){
        assertNull(CherryReportCard.from(report()," "))
        for((key,value) in listOf("status" to "failed","scope" to "unknown","stake" to "1.25",
            "observedAt" to 0,"pending" to -1,"draws" to "1","commission" to "9223372036854775808")){
            assertNull(CherryReportCard.from(report().put(key,value),"Test"))
        }
        val invalid=report()
        invalid.getJSONObject("action").put("save",true)
        assertNull(CherryReportCard.from(invalid,"Test"))
    }
}
