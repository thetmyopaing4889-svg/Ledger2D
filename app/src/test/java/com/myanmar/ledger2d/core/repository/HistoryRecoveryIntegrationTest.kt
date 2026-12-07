package com.myanmar.ledger2d.core.repository

import android.app.Application
import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.*
import com.myanmar.ledger2d.feature.live.RoomWinningNumberAutoSavePolicy
import com.myanmar.ledger2d.feature.live.priorCalendarDaily
import com.myanmar.ledger2d.feature.main.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Synthetic, isolated parity check. No network, no real user records, no live timing changes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class HistoryRecoveryIntegrationTest {
    private val day=LocalDate.of(2026,11,30)
    private val next=day.plusDays(1)
    private val am=DrawSession.MORNING
    private val pm=DrawSession.EVENING
    private val zone=ZoneId.of("Asia/Yangon")
    private val ctx get()=RuntimeEnvironment.getApplication()
    private fun stamp(h:Int,m:Int)=day.atTime(h,m).atZone(zone).toInstant().toEpochMilli()
    private fun db()=Room.inMemoryDatabaseBuilder(ctx,LedgerDatabase::class.java).allowMainThreadQueries().build()
    private fun history()=HistoryResultEntity(date=day,morning2d="27",morningSet="1234.5",morningValue="100.2",
        evening2d="73",eveningSet="1240.6",eveningValue="200.3",modern930="01",internet930="02",modern200="03",internet200="04")
    private suspend fun seed(c:AppContainer):Triple<Long,Long,Long> {
        val a=c.database.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,createdAt=1,updatedAt=1))
        val x=c.database.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture C",createdAt=1,updatedAt=1))
        val entry=c.bets.confirm(x,a,day,pm,"fixture",QuickFormat.MANUAL,listOf(ExpandedBet("73",1000),ExpandedBet("12",200)))
        c.liveResults.apply(listOf(LiveDailyResultPatch(date=day,modern930="01",internet930="02",modern200="03",internet200="04",
            morning2d="27",morningSet="1234.5",morningValue="100.2",reference930SourceAt=stamp(9,30),
            reference200SourceAt=stamp(14,0),morningSourceAt=stamp(12,1))))
        c.winners.syncFromLive(day,am,"27")
        return Triple(a,x,entry)
    }
    @Test fun interruptedSessionMatchesNormalFinalResultAcrossPersistedReaders()=runBlocking {
        val prefs=ctx.getSharedPreferences(HistoryRecoveryStart.PREFS,Context.MODE_PRIVATE)
        prefs.edit().clear().putString("start",day.toString()).putBoolean("initialized",true).commit()
        val live=db();val repaired=db()
        val a=AppContainer(live);val b=AppContainer(repaired)
        val av=LedgerViewModel(a);val bv=LedgerViewModel(b)
        try{
            val (agent,customer,_)=seed(a)
            val (otherAgent,otherCustomer,entry)=seed(b)
            val oldEntry=b.bets.getEntry(entry)
            val oldDaily=b.liveResults.get(day)!!
            val oldMorning=b.winners.get(day,am)
            val range=StatementRange(day,day)
            assertFalse(bv.customerReport(otherCustomer,day,pm).winnerAvailable)
            assertEquals(1,bv.customerStatement(otherAgent,otherCustomer,range,pm).totals.awaitingDraws)

            // Normal path: existing Room patch writer + current-day winner policy.
            a.liveResults.apply(listOf(LiveDailyResultPatch(date=day,evening2d="73",eveningSet="1240.6",
                eveningValue="200.3",eveningSourceAt=stamp(16,30))))
            RoomWinningNumberAutoSavePolicy.candidates(a.liveResults.get(day)!!,day,LocalTime.of(16,31),false)
                .forEach{a.winners.syncFromLive(it.date,it.session,it.digit)}
            assertEquals("73",a.winners.get(day,pm)?.digit)

            // Missed result: same public history fields, injected through production recovery.
            val service=HistoryUpdateRecovery(repaired,ctx,{next}){_,_->listOf(history())}
            val summary=service.update()
            assertEquals(1,summary.daily);assertEquals(1,summary.winners)
            val normal=a.liveResults.get(day)!!
            val recovered=b.liveResults.get(day)!!
            assertEquals(normal.copy(id=recovered.id,updatedAt=recovered.updatedAt,eveningSourceAt=null),recovered)
            assertEquals(oldDaily.morningSourceAt,recovered.morningSourceAt)
            assertEquals(oldMorning,b.winners.get(day,am))
            assertEquals(oldEntry,b.bets.getEntry(entry))
            assertNull(b.liveResults.get(next))

            // Real report and statement entry points, not replacement calculators.
            val normalCustomer=av.customerReport(customer,day,pm)
            val recoveredCustomer=bv.customerReport(otherCustomer,day,pm)
            assertEquals(normalCustomer,recoveredCustomer)
            assertTrue(recoveredCustomer.winnerAvailable)
            assertEquals("73",recoveredCustomer.winningDigit)
            assertEquals(av.agentReport(agent,day,pm),bv.agentReport(otherAgent,day,pm))
            assertEquals(av.customerStatement(agent,customer,range,pm),bv.customerStatement(otherAgent,otherCustomer,range,pm))
            assertEquals(av.agentStatement(agent,range,pm),bv.agentStatement(otherAgent,range,pm))
            assertEquals(av.weeklyCustomerReport(customer,day,true),bv.weeklyCustomerReport(otherCustomer,day,true))

            val liveRows=a.liveResults.observeAll().first()
            val recoveredRows=b.liveResults.observeAll().first()
            val liveWinners=a.winners.observeAll().first()
            val repairedWinners=b.winners.observeAll().first()
            assertEquals(priorDailyDisplayDigits(liveRows,emptyList(),next),priorDailyDisplayDigits(recoveredRows,emptyList(),next))
            assertEquals("73",priorCalendarDaily(recovered,null,next).evening2d)
            assertEquals("1240.6",priorCalendarDaily(recovered,null,next).eveningSet)
            val normalDraws=Historic2DDataSource.resolve(liveRows,emptyList(),next,LocalTime.of(10,0),liveWinners).draws
            val repairedDraws=Historic2DDataSource.resolve(recoveredRows,emptyList(),next,LocalTime.of(10,0),repairedWinners).draws
            assertEquals(normalDraws,repairedDraws)
            // Already-frozen synthetic snapshot: compare only recorded outcomes; no retroactive creation.
            val target=DrawIdentity(day,pm)
            val frozen=CherrySuccessSnapshot(target,stamp(15,0),
                listOf(CherrySuccessRule("fixture","Fixture",CherryTab.CURRENT,CherrySuccessCriterion.PAIR,listOf("73"))))
            val normalChecks=CherrySuccessEngine.completed(listOf(frozen),CherryVerifiedHistory.results(normalDraws))
            val repairedChecks=CherrySuccessEngine.completed(listOf(frozen),CherryVerifiedHistory.results(repairedDraws))
            assertEquals(normalChecks,repairedChecks)
            assertEquals(1,repairedChecks.size)
            assertTrue(repairedChecks.single().checks.single().correct)
            assertTrue(CherrySuccessEngine.completed(emptyList(),CherryVerifiedHistory.results(repairedDraws)).isEmpty())
            assertTrue(repaired.auditDao().isRecoveredHistoryDigit(day.toEpochDay(),"EVENING","73"))
            assertFalse(live.auditDao().isRecoveredHistoryDigit(day.toEpochDay(),"EVENING","73"))
            val repeat=service.update()
            assertEquals(0,repeat.daily);assertEquals(0,repeat.winners)
            assertEquals(recovered,b.liveResults.get(day))
        }finally{
            av.viewModelScope.cancel();bv.viewModelScope.cancel()
            live.close();repaired.close();prefs.edit().clear().commit()
        }
    }
}
