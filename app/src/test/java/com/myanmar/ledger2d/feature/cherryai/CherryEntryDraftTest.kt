package com.myanmar.ledger2d.feature.cherryai

import android.app.Application
import androidx.room.Room
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.database.ClosedDayEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class CherryEntryDraftTest {
    @Test fun realNativePreviewNeverSavesAndRejectsWrongParentAndClosedDay()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val container=AppContainer(db)
            val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="B",rate=80,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="C",createdAt=1,updatedAt=1))
            val date=LocalDate.of(2099,1,5)
            val session=DrawSession.MORNING
            fun action()=JSONObject().put("agentId",a.toString()).put("customerId",c.toString())
                .put("date",date.toString()).put("session",session.name).put("format","MANUAL").put("raw","00 1000")
            val before=container.bets.observeAgentEntries(a,date,session).first()
            val ready=reader.typedRead(CherryEntryDraft.scope,action())
            assertEquals("ok",ready.getString("status"))
            assertEquals("ready",ready.getString("state"))
            assertEquals("1000",ready.getString("total"))
            assertEquals("00",ready.getJSONArray("rows").getJSONObject(0).getString("digit"))
            assertEquals("rejected",reader.typedRead(CherryEntryDraft.scope,action().put("agentId",b.toString())).getString("state"))
            assertEquals("rejected",reader.typedRead(CherryEntryDraft.scope,action().put("raw","invalid")).getString("state"))
            db.closedDayDao().upsert(ClosedDayEntity(date=date,createdAt=1,updatedAt=1))
            assertEquals("rejected",reader.typedRead(CherryEntryDraft.scope,action()).getString("state"))
            assertEquals(before,container.bets.observeAgentEntries(a,date,session).first())
            assertFalse(CherryEntryDraft.validAction(action().put("backdated",true)))
        }finally{db.close()}
    }
}
