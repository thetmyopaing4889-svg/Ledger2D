package com.myanmar.ledger2d.core.database

import android.app.Application
import androidx.room.Room
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.QuickFormat
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class RoomDirectEntryBatchTest {
    private suspend fun dbAndScope():Pair<LedgerDatabase,DirectEntryScope>{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        val a=db.agentDao().upsert(AgentEntity(name="Dummy agent",rate=80,createdAt=1,updatedAt=1))
        val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="Dummy customer",commissionRateBasisPoints=1500,createdAt=1,updatedAt=1))
        return db to DirectEntryScope(a,c,LocalDate.of(2026,10,26),DrawSession.MORNING,true)
    }
    @Test fun recordsRemainSeparateAndRetryIsIdempotent()=runBlocking{
        val (db,scope)=dbAndScope()
        try{
            val c=AppContainer(db);val writer=DirectEntryBatchWriter(c)
            val drafts=listOf(DirectEntryDraft("a","20 1001\n21 1001",origin="viber/batch/1"),
                DirectEntryDraft("b","20 1001",origin="viber/batch/2"))
            assertTrue(writer.preview(scope,drafts).canConfirm)
            val first=writer.confirm("request_1",scope,drafts)
            assertEquals(2,first.ids.size)
            assertEquals(first,writer.confirm("request_1",scope,drafts))
            assertEquals("20 1001\n21 1001",c.bets.getEntry(first.ids[0])!!.entry.sourceText)
            assertEquals("20 1001",c.bets.getEntry(first.ids[1])!!.entry.sourceText)
            assertEquals(2002L,c.bets.getCustomerTotals(scope.customerId,scope.date,scope.session)["20"])
            assertEquals(450L,c.bets.getCustomerCommission(scope.customerId,scope.date,scope.session))
            assertTrue(runCatching{writer.confirm("request_1",scope,drafts.map{it.copy(body="20 2000")})}.isFailure)
        }finally{db.close()}
    }
    @Test fun cumulativeLimitMarksAllContributingDraftsAndWritesNothing()=runBlocking{
        val (db,scope)=dbAndScope()
        try{
            val c=AppContainer(db);val writer=DirectEntryBatchWriter(c)
            c.agentLimits.setSpecial(scope.agentId,scope.date,scope.session,"20",1500)
            val drafts=listOf(DirectEntryDraft("a","20 1000"),DirectEntryDraft("b","20 1000"),DirectEntryDraft("c","21 1000"))
            val p=writer.preview(scope,drafts)
            assertFalse(p.canConfirm);assertEquals(DirectDraftState.OVER_LIMIT,p.states["a"])
            assertEquals(DirectDraftState.OVER_LIMIT,p.states["b"]);assertEquals(DirectDraftState.VALID,p.states["c"])
            assertTrue(runCatching{writer.confirm("request_2",scope,drafts)}.isFailure)
            assertTrue(c.bets.getCustomerTotals(scope.customerId,scope.date,scope.session).isEmpty())
            assertNull(db.auditDao().directBatchReceipt("CREATE:request_2"))
        }finally{db.close()}
    }
    @Test fun messengerOriginDraftsUseSmartFormatsAndRemainSeparate()=runBlocking{
        val (db,scope)=dbAndScope()
        try{
            val c=AppContainer(db);val writer=DirectEntryBatchWriter(c)
            val drafts=listOf(
                DirectEntryDraft("messenger_1","၄၅၆ခွေပူး၁၀၀၀",origin="com.facebook.orca/batch/1"),
                DirectEntryDraft("messenger_2","၉ပါ၂၀၀၀",origin="com.facebook.orca/batch/2"),
                DirectEntryDraft("messenger_3","12 1000\\n34 2000",origin="com.facebook.orca/batch/3")
            )
            assertTrue(writer.preview(scope,drafts).canConfirm)
            val receipt=writer.confirm("messenger_request",scope,drafts)
            assertEquals(3,receipt.ids.size)
            assertEquals(drafts.map{it.body},receipt.ids.map{c.bets.getEntry(it)!!.entry.sourceText})
        }finally{db.close()}
    }
    @Test fun messengerClosedNumberBlocksTheWholeImportedBatch()=runBlocking{
        val (db,scope)=dbAndScope()
        try{
            val c=AppContainer(db);val writer=DirectEntryBatchWriter(c)
            c.closedNumbers.add(scope.agentId,scope.date,scope.session,"45")
            val drafts=listOf(
                DirectEntryDraft("messenger_closed","456ခွေပူး1000",origin="com.facebook.orca/batch/1"),
                DirectEntryDraft("messenger_other","9ပါ2000",origin="com.facebook.orca/batch/2")
            )
            val preview=writer.preview(scope,drafts)
            assertFalse(preview.canConfirm)
            assertEquals(DirectDraftState.CLOSED,preview.states["messenger_closed"])
            assertTrue(runCatching{writer.confirm("messenger_closed_request",scope,drafts)}.isFailure)
            assertTrue(c.bets.getCustomerTotals(scope.customerId,scope.date,scope.session).isEmpty())
        }finally{db.close()}
    }
    @Test fun closedAndInvalidAndWrongScopeNeverSave()=runBlocking{
        val (db,scope)=dbAndScope()
        try{
            val c=AppContainer(db);val writer=DirectEntryBatchWriter(c)
            c.closedNumbers.add(scope.agentId,scope.date,scope.session,"20")
            val closed=listOf(DirectEntryDraft("a","20 1000"),DirectEntryDraft("b","21 1000"))
            assertEquals(DirectDraftState.CLOSED,writer.preview(scope,closed).states["a"])
            assertTrue(runCatching{writer.confirm("request_3",scope,closed)}.isFailure)
            val invalid=closed.mapIndexed{i,d->if(i==0)d.copy(body="invalid")else d}
            assertEquals(DirectDraftState.INVALID,writer.preview(scope,invalid).states["a"])
            assertTrue(runCatching{writer.confirm("request_4",scope,invalid)}.isFailure)
            assertTrue(runCatching{writer.confirm("request_5",scope.copy(agentId=0),closed)}.isFailure)
            assertTrue(c.bets.getCustomerTotals(scope.customerId,scope.date,scope.session).isEmpty())
        }finally{db.close()}
    }
}
