package com.myanmar.ledger2d.feature.cherryai

import android.app.Application
import com.myanmar.ledger2d.core.database.AgentRateChangeEntity
import com.myanmar.ledger2d.core.database.CustomerCommissionRuleEntity
import com.myanmar.ledger2d.core.domain.DrawRatePolicy
import androidx.room.Room
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.database.ClosedDayEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.DirectEntryReviewChangedException
import java.time.LocalDate
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class CherryEntryConfirmationTest {
    @Test fun createdCustomerNeedsVerifiedReceiptAndSeparateEntryApproval() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java).allowMainThreadQueries().build()
        val journal = CherryProfileJournal(context)
        try {
            val container = AppContainer(db)
            val reader = CherryNativeRead(container)
            val agent = db.agentDao().upsert(AgentEntity(name="A", rate=80, createdAt=1, updatedAt=1))
            val profile = checkNotNull(reader.prepareProfileReview(JSONObject()
                .put("kind","customer").put("operation","create").put("name","C")
                .put("agentId",agent.toString()).put("commissionBasisPoints",1500)).review)
            val day = LocalDate.of(2099,1,5)
            val session = DrawSession.MORNING
            suspend fun preview(attempt: CherryProfileAttempt) =
                reader.previewForCreatedCustomer(attempt, day, session, "00 1000")
            assertTrue(runCatching { preview(CherryProfileAttempt(profile)) }.isFailure)
            assertTrue(runCatching { preview(CherryProfileAttempt(profile, 1L)) }.isFailure)
            assertTrue(container.customers.getForAgent(agent).isEmpty())
            journal.begin(profile)
            val id = reader.confirmProfileReview(profile)
            // Crash between database commit and journal update. Only recover via the receipt.
            val resumed = checkNotNull(CherryProfileJournal(context).load())
            assertNull(resumed.savedId)
            val recovered = checkNotNull(reader.readProfileReceipt(resumed.review))
            assertEquals(id, recovered)
            journal.saved(profile, recovered)
            val saved = checkNotNull(journal.load())
            assertTrue(runCatching { preview(saved.copy(savedId = id + 1)) }.isFailure)
            assertTrue(runCatching { preview(saved.copy(review = profile.copy(requestId = java.util.UUID.randomUUID().toString()))) }.isFailure)
            val review = checkNotNull(preview(saved).review)
            assertEquals(id, review.target.customerId)
            assertEquals(agent, review.target.agentId)
            assertEquals(1000L, review.terms.total)
            journal.clear(profile)
            assertTrue(container.bets.observeAgentEntries(agent,day,session).first().isEmpty())
            val committed = reader.confirmEntryReview(review)
            assertEquals(committed, reader.readEntryReceipt(review))
            assertEquals(1, container.bets.observeAgentEntries(agent,day,session).first().size)
            val current = container.customers.getForAgent(agent).single()
            container.customers.save(current.copy(name="Renamed"))
            assertTrue(runCatching { preview(saved) }.isFailure)
        } finally {
            journal.load()?.let { journal.clear(it.review) }
            db.close()
        }
    }

    @Test fun reviewedSaveUsesNativeWriterAndSameTokenAfterJournalRecovery()=runBlocking{
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        val journal=CherryEntryJournal(context)
        val file=File(context.noBackupFilesDir,"cherry-ai-entry-attempt.json")
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="C",createdAt=1,updatedAt=1))
            val day=LocalDate.of(2099,1,5);val session=DrawSession.MORNING
            val action=JSONObject().put("agentId",a.toString()).put("customerId",c.toString()).put("date",day.toString())
                .put("session",session.name).put("format","MANUAL").put("raw","00 1000")
            val preview=reader.prepareEntryReview(action)
            val review=checkNotNull(preview.review)
            assertEquals("ready",preview.response.getString("state"))
            assertFalse(preview.response.has("requestId"))
            assertFalse(preview.response.has("agentName"))
            assertEquals("A",review.terms.agentName);assertEquals("C",review.terms.customerName)
            assertEquals(1000L,review.terms.total)
            assertNull(journal.load())
            assertTrue(container.bets.observeAgentEntries(a,day,session).first().isEmpty())
            journal.begin(review)
            assertEquals(review,CherryEntryJournal(context).load()?.review)
            assertNull(reader.readEntryReceipt(review))
            assertNull(reader.readEntryReceipt(checkNotNull(journal.load()).review))
            assertTrue(container.bets.observeAgentEntries(a,day,session).first().isEmpty())
            val saved=reader.confirmEntryReview(review)
            assertEquals(1,saved.ids.size)
            // Simulate death after Room commit but before marking the receipt.
            val resumed=checkNotNull(CherryEntryJournal(context).load())
            assertNull(resumed.savedId)
            db.closedDayDao().upsert(ClosedDayEntity(date=day,createdAt=1,updatedAt=1))
            val retry=checkNotNull(reader.readEntryReceipt(resumed.review))
            assertEquals(saved,retry)
            val entries=container.bets.observeAgentEntries(a,day,session).first()
            assertEquals(1,entries.size)
            assertTrue(runCatching{reader.readEntryReceipt(review.copy(terms=review.terms.copy(total=2000)))}.isFailure)
            assertEquals(entries,container.bets.observeAgentEntries(a,day,session).first())
            assertTrue(runCatching{journal.begin(review.copy(requestId=java.util.UUID.randomUUID().toString()))}.isFailure)
            journal.saved(review,saved.ids.single())
            assertEquals(saved.ids.single(),CherryEntryJournal(context).load()?.savedId)
            journal.clear(review);assertNull(journal.load())
        }finally{file.delete();File(file.path+".bak").delete();File(file.path+".new").delete();db.close()}
    }

    @Test fun changedTermsOrClosureRejectsEntireReviewWithoutWrite()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="C",createdAt=1,updatedAt=1))
            val day=LocalDate.of(2099,1,5);val session=DrawSession.MORNING
            fun action()=JSONObject().put("agentId",a.toString()).put("customerId",c.toString()).put("date",day.toString())
                .put("session",session.name).put("format","MANUAL").put("raw","00 1000")
            val review=checkNotNull(reader.prepareEntryReview(action()).review)
            assertTrue(runCatching{reader.confirmEntryReview(review.copy(terms=review.terms.copy(agentName="Wrong")))}.exceptionOrNull() is DirectEntryReviewChangedException)
            assertTrue(runCatching{reader.confirmEntryReview(review.copy(terms=review.terms.copy(payoutRate=81)))}.exceptionOrNull() is DirectEntryReviewChangedException)
            assertTrue(runCatching{reader.confirmEntryReview(review.copy(terms=review.terms.copy(total=2000)))}.exceptionOrNull() is DirectEntryReviewChangedException)
            db.closedDayDao().upsert(ClosedDayEntity(date=day,createdAt=1,updatedAt=1))
            assertTrue(runCatching{reader.confirmEntryReview(review)}.exceptionOrNull() is DirectEntryReviewChangedException)
            assertNull(reader.prepareEntryReview(action()).review)
            assertTrue(container.bets.observeAgentEntries(a,day,session).first().isEmpty())
        }finally{db.close()}
    }

    @Test fun sameScopeBatchBindsIndividualAmountsAndRecoversAllReceipts()=runBlocking{
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        val journal=CherryEntryJournal(context)
        val file=File(context.noBackupFilesDir,"cherry-ai-entry-attempt.json")
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="C",createdAt=1,updatedAt=1))
            val day=LocalDate.of(2099,1,5);val session=DrawSession.MORNING
            fun action(second:String="00 2000")=JSONObject().put("agentId",a.toString()).put("customerId",c.toString())
                .put("date",day.toString()).put("session",session.name).put("drafts",JSONArray().also{
                    it.put(JSONObject().put("format","MANUAL").put("raw","00 1000"))
                    it.put(JSONObject().put("format","MANUAL").put("raw",second))
                })
            assertTrue(CherryEntryBatch.validAction(action()))
            val preview=reader.prepareEntryReview(action(),CherryEntryBatch.scope)
            assertEquals("ready",preview.response.getString("state"))
            assertEquals("3000",preview.response.getString("total"))
            assertEquals(listOf("1000","2000"),(0..1).map{preview.response.getJSONArray("draftTotals").getString(it)})
            val review=checkNotNull(preview.review)
            assertEquals(2,review.drafts.size)
            assertEquals(listOf(1000L,2000L),review.terms.individualBets.map{it.single().amount})
            assertNull(reader.prepareEntryReview(action("not a valid entry"),CherryEntryBatch.scope).review)
            assertTrue(runCatching{reader.confirmEntryReview(review.copy(terms=review.terms.copy(individualBets=review.terms.individualBets.reversed())))}.exceptionOrNull() is DirectEntryReviewChangedException)
            assertTrue(container.bets.observeAgentEntries(a,day,session).first().isEmpty())
            journal.begin(review)
            assertEquals(review,CherryEntryJournal(context).load()?.review)
            assertNull(reader.readEntryReceipt(review))
            assertNull(reader.readEntryReceipt(checkNotNull(journal.load()).review))
            assertTrue(container.bets.observeAgentEntries(a,day,session).first().isEmpty())
            val saved=reader.confirmEntryReview(review)
            assertEquals(2,saved.ids.distinct().size)
            val resumed=checkNotNull(CherryEntryJournal(context).load())
            assertTrue(resumed.savedIds.isEmpty())
            db.closedDayDao().upsert(ClosedDayEntity(date=day,createdAt=1,updatedAt=1))
            assertEquals(saved,reader.readEntryReceipt(resumed.review))
            assertNull(reader.prepareEntryReview(action(),CherryEntryBatch.scope).review)
            assertEquals(2,container.bets.observeAgentEntries(a,day,session).first().size)
            journal.saved(review,saved.ids)
            assertEquals(saved.ids,CherryEntryJournal(context).load()?.savedIds)
            journal.clear(review);assertNull(journal.load())
        }finally{file.delete();File(file.path+".bak").delete();File(file.path+".new").delete();db.close()}
    }

    @Test fun singleAndBatchVerifyEffectiveDrawTermsAndRejectStaleReviews() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val container = AppContainer(db)
            val reader = CherryNativeRead(container)
            val a = db.agentDao().upsert(AgentEntity(name="A", rate=80, createdAt=1, updatedAt=1))
            val c = db.customerDao().upsert(CustomerEntity(agentId=a, name="C",
                commissionRateBasisPoints=1000, createdAt=1, updatedAt=1))
            val date = LocalDate.of(2099,1,5)
            val session = DrawSession.MORNING
            val key = DrawRatePolicy.key(date,session)
            fun target() = JSONObject().put("agentId",a.toString()).put("customerId",c.toString())
                .put("date",date.toString()).put("session",session.name)
            val single = target().put("format","MANUAL").put("raw","00 1000")
            val batch = target().put("drafts",JSONArray().put(JSONObject().put("format","MANUAL").put("raw","00 1000"))
                .put(JSONObject().put("format","MANUAL").put("raw","11 2000")))
            val previous = checkNotNull(reader.prepareEntryReview(single).review)
            db.agentRateChangeDao().upsert(AgentRateChangeEntity(agentId=a,effectiveDrawKey=key,rate=85,createdAt=1))
            assertTrue(runCatching { reader.confirmEntryReview(previous) }.exceptionOrNull() is DirectEntryReviewChangedException)
            db.customerCommissionRuleDao().upsert(CustomerCommissionRuleEntity(customerId=c,
                ruleType="FORWARD",drawKey=key,rateBasisPoints=1100,createdAt=1))
            val pending = checkNotNull(reader.prepareEntryReview(batch,CherryEntryBatch.scope).review)
            assertEquals(85L, pending.terms.payoutRate)
            assertEquals(1100, pending.terms.commissionRateBasisPoints)
            db.customerCommissionRuleDao().upsert(CustomerCommissionRuleEntity(customerId=c,
                ruleType="DRAW",drawKey=key,rateBasisPoints=1200,createdAt=1))
            assertTrue(runCatching { reader.confirmEntryReview(pending) }.exceptionOrNull() is DirectEntryReviewChangedException)
            assertTrue(container.bets.observeAgentEntries(a,date,session).first().isEmpty())
            val one = checkNotNull(reader.prepareEntryReview(single).review)
            val many = checkNotNull(reader.prepareEntryReview(batch,CherryEntryBatch.scope).review)
            for (review in listOf(one, many)) {
                assertEquals(85L, review.terms.payoutRate)
                assertEquals(1200, review.terms.commissionRateBasisPoints)
                val receipt = reader.confirmEntryReview(review)
                assertEquals(receipt, reader.confirmEntryReview(review))
                for (id in receipt.ids) {
                    val row = checkNotNull(container.bets.getEntry(id)).entry
                    assertEquals(review.terms.payoutRate, row.payoutRate)
                    assertEquals(review.terms.commissionRateBasisPoints, row.commissionRateBasisPoints)
                }
            }
            assertEquals(3, container.bets.observeAgentEntries(a,date,session).first().size)
        } finally { db.close() }
    }
}
