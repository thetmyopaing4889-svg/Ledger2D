package com.myanmar.ledger2d.core.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.domain.QuickFormat
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.model.ExpandedBet
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class HistoryUpdateRecoveryTest {
    private val day=LocalDate.of(2026,12,4)
    private val today=day.plusDays(1)
    private val ctx get()=RuntimeEnvironment.getApplication()
    private fun history(date:LocalDate=day,am:String="27",pm:String="73")=
        HistoryResultEntity(date=date,morning2d=am,morningSet="1234.5",morningValue="100.2",
            evening2d=pm,eveningSet="1240.6",eveningValue="200.3",
            modern930="01",internet930="02",modern200="03",internet200="04")
    private fun daily(date:LocalDate=day,am:String?="27",pm:String?=null):LiveDailyResultEntity {
        val stamp=date.atTime(12,1).atZone(ZoneId.of("Asia/Yangon")).toInstant().toEpochMilli()
        return LiveDailyResultEntity(date=date,modern930="01",internet930="02",modern200="03",internet200="04",
            morning2d=am,morningSet="1234.5",morningValue="100.2",evening2d=pm,eveningSet=null,eveningValue=null,
            reference930SourceAt=null,reference200SourceAt=null,morningSourceAt=stamp,eveningSourceAt=null,updatedAt=1)
    }
    @Before fun clear(){ctx.getSharedPreferences(HistoryRecoveryStart.PREFS,Context.MODE_PRIVATE).edit().clear().commit()}
    private fun start(ready:Boolean) {
        ctx.getSharedPreferences(HistoryRecoveryStart.PREFS,Context.MODE_PRIVATE).edit()
            .putString("start",day.toString()).putBoolean("initialized",ready).commit()
    }
    private fun db()=Room.inMemoryDatabaseBuilder(ctx,LedgerDatabase::class.java).allowMainThreadQueries().build()

    @Test fun firstUpdateWritesOnlyBeforeStartThenRecoveryIsMissingOnly()=runBlocking {
        start(false);val db=db()
        try{
            val source=listOf(history(day.minusDays(1)),history(),history(today))
            val service=HistoryUpdateRecovery(db,ctx,{today}){_,_->source}
            assertTrue(service.update().initial)
            assertNotNull(db.historyResultDao().get(day.minusDays(1)))
            assertNull(db.historyResultDao().get(day))
            assertNull(db.liveDailyResultDao().get(day))
            assertFalse(service.update().initial)
            assertEquals("73",db.liveDailyResultDao().get(day)?.evening2d)
            assertNull(db.liveDailyResultDao().get(today))
            assertNull(db.winningNumberDao().get(day,DrawSession.EVENING))
            assertEquals(0,service.update().daily)
        }finally{db.close()}
    }

    @Test fun missingSessionRestoresOnlyUnownedWinnerAndPreservesEntries()=runBlocking {
        start(true);val db=db()
        try{
            val agent=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="C",createdAt=1,updatedAt=1))
            val bet=RoomBetRepository(db)
            val id=bet.confirm(customer,agent,day,DrawSession.EVENING,"73 1000",QuickFormat.MANUAL,
                listOf(ExpandedBet("73",1000)))
            val entry=bet.getEntry(id)
            db.liveDailyResultDao().upsert(daily())
            val before=db.liveDailyResultDao().get(day)!!
            val service=HistoryUpdateRecovery(db,ctx,{today}){_,_->listOf(history())}
            val result=service.update()
            assertEquals(1,result.daily);assertEquals(1,result.winners)
            assertEquals("73",db.winningNumberDao().get(day,DrawSession.EVENING)?.digit)
            val after=db.liveDailyResultDao().get(day)!!
            assertEquals(before.id,after.id);assertEquals(before.morningSourceAt,after.morningSourceAt)
            assertEquals("27",after.morning2d);assertNull(after.eveningSourceAt)
            assertEquals(entry,bet.getEntry(id))
            assertEquals(0,service.update().winners)
            assertNull(db.winningNumberDao().get(day,DrawSession.MORNING))
        }finally{db.close()}
    }

    @Test fun conflictAndManualTombstoneCannotCreateWinner()=runBlocking {
        start(true);val db=db()
        try{
            val agent=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="C",createdAt=1,updatedAt=1))
            RoomBetRepository(db).confirm(customer,agent,day,DrawSession.EVENING,"73 1000",
                QuickFormat.MANUAL,listOf(ExpandedBet("73",1000)))
            db.liveDailyResultDao().upsert(daily())
            val conflict=HistoryUpdateRecovery(db,ctx,{today}){_,_->listOf(history(),history(pm="74"))}
            assertEquals(1,conflict.update().conflicts)
            assertNull(db.winningNumberDao().get(day,DrawSession.EVENING))
            db.manualWinnerLockDao().upsert(ManualWinnerLockEntity(date=day,session=DrawSession.EVENING,createdAt=1,updatedAt=1))
            val valid=HistoryUpdateRecovery(db,ctx,{today}){_,_->listOf(history())}
            assertEquals(0,valid.update().winners)
            assertNull(db.liveDailyResultDao().get(day)?.evening2d)
        }finally{db.close()}
    }

    @Test fun closedDateAndOfflineSourceDoNotReplaceExistingData()=runBlocking {
        start(true);val db=db()
        try{
            db.liveDailyResultDao().upsert(daily())
            val before=db.liveDailyResultDao().get(day)
            val offline=HistoryUpdateRecovery(db,ctx,{today}){_,_->error("offline")}
            assertTrue(offline.update().sourceUnavailable)
            assertEquals(before,db.liveDailyResultDao().get(day))
            db.closedDayDao().upsert(ClosedDayEntity(date=day,createdAt=1,updatedAt=1))
            val service=HistoryUpdateRecovery(db,ctx,{today}){_,_->error("must not fetch")}
            assertEquals(0,service.update().daily)
            assertEquals(before,db.liveDailyResultDao().get(day))
        }finally{db.close()}
    }
    @Test fun failedBootstrapStaysInitialAndDuplicateConflictIsNotFirstWins()=runBlocking {
        start(false);val db=db()
        try{
            try{HistoryUpdateRecovery(db,ctx,{today}){_,_->error("offline")}.update();fail("must fail")}
            catch(_:IllegalStateException){}
            assertFalse(ctx.getSharedPreferences(HistoryRecoveryStart.PREFS,Context.MODE_PRIVATE).getBoolean("initialized",false))
            assertTrue(MissingHistoryPolicy.select(listOf(history(),history(pm="74"))).conflict)
            assertEquals("73",MissingHistoryPolicy.select(listOf(history(am="off",pm="off"),history())).row?.evening2d)
        }finally{db.close()}
    }
}
