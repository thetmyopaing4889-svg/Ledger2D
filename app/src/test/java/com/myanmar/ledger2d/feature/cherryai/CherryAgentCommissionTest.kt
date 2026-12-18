package com.myanmar.ledger2d.feature.cherryai

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.CustomerRebateRepository
import com.myanmar.ledger2d.feature.main.AgentLedgerFrame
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
class CherryAgentCommissionTest {
    private val day = LocalDate.of(2026,12,1)
    private val range = StatementRange(day,day)
    private val am = DrawSession.MORNING
    private val pm = DrawSession.EVENING
    private data class Account(val agent:Long, val customer:Long)

    private fun inDb(block:suspend (LedgerDatabase)->Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try { block(db) } finally { db.close() }
    }

    private suspend fun account(db:LedgerDatabase, name:String):Account {
        val a = db.agentDao().upsert(AgentEntity(name=name,rate=85,createdAt=1,updatedAt=1))
        val c = db.customerDao().upsert(CustomerEntity(agentId=a,name="Same display name",
            commissionRateBasisPoints=1500,createdAt=1,updatedAt=1))
        return Account(a,c)
    }

    private suspend fun stake(db:LedgerDatabase, who:Account, session:DrawSession, win:Boolean=false) {
        val id = db.betDao().insertEntry(BetEntryEntity(agentId=who.agent,customerId=who.customer,
            drawDate=day,drawSession=session,sourceText="fixture",commissionRateBasisPoints=1500,
            commissionAmount=15000,payoutRate=80,createdAt=1,updatedAt=1))
        db.betDao().insertLines(listOf(
            BetLineEntity(betEntryId=id,digit=if(win)"00" else "12",amount=2000),
            BetLineEntity(betEntryId=id,digit="34",amount=98000)))
    }

    private suspend fun winner(db:LedgerDatabase) {
        db.winningNumberDao().upsert(WinningNumberEntity(date=day,session=am,digit="00",createdAt=1,updatedAt=1))
    }

    private suspend fun confirm(db:LedgerDatabase, who:Account, rate:Int) {
        val repo = CustomerRebateRepository(db)
        val snapshot = repo.prepare(who.customer,range,am)
        // Exactly 100,000 stake per fixture. Simulate one completed page, no file output.
        assertEquals(1,repo.exportAndCommit(snapshot,rate,rate*10L,1) { 1 })
    }

    // Independent reference using the report query shape from LedgerViewModel.agentStatement.
    private suspend fun report(db:LedgerDatabase, agent:Long, session:DrawSession?) = db.withTransaction {
        val dao = db.betDao()
        AgentStatementCalculator.build(
            dao.agentStatementRatedRows(agent,day,day).map {
                AgentRatedStake(it.agentId,it.customerId,it.drawDate,it.drawSession,it.digit,it.amount,it.payoutRate,it.slotCount)
            },
            dao.agentStatementCommissionRows(agent,day,day).map {
                AgentSavedCommission(it.agentId,it.customerId,it.drawDate,it.drawSession,it.commission)
            },
            db.winningNumberDao().getAll().associate { (it.date to it.session) to it.digit },session)
    }

    private suspend fun rows(db:LedgerDatabase, agent:Long, session:DrawSession?) =
        NetCommissionLedger.select(db.customerCommissionRebateDao().observeNetCommissionLedger(day).first(),range,agent,session)

    private suspend fun summary(reader:CherryNativeRead, who:Account, session:DrawSession) =
        reader.typedRead("session_summary",JSONObject().put("kind","agent").put("id",who.agent.toString())
            .put("date",day.toString()).put("session",session.name)).getJSONObject("summary")

    @Test fun equalSavedAmountsStayEqualWhenConfirmedRebatesDiffer() = inDb { db ->
        val a = account(db,"A")
        val b = account(db,"B")
        stake(db,a,am,true)
        stake(db,b,am)
        winner(db)
        confirm(db,a,500)
        confirm(db,b,800)
        val reader = CherryNativeRead(AppContainer(db))
        val before = db.customerCommissionRebateDao().observeThrough(day).first()
        for ((who,rebate) in listOf(a to 5000L,b to 8000L)) {
            val result = report(db,who.agent,am)
            val totals = NetCommissionLedger.totals(rows(db,who.agent,am))
            assertEquals(15000L,result.totals.savedNetCommission)
            assertEquals(15000L,result.totals.completedNetCommission)
            assertEquals(100000L,result.totals.totalStake)
            assertEquals(2L,result.totals.digitSlots)
            assertEquals(NetCommissionTotals(15000L,rebate,15000L-rebate,0),totals)
            val s = summary(reader,who,am)
            assertEquals("15000",s.getString("commission"))
            assertEquals("00",s.getString("savedDigit"))
            assertEquals(if (who==a) "160000" else "0",s.getString("payout"))
            assertFalse(s.has("net") || s.has("rebate"))
        }
        // The two agents' opposite directions must not be offset across agents.
        assertEquals(75000L to 85000L,AgentLedgerFrame.userDirections(report(db,-1L,am).draws))
        assertEquals(before,db.customerCommissionRebateDao().observeThrough(day).first())
    }

