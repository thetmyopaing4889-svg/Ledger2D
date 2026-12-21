package com.myanmar.ledger2d.feature.cherryai

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.myanmar.ledger2d.core.domain.DigitViewFilter
import com.myanmar.ledger2d.core.domain.DigitViewSort
import com.myanmar.ledger2d.feature.main.agentDigitGridRows

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=android.app.Application::class)
class CherryPresentationTest {
    @Test fun homeRailClampsStoredPlacementAfterResize(){
        assertEquals(0,cherryRailPosition(Float.NaN,120))
        assertEquals(0,cherryRailPosition(-.2f,120))
        assertEquals(120,cherryRailPosition(1.4f,120))
        assertEquals(45,cherryRailPosition(.5f,90))
        assertEquals(0,cherryRailPosition(1f,-12))
    }
    @Test fun streamedBurmeseTextNeverExecutesMarkup(){
        val raw="## စာရင်း\n- **မနက်**\n1. ညနေ\n\n| ဂဏန်း | ငွေ |\n|---|---:|\n| 00 | 100 |\n| 42 | 50 |"
        for(i in 0..raw.length)cherryBlocks(raw.take(i)).forEach{cherryInline(it.text)}
        val blocks=cherryBlocks(raw)
        assertEquals(2,blocks.first().level)
        assertEquals("• မနက်",cherryInline(blocks[1].text).text)
        assertEquals("1. ညနေ",blocks[2].text)
        assertEquals(listOf("00","100"),blocks.last().table[1])
        val inert="<img src='file:///private'> [go](javascript:void(0))"
        assertEquals(inert,cherryInline(inert).text)
        assertEquals("**private**",cherryBlocks("```\n**private**\n```").single().text)
        assertEquals(1,cherryBlocks("a\n".repeat(310)).size)
    }

    private fun result()=JSONObject().put("scope","dashboard_detail").put("status","ok")
        .put("action",JSONObject().put("view","AGENT_DIGIT_LEDGER").put("agentId","7")
            .put("date","2024-02-29").put("session","MORNING"))
        .put("stake","300").put("allocatedCommission","45")
        .put("agents",JSONArray().put(JSONObject().put("id","7").put("name","A")
            .put("stake","300").put("allocatedCommission","45")))
        .put("digits",JSONArray().put(row("00","100","15")).put(row("42","200","30")))
    private fun row(d:String,s:String,c:String)=JSONObject().put("digit",d)
        .put("amount",s).put("allocatedCommission",c)

    @Test fun gridReusesOriginalAmountsAndNativeFilter(){
        val r=result()
        val sheet=checkNotNull(CherryDigitSheet.from(r,"fixture"))
        r.getJSONArray("digits").getJSONObject(0).put("amount","500")
        val ranked=agentDigitGridRows(sheet.digits,DigitViewFilter.STAKED,DigitViewSort.STAKE_DESC,"")
        assertEquals(listOf("42","00"),ranked.map{it.digit})
        assertEquals(15L,ranked.last().netCommission)
        assertEquals(100L,ranked.last().stake)
        assertEquals(98,agentDigitGridRows(sheet.digits,DigitViewFilter.EMPTY,DigitViewSort.NUMBER,"").size)
        assertEquals("00",agentDigitGridRows(sheet.digits,DigitViewFilter.ALL,DigitViewSort.NUMBER,"00").single().digit)
    }
    @Test fun inconsistentOrMissingReadNeverRendersAsAnEmptyGrid(){
        assertNull(CherryDigitSheet.from(result().put("status","unavailable"),"fixture"))
        assertNull(CherryDigitSheet.from(result().put("stake","0"),"fixture"))
        assertNull(CherryDigitSheet.from(result().put("allocatedCommission","40"),"fixture"))
        assertNull(CherryDigitSheet.from(result().put("digits",JSONArray().put(row("00","100","15")).put(row("00","200","30"))),"fixture"))
        assertNull(CherryDigitSheet.from(result(),""))
    }

    @Test fun groupedDigitNeverExpandsMissingDigitsOrAcceptsBadAllocations(){
        val r=result().put("digits",JSONArray().put(row("00","300","45")))
        r.getJSONObject("action").apply{remove("agentId");put("view","AGENT_DIGIT_GROUPS");put("digit","00")}
        val sheet=checkNotNull(CherryDigitSheet.from(r,"fixture"))
        assertEquals("00",sheet.focus)
        assertEquals(300L,sheet.groups.single().stake)
        r.getJSONArray("agents").getJSONObject(0).put("stake","299")
        assertNull(CherryDigitSheet.from(r,"fixture"))
        assertEquals(300L,sheet.groups.single().stake)
        r.getJSONArray("agents").getJSONObject(0).put("stake","300")
        r.getJSONObject("action").put("digit","01")
        assertNull(CherryDigitSheet.from(r,"fixture"))
    }
    @Test fun menuCannotSupplyAnIdentityOrStartAWrite(){
        assertEquals(8,cherryManualViews.map{it.first}.distinct().size)
        for((d,_) in cherryManualViews){
            val a=JSONObject().put("view","SCREEN_HANDOFF").put("destination",d.name)
            assertEquals(d,CherryScreenDestination.fromAction(a))
            assertNull(CherryScreenDestination.fromAction(a.put("agentId","7")))
        }
    }
    @Test fun availabilityAndCallsRemainSeparateAcrossVersions(){
        fun receipt(version:Int):String{
            val d=CherryDiagnostic(100,"auto",false)
            d.observe(CherryEvent("status_ready",protocol=version,text="private message"),103)
            return d.receipt("complete",160)
        }
        assertTrue(receipt(54).contains("Extended dashboard reads: available"))
        assertTrue(receipt(53).contains("Extended dashboard reads: not negotiated"))
        val current=receipt(53)
        assertTrue(current.contains("Reviewed next page: available"))
        assertTrue(current.contains("Older chat batch limit: 6"))
        assertTrue(current.contains("Tool requests: native 0"))
        assertFalse(current.contains("private message"))
        assertTrue(receipt(52).contains("Reviewed next page: not negotiated"))
        assertTrue(receipt(21).contains("Older chat batch limit: 6"))
        assertTrue(receipt(3).contains("Older chat batch limit: 2"))
    }
}
