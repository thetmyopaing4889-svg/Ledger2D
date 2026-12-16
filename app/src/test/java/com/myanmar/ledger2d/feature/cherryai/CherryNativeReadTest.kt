package com.myanmar.ledger2d.feature.cherryai

import android.app.Application
import androidx.room.Room
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class CherryNativeReadTest {
    @Test fun trueZeroAndCurrentDirectoryCountsWithoutMutation() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val container=AppContainer(db)
            val reader=CherryNativeRead(container)
            val empty=reader.directoryCount("both")
            assertEquals("ok",empty.getString("status"))
            assertEquals(0,empty.getInt("agents"));assertEquals(0,empty.getInt("customers"))
            val a=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="Fixture B",rate=80,createdAt=1,updatedAt=1))
            db.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture C",createdAt=1,updatedAt=1))
            db.customerDao().upsert(CustomerEntity(agentId=b,name="Fixture D",createdAt=1,updatedAt=1))
            val beforeAgents=container.agents.observeAll().first()
            val beforeCustomers=container.customers.getForAgent(a)+container.customers.getForAgent(b)
            val both=reader.directoryCount("both")
            assertEquals("ok",both.getString("status"));assertEquals(2,both.getInt("agents"));assertEquals(2,both.getInt("customers"))
            val agents=reader.directoryCount("agents")
            assertEquals(2,agents.getInt("agents"));assertFalse(agents.has("customers"))
            val customers=reader.directoryCount("customers")
            assertEquals(2,customers.getInt("customers"));assertFalse(customers.has("agents"))
            assertEquals(beforeAgents,container.agents.observeAll().first())
            assertEquals(beforeCustomers,container.customers.getForAgent(a)+container.customers.getForAgent(b))
            assertTrue(runCatching { reader.directoryCount("arbitrary_query") }.isFailure)
        } finally { if(db.isOpen)db.close() }
    }
}