    @Test fun pendingStakeDoesNotSettleAndNoConfirmationDiffersFromConfirmedZero() = inDb { db ->
        val a = account(db,"A")
        stake(db,a,am)
        stake(db,a,pm)
        winner(db)
        confirm(db,a,0)
        val morning = rows(db,a.agent,am).single()
        val evening = rows(db,a.agent,pm).single()
        assertEquals(0L,morning.savedRebate)
        assertNull(evening.savedRebate)
        assertEquals(15000L,morning.net)
        assertEquals(15000L,evening.net)
        val pending = report(db,a.agent,pm).totals
        assertEquals(1,pending.pendingDraws)
        assertNull(pending.settlementAmount)
        assertEquals(0L,pending.completedNetCommission)
        val both = report(db,a.agent,null).totals
        assertEquals(30000L,both.savedNetCommission)
        assertEquals(15000L,both.completedNetCommission)
        assertEquals(85000L,both.settlementAmount)
        val reader = CherryNativeRead(AppContainer(db))
        assertTrue(summary(reader,a,pm).isNull("payout"))
        assertEquals("0",summary(reader,a,am).getString("payout"))
    }

    @Test fun staleRateAndOrphanNeedReviewEvenWithAnotherPositiveDraw() = inDb { db ->
        val a = account(db,"A")
        stake(db,a,am)
        stake(db,a,pm)
        winner(db)
        confirm(db,a,500)
        val bets = db.betDao()
        val entry = bets.getEntriesForCustomerDraw(a.customer,day,am).single().entry
        bets.updateEntry(entry.copy(commissionRateBasisPoints=400))
        val stale = NetCommissionLedger.totals(rows(db,a.agent,null))
        assertEquals(NetCommissionTotals(30000L,5000L,null,1),stale)
        assertEquals(15000L,report(db,a.agent,am).totals.savedNetCommission)
        bets.deleteEntry(entry)
        assertTrue(rows(db,a.agent,am).single().orphan)
        assertEquals(NetCommissionTotals(15000L,5000L,null,1),NetCommissionLedger.totals(rows(db,a.agent,null)))
        assertEquals(0,report(db,a.agent,am).totals.draws)
        assertTrue(rows(db,a.agent,pm).single().net != null)
    }

    @Test fun fullRebateCanGiveZeroNetWithNonzeroReportAndNoPaymentEvidence() = inDb { db ->
        val a = account(db,"A")
        stake(db,a,am)
        winner(db)
        confirm(db,a,1500)
        assertEquals(NetCommissionTotals(15000L,15000L,0L,0),NetCommissionLedger.totals(rows(db,a.agent,am)))
        assertEquals(15000L,report(db,a.agent,am).totals.savedNetCommission)
        assertEquals(85000L,report(db,a.agent,am).totals.settlementAmount)
        assertTrue(rows(db,a.agent,pm).isEmpty())
    }
    private fun action(who:Account, view:String, session:DrawSession?=null) = JSONObject()
        .put("agentId",who.agent.toString()).put("start",day.toString()).put("end",day.toString())
        .put("view",view).apply { if (session != null) put("session",session.name) }

    @Test fun reportScopeNeedsARealAgentAndNeverAParentOrExpiredIdentity() {
        val a = Account(7L,12L)
        val request = action(a,"REPORT")
        val ids = CherryCustomerStatement.Identities(refresh=true)
        fun found(kind:String,id:String) = JSONObject().put("scope","directory_identity").put("status","ok")
            .put("kind",kind).put("matchCount",1).put("matches",org.json.JSONArray()
                .put(JSONObject().put("id",id).put("agentId","7")))
        ids.observe(found("customer","12"))
        assertFalse(ids.permitsReport(request))
        ids.observe(found("agent","7"))
        assertTrue(ids.permitsReport(request))
        assertTrue(ids.permitsReport(action(a,"COMMISSION",am)))
        for ((k,v) in listOf("agentId" to "-1","agentId" to "07","view" to "ALL","session" to "BOTH",
            "start" to "2026-02-29","end" to "2027-01-01","end" to "2026-11-30","customerId" to "12")) {
            assertFalse(CherryAgentReport.validAction(action(a,"REPORT").put(k,v)))
        }
        ids.observe(JSONObject().put("scope","agent_report").put("status","unavailable"),request)
        assertFalse(ids.permitsReport(request))
        assertFalse(CherryNativeRead.typedScopes.contains(CherryAgentReport.scope))
    }

