package com.myanmar.ledger2d.feature.cherryai

import android.app.Application
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class CherryCompoundReadTest {
    private fun plan()=JSONObject("""{"steps":[
        {"id":"ctx","tool":"read_working_context","args":{}},
        {"id":"draw","tool":"read_saved_draw","args":{"date":{"ref":"ctx","field":"date"},"session":{"ref":"ctx","field":"session"}}},
        {"id":"n","tool":"read_directory_count","args":{"scope":"customers"}}
    ]}""")
    @Test fun bindsContextAndContinuesIndependentReads()=runBlocking{
        val action=plan()
        assertTrue(CherryCompoundRead.validAction(action))
        val calls=mutableListOf<String>()
        val out=CherryCompoundRead.execute(action){scope,args->
            calls.add(scope)
            when(scope){
                "working_context"->JSONObject("""{"scope":"working_context","status":"ok","date":"2026-12-15","session":"EVENING","observedAt":1}""")
                "draw_result"->{
                    assertEquals("2026-12-15",args.getString("date"))
                    assertEquals("EVENING",args.getString("session"))
                    JSONObject("""{"scope":"draw_result","status":"unavailable"}""")
                }
                else->JSONObject("""{"scope":"customers","status":"ok","customers":0}""")
            }
        }
        assertEquals(listOf("working_context","draw_result","customers"),calls)
        assertEquals(listOf(2,1,0),CherryCompoundRead.counts(out))
        assertEquals(0,out.getJSONArray("steps").getJSONObject(2).getJSONObject("result").getInt("customers"))
    }
    @Test fun unavailableContextBlocksDependentButNotIndependent()=runBlocking{
        val calls=mutableListOf<String>()
        val out=CherryCompoundRead.execute(plan()){scope,_->
            calls.add(scope)
            if(scope=="working_context")JSONObject("""{"scope":"working_context","status":"unavailable"}""")
            else JSONObject("""{"scope":"customers","status":"ok","customers":0}""")
        }
        assertEquals(listOf("working_context","customers"),calls)
        assertEquals(listOf(1,1,1),CherryCompoundRead.counts(out))
        assertEquals("blocked",out.getJSONArray("steps").getJSONObject(1).getString("status"))
    }
    @Test fun rejectUnapprovedAndInvalidReferencePlans(){
        val a=plan();a.getJSONArray("steps").getJSONObject(0).put("tool","delete_entry")
        assertFalse(CherryCompoundRead.validAction(a))
        val b=plan();b.getJSONArray("steps").getJSONObject(1).getJSONObject("args")
            .getJSONObject("date").put("ref","n")
        assertFalse(CherryCompoundRead.validAction(b))
    }
    @Test fun cancellationStopsAllRemainingReads()=runBlocking{
        var calls=0
        try{
            CherryCompoundRead.execute(plan()){_,_->calls++;throw CancellationException("fixture")}
            fail("cancellation must propagate")
        }catch(_:CancellationException){assertEquals(1,calls)}
    }
}
