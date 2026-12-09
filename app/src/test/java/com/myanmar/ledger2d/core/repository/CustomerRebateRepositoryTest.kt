package com.myanmar.ledger2d.core.repository

import android.app.Application
import androidx.room.Room
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.domain.StatementRange
import com.myanmar.ledger2d.core.model.DrawSession
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import com.myanmar.ledger2d.core.domain.NetCommissionLedger
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class CustomerRebateRepositoryTest {
    private val date = LocalDate.of(2026,12,1)
    private val am = DrawSession.MORNING
    private val pm = DrawSession.EVENING

    private suspend fun fixture(db: LedgerDatabase): Pair<Long,Long> {
        val agent = db.agentDao().upsert(AgentEntity(name="Agent",rate=80,createdAt=1,updatedAt=1))
        val customer = db.customerDao().upsert(CustomerEntity(agentId=agent,name="Customer",
            commissionRateBasisPoints=1500,createdAt=1,updatedAt=1))
        for (session in listOf(am,pm)) {
            db.winningNumberDao().upsert(WinningNumberEntity(date=date,session=session,digit="12",createdAt=1,updatedAt=1))
            addEntry(db,agent,customer,session)
        }
        return agent to customer
    }

    private suspend fun addEntry(db: LedgerDatabase, agent: Long, customer: Long, session: DrawSession) {
        val id = db.betDao().insertEntry(BetEntryEntity(agentId=agent,customerId=customer,
            drawDate=date,drawSession=session,sourceText="12=100000",
            commissionRateBasisPoints=1500,commissionAmount=15000,payoutRate=80,createdAt=1,updatedAt=1))
        db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="12",amount=100000)))
    }

    private suspend fun inDb(block: suspend (LedgerDatabase)->Unit) {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try { block(db) } finally { db.close() }
    }

    @Test fun latestConfirmationAndScopedReplacement()=runBlocking {
        inDb { db ->
            val (agent,customer)=fixture(db)
            val repo=CustomerRebateRepository(db)
            val range=StatementRange(date,date)
            val dao=db.customerCommissionRebateDao()
            var snapshot=repo.prepare(customer,range,null)
            assertEquals(emptySet<Int>(),snapshot.priorRates)
            assertEquals(1500,snapshot.maxRateBasisPoints)
            assertNull(dao.get(agent,customer,date,am))
            assertEquals(2,repo.exportAndCommit(snapshot,500,10000,2){2})
            snapshot=repo.prepare(customer,range,am)
            assertEquals(setOf(500),snapshot.priorRates)
            repo.exportAndCommit(snapshot,600,6000,1){1}
            val both=repo.prepare(customer,range,null)
            assertEquals(setOf(600,500),both.priorRates)
            assertEquals(6000L,dao.get(agent,customer,date,am)!!.rebateAmount)
            assertEquals(5000L,dao.get(agent,customer,date,pm)!!.rebateAmount)
            repo.exportAndCommit(repo.prepare(customer,range,am),0,0,1){1}
            assertEquals(0L,dao.get(agent,customer,date,am)!!.rebateAmount)
            repo.exportAndCommit(repo.prepare(customer,range,am),500,5000,1){1}
            assertEquals(2,dao.getCustomerRange(customer,date,date).size)
            assertEquals(5000L,dao.get(agent,customer,date,am)!!.rebateAmount)
            assertEquals(5000L,dao.get(agent,customer,date,pm)!!.rebateAmount)
            assertEquals(15000L,db.betDao().rebateStatementEntries(customer,date,date).first().entry.commissionAmount)
        }
    }

    @Test fun readOnlyNetLedgerPreservesGrossAndIncludesOrphans()=runBlocking {
        inDb { db ->
            val (agent,customer)=fixture(db)
            val repo=CustomerRebateRepository(db)
            val dao=db.customerCommissionRebateDao()
            val source=dao.observeNetCommissionLedger(date)
            val range=StatementRange(date,date)
            assertEquals(30000L,NetCommissionLedger.totals(source.first()).gross)
            assertEquals(30000L,NetCommissionLedger.totals(source.first()).net)
            repo.exportAndCommit(repo.prepare(customer,range,am),500,5000,1){1}
            val rows=source.first()
            assertEquals(30000L,NetCommissionLedger.totals(rows).gross)
            assertEquals(5000L,NetCommissionLedger.totals(rows).rebate)
            assertEquals(25000L,NetCommissionLedger.totals(rows).net)
            val entry=db.betDao().getEntriesForCustomerDraw(customer,date,am).single().entry
            db.betDao().updateEntry(entry.copy(commissionAmount=4000))
            assertNull(NetCommissionLedger.totals(source.first()).net)
            db.betDao().deleteEntry(entry.copy(commissionAmount=4000))
            val orphan=source.first().single { it.session==am }
            assertTrue(orphan.orphan)
            assertTrue(orphan.requiresReconciliation)
            assertNull(orphan.net)
            assertEquals(5000L,orphan.rebate)
            repo.cancelOrphanRebate(orphan)
            assertEquals(15000L,NetCommissionLedger.totals(source.first()).net)
            assertEquals(0L,dao.get(agent,customer,date,am)!!.rebateAmount)
            assertTrue(runCatching { repo.cancelOrphanRebate(orphan) }.isFailure)
        }
    }

    @Test fun visibleMaximumRateAlsoRespectsTheActualEarnedMoneyCap()=runBlocking {
        inDb { db ->
            val (_,customer)=fixture(db)
            val morningEntry=db.betDao().getEntriesForCustomerDraw(customer,date,am).single()
            db.betDao().updateEntry(morningEntry.entry.copy(commissionAmount=14999))
            val snapshot=CustomerRebateRepository(db).prepare(customer,StatementRange(date,date),null)
            assertEquals(1499,snapshot.maxRateBasisPoints)
            assertTrue(runCatching {
                CustomerRebateRepository(db).allocations(snapshot,1500,15000)
            }.isFailure)
        }
    }

    @Test fun capAndExportFailureNeverWrite()=runBlocking {
        inDb { db ->
            val (agent,customer)=fixture(db)
            val repo=CustomerRebateRepository(db)
            val snapshot=repo.prepare(customer,StatementRange(date,date),am)
            var called=false
            val cap=runCatching { repo.exportAndCommit(snapshot,1501,15010,1){called=true;1} }.exceptionOrNull()
            assertTrue(cap is IllegalArgumentException)
            assertFalse(called)
            val mismatch=runCatching { repo.exportAndCommit(snapshot,500,4999,1){called=true;1} }.exceptionOrNull()
            assertTrue(mismatch is IllegalArgumentException)
            assertFalse(called)
            val failed=runCatching { repo.exportAndCommit(snapshot,500,5000,1){throw java.io.IOException("Gallery failed")} }.exceptionOrNull()
            assertTrue(failed is java.io.IOException)
            assertNull(db.customerCommissionRebateDao().get(agent,customer,date,am))
        }
    }

    @Test fun changedSourceAfterExportDoesNotOverwriteAndStalePreviewRejected()=runBlocking {
        inDb { db ->
            val (agent,customer)=fixture(db)
            val repo=CustomerRebateRepository(db)
            val range=StatementRange(date,date)
            repo.exportAndCommit(repo.prepare(customer,range,am),500,5000,1){1}
            val snapshot=repo.prepare(customer,range,am)
            val failure=runCatching {
                repo.exportAndCommit(snapshot,600,6000,1){addEntry(db,agent,customer,am);1}
            }.exceptionOrNull()
            assertTrue(failure is RebateCommitAfterExportException)
            assertEquals(1,(failure as RebateCommitAfterExportException).pages)
            assertEquals(5000L,db.customerCommissionRebateDao().get(agent,customer,date,am)!!.rebateAmount)
            var called=false
            assertTrue(runCatching { repo.exportAndCommit(snapshot,600,6000,1){called=true;1} }.exceptionOrNull()
                is RebateSourceChangedException)
            assertFalse(called)
        }
    }

    @Test fun orphanedHistoricalRebateCanOnlyBeCancelledAtZero()=runBlocking {
        inDb { db ->
            val (agent,customer)=fixture(db)
            val repo=CustomerRebateRepository(db)
            val range=StatementRange(date,date)
            repo.exportAndCommit(repo.prepare(customer,range,null),500,10000,2){2}
            val morningEntry=db.betDao().getEntriesForCustomerDraw(customer,date,am).single()
            db.betDao().deleteEntry(morningEntry.entry)
            val snapshot=repo.prepare(customer,range,null)
            assertTrue(snapshot.hasOrphanRebate)
            var exported=false
            assertTrue(runCatching {
                repo.exportAndCommit(snapshot,500,5000,1){exported=true;1}
            }.exceptionOrNull() is IllegalArgumentException)
            assertFalse(exported)
            repo.exportAndCommit(snapshot,0,0,1){exported=true;1}
            assertTrue(exported)
            assertEquals(0L,db.customerCommissionRebateDao().get(agent,customer,date,am)!!.rebateAmount)
            assertEquals(0L,db.customerCommissionRebateDao().get(agent,customer,date,pm)!!.rebateAmount)
        }
    }

    @Test fun interruptedExportRecoversOnlyAfterCompletePageEvidence()=runBlocking {
        inDb { db ->
            val (agent,customer)=fixture(db)
            val repo=CustomerRebateRepository(db)
            val snapshot=repo.prepare(customer,StatementRange(date,date),null)
            val op=repo.stageExportOperation(snapshot,500,10000,2)
            val restarted=CustomerRebateRepository(db)
            assertEquals(1,restarted.recoverPending { _,_->false }.needsReview)
            assertNull(db.customerCommissionRebateDao().get(agent,customer,date,am))
            assertEquals(1,restarted.recoverPending { base,count->base==op.fileBaseName && count==2 }.recovered)
            assertEquals(5000L,db.customerCommissionRebateDao().get(agent,customer,date,am)!!.rebateAmount)
            assertEquals(5000L,db.customerCommissionRebateDao().get(agent,customer,date,pm)!!.rebateAmount)
            assertEquals("COMMITTED",db.customerRebateExportOperationDao().get(op.operationId)!!.status)
            assertEquals(0,restarted.recoverPending { _,_->true }.recovered)
        }
    }

    @Test fun interruptedExportCannotOverwriteNewerConfirmation()=runBlocking {
        inDb { db ->
            val (agent,customer)=fixture(db)
            val repo=CustomerRebateRepository(db)
            val range=StatementRange(date,date)
            val op=repo.stageExportOperation(repo.prepare(customer,range,am),500,5000,1)
            repo.exportAndCommit(repo.prepare(customer,range,am),600,6000,1){1}
            assertEquals(1,CustomerRebateRepository(db).recoverPending { _,_->true }.needsReview)
            assertEquals(6000L,db.customerCommissionRebateDao().get(agent,customer,date,am)!!.rebateAmount)
            assertEquals("NEEDS_REVIEW",db.customerRebateExportOperationDao().get(op.operationId)!!.status)
        }
    }

    @Test fun explicitPageCountMismatchNeverCommits()=runBlocking {
        inDb { db ->
            val (agent,customer)=fixture(db)
            val repo=CustomerRebateRepository(db)
            val snapshot=repo.prepare(customer,StatementRange(date,date),null)
            assertTrue(runCatching { repo.exportAndCommit(snapshot,500,10000,2){1} }.isFailure)
            assertEquals(0,repo.recoverPending { _,_->true }.recovered)
            assertNull(db.customerCommissionRebateDao().get(agent,customer,date,am))
        }
    }

    @Test fun newerConfirmedRebateCannotBeOverwrittenByOldExport()=runBlocking {
        inDb { db ->
            val (agent,customer)=fixture(db)
            val repo=CustomerRebateRepository(db)
            val range=StatementRange(date,date)
            val older=repo.prepare(customer,range,am)
            val failure=runCatching {
                repo.exportAndCommit(older,500,5000,1){
                    repo.exportAndCommit(repo.prepare(customer,range,am),600,6000,1){1}
                    1
                }
            }.exceptionOrNull()
            assertTrue(failure is RebateCommitAfterExportException)
            assertEquals(6000L,db.customerCommissionRebateDao().get(agent,customer,date,am)!!.rebateAmount)
        }
    }
}