    @Test fun reportToolMatchesNativeSourcesAndKeepsTheTwoViewsSeparate() = inDb { db ->
        val a = account(db,"Private A")
        val b = account(db,"Private B")
        stake(db,a,am,true)
        stake(db,b,am)
        stake(db,a,pm)
        winner(db)
        confirm(db,a,500)
        confirm(db,b,800)
        val reader = CherryNativeRead(AppContainer(db))
        val before = db.customerCommissionRebateDao().observeThrough(day).first()
        suspend fun read(who:Account, view:String, session:DrawSession?):JSONObject {
            val result = reader.typedRead(CherryAgentReport.scope,action(who,view,session))
            assertEquals("ok",result.getString("status"))
            assertFalse(result.toString().contains("Private"))
            assertFalse(result.toString().contains("Same display name"))
            assertFalse(result.has("customerId") || result.has("entries"))
            return result
        }
        for (who in listOf(a,b)) {
            val reportResult = read(who,"REPORT",am)
            val reference = report(db,who.agent,am)
            val (receive,pay) = AgentLedgerFrame.userDirections(reference.draws)
            assertEquals(receive.toString(),reportResult.getString("userReceives"))
            assertEquals(pay.toString(),reportResult.getString("userPays"))
            assertEquals("15000",reportResult.getString("commission"))
            assertFalse(reportResult.has("net") || reportResult.has("rebate"))
            val review = read(who,"COMMISSION",am)
            val ledger = NetCommissionLedger.totals(rows(db,who.agent,am))
            assertEquals(ledger.gross.toString(),review.getString("gross"))
            assertEquals(ledger.rebate.toString(),review.getString("rebate"))
            assertEquals(ledger.net.toString(),review.getString("net"))
            assertEquals(1,review.getInt("confirmed"))
            assertFalse(review.has("userPays") || review.has("stake"))
        }
        val both = read(a,"REPORT",null)
        assertEquals("30000",both.getString("commission"))
        assertEquals("15000",both.getString("completedCommission"))
        assertEquals("75000",both.getString("userReceives"))
        assertEquals(1,both.getInt("pending"))
        val pending = read(a,"REPORT",pm)
        assertTrue(pending.isNull("userPays") && pending.isNull("userReceives") && pending.isNull("payout"))
        val partial = read(a,"COMMISSION",null)
        assertEquals(2,partial.getInt("rows"))
        assertEquals(1,partial.getInt("confirmed"))
        assertEquals("25000",partial.getString("net"))
        val unconfirmed = read(a,"COMMISSION",pm)
        assertTrue(unconfirmed.isNull("rebate"))
        assertEquals("15000",unconfirmed.getString("net"))
        assertEquals(true,CherryAgentReport.empty(read(b,"COMMISSION",pm)))
        assertEquals(true,CherryAgentReport.empty(read(b,"REPORT",pm)))
        val gone = reader.typedRead(CherryAgentReport.scope,action(Account(9999,1),"REPORT"))
        assertEquals("unavailable",gone.getString("status"))
        assertNull(CherryAgentReport.empty(gone))
        assertEquals(before,db.customerCommissionRebateDao().observeThrough(day).first())
    }

    @Test fun reportToolRetainsConfirmedZeroAndStaleOrOrphanRowsWithoutGuessingNet() = inDb { db ->
        val a = account(db,"Private")
        stake(db,a,am)
        winner(db)
        val reader = CherryNativeRead(AppContainer(db))
        suspend fun read() = reader.typedRead(CherryAgentReport.scope,action(a,"COMMISSION",am))
        confirm(db,a,0)
        assertEquals("0",read().getString("rebate"))
        confirm(db,a,1500)
        assertEquals("0",read().getString("net"))
        val bets = db.betDao()
        val e = bets.getEntriesForCustomerDraw(a.customer,day,am).single().entry
        bets.updateEntry(e.copy(commissionRateBasisPoints=400))
        val stale = read()
        assertEquals(1,stale.getInt("conflicts"))
        assertTrue(stale.isNull("net"))
        bets.deleteEntry(e)
        val orphan = read()
        assertEquals(1,orphan.getInt("orphans"))
        assertEquals("15000",orphan.getString("rebate"))
        assertTrue(orphan.isNull("net"))
        assertEquals(false,CherryAgentReport.empty(orphan))
    }
}
