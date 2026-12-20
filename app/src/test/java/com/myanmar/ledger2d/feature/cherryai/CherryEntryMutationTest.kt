package com.myanmar.ledger2d.feature.cherryai

import android.app.Application
import androidx.room.Room
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.database.ClosedDayEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.database.SettlementEntity
import com.myanmar.ledger2d.core.domain.QuickFormat
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.model.ExpandedBet
import com.myanmar.ledger2d.core.repository.DirectEntryReviewChangedException
import java.io.File
import java.time.LocalDate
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
class CherryEntryMutationTest {
    @Test fun exactEntryReviewEditsAndDeletesOnlyAfterConfirmationAndRecoversReceipts()=runBlocking{
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        val journal=CherryEntryJournal(context);val file=File(context.noBackupFilesDir,"cherry-ai-entry-attempt.json")
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="C",createdAt=1,updatedAt=1))
            val other=db.customerDao().upsert(CustomerEntity(agentId=a,name="Other",createdAt=1,updatedAt=1))
            val day=LocalDate.of(2099,1,5);val session=DrawSession.MORNING
            val id=container.bets.confirm(c,a,day,session,"00 1000",QuickFormat.MANUAL,listOf(ExpandedBet("00",1000)))
            val otherId=container.bets.confirm(other,a,day,session,"00 500",QuickFormat.MANUAL,listOf(ExpandedBet("00",500)))
            val unchanged=container.bets.getEntry(otherId)
            fun base(customer:Long=c)=JSONObject().put("agentId",a.toString()).put("customerId",customer.toString())
                .put("date",day.toString()).put("session",session.name)
            fun edit()=base().put("entryId",id.toString()).put("operation","edit").put("format","MANUAL").put("raw","00 2000")
            fun delete()=base().put("entryId",id.toString()).put("operation","delete")
            val candidates=reader.typedRead(CherryEntryMutation.readScope,base())
            assertEquals(1,candidates.getInt("count"))
            assertEquals(id.toString(),candidates.getJSONArray("entries").getJSONObject(0).getString("entryId"))
            assertEquals(0,reader.typedRead(CherryEntryMutation.readScope,base(other).put("entryId",id.toString())).getInt("count"))
            val original=checkNotNull(container.bets.getEntry(id))
            val p=reader.prepareEntryReview(edit(),CherryEntryMutation.scope)
            val review=checkNotNull(p.review)
            assertEquals("ready",p.response.getString("state"))
            assertEquals("1000",p.response.getString("beforeTotal"));assertEquals("2000",p.response.getString("afterTotal"))
            assertEquals(original,container.bets.getEntry(id))
            assertNull(reader.prepareEntryReview(edit().put("customerId",other.toString()),CherryEntryMutation.scope).review)
            assertTrue(runCatching{reader.confirmEntryReview(review.copy(terms=review.terms.copy(total=99)))}.exceptionOrNull() is DirectEntryReviewChangedException)
            journal.begin(review);assertEquals(review,CherryEntryJournal(context).load()?.review)
            assertNull(reader.readEntryReceipt(review))
            val receipt=reader.confirmEntryReview(review)
            assertEquals(listOf(id),receipt.ids)
            val changed=checkNotNull(container.bets.getEntry(id))
            assertEquals(2000L,changed.lines.single().amount)
            assertEquals(original.entry.payoutRate,changed.entry.payoutRate)
            assertEquals(original.entry.commissionRateBasisPoints,changed.entry.commissionRateBasisPoints)
            assertEquals(receipt,reader.readEntryReceipt(checkNotNull(journal.load()).review))
            assertEquals(changed,container.bets.getEntry(id))
            journal.saved(review,receipt.ids);assertEquals(receipt.ids,journal.load()?.savedIds);journal.clear(review)
            val deletion=checkNotNull(reader.prepareEntryReview(delete(),CherryEntryMutation.scope).review)
            assertEquals(2000L,deletion.mutation?.beforeBets?.single()?.amount)
            assertTrue(deletion.terms.bets.isEmpty())
            assertEquals(changed,container.bets.getEntry(id))
            journal.begin(deletion)
            assertNull(reader.readEntryReceipt(deletion))
            assertEquals(deletion,CherryEntryJournal(context).load()?.review)
            val deleted=reader.confirmEntryReview(deletion)
            assertNull(container.bets.getEntry(id))
            assertEquals(deleted,reader.readEntryReceipt(checkNotNull(journal.load()).review))
            journal.saved(deletion,deleted.ids);assertEquals(listOf(id),journal.load()?.savedIds);journal.clear(deletion)
            assertEquals(unchanged,container.bets.getEntry(otherId))
        }finally{file.delete();File(file.path+".bak").delete();File(file.path+".new").delete();db.close()}
    }

    @Test fun staleEditLimitAndSettlementRefuseWholeAction()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="C",createdAt=1,updatedAt=1))
            val day=LocalDate.of(2099,1,5);val session=DrawSession.MORNING
            val id=container.bets.confirm(c,a,day,session,"00 1000",QuickFormat.MANUAL,listOf(ExpandedBet("00",1000)))
            fun edit(raw:String="00 2000")=JSONObject().put("agentId",a.toString()).put("customerId",c.toString())
                .put("date",day.toString()).put("session",session.name).put("entryId",id.toString())
                .put("operation","edit").put("format","MANUAL").put("raw",raw)
            val stale=checkNotNull(reader.prepareEntryReview(edit(),CherryEntryMutation.scope).review)
            val original=checkNotNull(container.bets.getEntry(id))
            container.bets.edit(original.entry.copy(sourceText="00 1100"),listOf(ExpandedBet("00",1100)),QuickFormat.MANUAL)
            assertTrue(runCatching{reader.confirmEntryReview(stale)}.exceptionOrNull() is DirectEntryReviewChangedException)
            val changed=container.bets.getEntry(id)
            container.agentLimits.setAll(a,day,session,1500)
            val blocked=reader.prepareEntryReview(edit(),CherryEntryMutation.scope)
            assertEquals("blocked",blocked.response.getString("state"));assertNull(blocked.review)
            assertNull(reader.prepareEntryReview(edit("invalid"),CherryEntryMutation.scope).review)
            val ready=checkNotNull(reader.prepareEntryReview(edit("00 1000"),CherryEntryMutation.scope).review)
            db.settlementDao().upsert(SettlementEntity(agentId=a,date=day,session=session,totalBet=1100,payout=0,commission=0,netSettlement=1100,settledAt=1))
            assertTrue(runCatching{reader.confirmEntryReview(ready)}.exceptionOrNull() is DirectEntryReviewChangedException)
            assertNull(reader.prepareEntryReview(edit("00 1000"),CherryEntryMutation.scope).review)
            assertEquals(changed,container.bets.getEntry(id))
        }finally{db.close()}
    }
}
