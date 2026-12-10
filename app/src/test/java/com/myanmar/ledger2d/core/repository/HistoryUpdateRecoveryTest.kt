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

    @Test fun independentSessionConflictLeavesOtherSessionAvailable() {
        val selected=MissingHistoryPolicy.select(listOf(history(am="27"),history(am="28")))
        assertEquals(setOf(DrawSession.MORNING),selected.conflictingSessions)
        assertEquals("73",selected.row?.evening2d)
        assertNull(MissingHistoryPolicy.winner(null,selected,DrawSession.MORNING))
        assertEquals("73",MissingHistoryPolicy.winner(null,selected,DrawSession.EVENING))
    }
    @Test fun cachedHistoryCannotCertifyMissingFinalDigitButMayFillMatchingMetadata() {
        val old=daily().copy(morningValue=null)
        val local=MissingHistoryPolicy.localMetadata(old,history())!!
        assertEquals("-",local.evening2d)
        val filled=MissingHistoryPolicy.fill(old,local,day,2)!!
        assertEquals("100.2",filled.morningValue)
        assertNull(filled.evening2d)
        assertNull(MissingHistoryPolicy.localMetadata(null,history()))
    }
    @Test fun partialBootstrapIsRetriedOnNextTapWithoutChangingExistingFields()=runBlocking {
        start(false);val db=db()
        try{
            val past=day.minusDays(1)
            val partial=history(past,pm="-")
            val service=HistoryUpdateRecovery(db,ctx,{today}){_,_->listOf(partial)}
            assertTrue(service.update().pending>0)
            assertEquals("-",db.historyResultDao().get(past)?.evening2d)
            val next=HistoryUpdateRecovery(db,ctx,{today}){_,_->listOf(history(past),history())}
            assertFalse(next.update().initial)
            assertEquals("73",db.historyResultDao().get(past)?.evening2d)
            assertEquals("27",db.historyResultDao().get(past)?.morning2d)
        }finally{db.close()}
    }
    @Test fun explicitOffCompletesPlaceholderWithoutLosingSavedMetadata() {
        val old=history(am="-",pm="-").copy(morningSet="555.5",morningValue="100.2",
            eveningSet="777.7",eveningValue="200.3")
        val result=MissingHistoryPolicy.fillArchive(old,history(am="off",pm="off"))!!
        assertTrue(MissingHistoryPolicy.explicitClosed(result))
        assertEquals(old.morningSet,result.morningSet)
        assertEquals(old.morningValue,result.morningValue)
        assertEquals(old.eveningSet,result.eveningSet)
        assertEquals(old.eveningValue,result.eveningValue)
    }

    @Test fun explicitOffNeverReplacesAnExistingNumericHistoryDigit() {
        val old=history(am="27",pm="-")
        assertEquals(old,MissingHistoryPolicy.fillArchive(old,history(am="off",pm="off")))
    }

    @Test fun archiveClosurePersistsWithoutMutatingUserClosedDayTable()=runBlocking {
        start(true);val db=db()
        try{
            val off=history(am="off",pm="off")
            val service=HistoryUpdateRecovery(db,ctx,{today}){_,_->listOf(off)}
            service.update()
            assertTrue(MissingHistoryPolicy.explicitClosed(db.historyResultDao().get(day)))
            assertFalse(db.closedDayDao().isClosed(day))
            assertNull(db.liveDailyResultDao().get(day))
        }finally{db.close()}
    }
    @Test fun sessionMetadataMismatchDoesNotCombineDifferentObservations() {
        val old=daily().copy(eveningSet="999.0")
        val filled=MissingHistoryPolicy.fill(old,history(),day,2)
        assertEquals(old,filled)
    }

    @Test fun historyBackfillPromotesPlaceholderToOffButRespectsManualLock()=runBlocking {
        start(true);val db=db()
        try {
            db.historyResultDao().upsert(history(am="-",pm="-"))
            val service=HistoryUpdateRecovery(db,ctx,{today}){_,_->listOf(history(am="off",pm="off"))}
            service.update()
            assertTrue(MissingHistoryPolicy.explicitClosed(db.historyResultDao().get(day)))
        } finally { db.close() }

        start(true);val lockedDb=db()
        try {
            lockedDb.manualWinnerLockDao().upsert(ManualWinnerLockEntity(date=day,
                session=DrawSession.MORNING,createdAt=1,updatedAt=1))
            val service=HistoryUpdateRecovery(lockedDb,ctx,{today}){_,_->listOf(history(am="off",pm="off"))}
            service.update()
            assertFalse(MissingHistoryPolicy.explicitClosed(lockedDb.historyResultDao().get(day)))
        } finally { lockedDb.close() }
    }

    @Test fun correctedExternalClosureIsNotPermanent()=runBlocking {
        start(true);val db=db()
        try{
            val off=history(am="off",pm="off")
            HistoryUpdateRecovery(db,ctx,{today}){_,_->listOf(off)}.update()
            assertTrue(MissingHistoryPolicy.explicitClosed(db.historyResultDao().get(day)))
            val recovery=HistoryUpdateRecovery(db,ctx,{today}){_,_->listOf(history())}
            assertEquals(1,recovery.update().daily)
            assertFalse(MissingHistoryPolicy.explicitClosed(db.historyResultDao().get(day)))
            assertEquals("73",db.liveDailyResultDao().get(day)?.evening2d)
            assertTrue(db.auditDao().isRecoveredHistoryDigit(day.toEpochDay(),"EVENING","73"))
            assertFalse(db.closedDayDao().isClosed(day))
        }finally{db.close()}
    }
    @Test fun multipleMissedWeekdaysAndRepeatedRecoveryPreserveOriginalObservation()=runBlocking {
        start(true);val db=db()
        try{
            val later=day.plusDays(5)
            val missed=listOf(day,day.plusDays(3),day.plusDays(4))
            db.liveDailyResultDao().upsert(daily())
            val before=db.liveDailyResultDao().get(day)!!
            val service=HistoryUpdateRecovery(db,ctx,{later}){_,_->missed.map{history(it)}+history(later)}
            assertEquals(3,service.update().daily)
            assertEquals(0,service.update().daily)
            assertEquals(before.morningSourceAt,db.liveDailyResultDao().get(day)?.morningSourceAt)
            assertNull(db.liveDailyResultDao().get(later))
            assertNull(db.liveDailyResultDao().get(day.plusDays(1)))
            missed.forEach{assertEquals("73",db.liveDailyResultDao().get(it)?.evening2d)}
            assertFalse(db.auditDao().isRecoveredHistoryDigit(day.toEpochDay(),"MORNING","27"))
            assertTrue(db.auditDao().isRecoveredHistoryDigit(day.toEpochDay(),"EVENING","73"))
        }finally{db.close()}
    }
    @Test fun priorCalendarUsesOnlyCompatibleHistoryAndNeverChangesToday() {
        val old=daily()
        val prior=com.myanmar.ledger2d.feature.live.priorCalendarDaily(old,history(),today)
        assertEquals("73",prior.evening2d)
        assertNull(prior.eveningSourceAt)
        assertEquals(old.morningSourceAt,prior.morningSourceAt)
        assertEquals(old,com.myanmar.ledger2d.feature.live.priorCalendarDaily(old,history(),day))
        assertEquals("27",com.myanmar.ledger2d.feature.live.priorCalendarDaily(old,history(am="99"),today).morning2d)
    }
    @Test fun explicitOffConflictingWithTrustedLiveDoesNotCreateNewConfirmation() {
        val off=MissingHistoryPolicy.select(listOf(history(am="off",pm="off")))
        assertNull(MissingHistoryPolicy.winner(daily(),off,DrawSession.MORNING))
    }

    @Test fun cancelledFetchAndDateRolloverLeaveRecoveryUncommitted()=runBlocking {
        start(true);val db=db()
        try {
            db.liveDailyResultDao().upsert(daily())
            val old=db.liveDailyResultDao().get(day)
            val cancelled=HistoryUpdateRecovery(db,ctx,{today}){_,_->throw kotlinx.coroutines.CancellationException("cancel")}
            try{cancelled.update();fail("must cancel")}catch(_:kotlinx.coroutines.CancellationException){}
            assertEquals(old,db.liveDailyResultDao().get(day))
            var clock=today
            val rollover=HistoryUpdateRecovery(db,ctx,{clock}){_,_->clock=today.plusDays(1);listOf(history())}
            try{rollover.update();fail("must reject new date")}catch(_:IllegalStateException){}
            assertEquals(old,db.liveDailyResultDao().get(day))
            assertFalse(db.auditDao().isRecoveredHistoryDigit(day.toEpochDay(),"EVENING","73"))
        }finally{db.close()}
    }

    @Test fun currentDayLiveWriteDuringRecoveryFetchIsPreserved()=runBlocking {
        start(true);val db=db()
        try {
            val current=day.plusDays(3)
            val live=RoomLiveDailyResultRepository(db)
            val stamp=current.atTime(12,1).atZone(ZoneId.of("Asia/Yangon")).toInstant().toEpochMilli()
            val recovery=HistoryUpdateRecovery(db,ctx,{current}){_,_->
                live.apply(listOf(LiveDailyResultPatch(date=current,morning2d="11",morningSourceAt=stamp)))
                listOf(history(),history(current))
            }
            recovery.update()
            val currentRow=db.liveDailyResultDao().get(current)!!
            assertEquals("11",currentRow.morning2d)
            assertEquals(stamp,currentRow.morningSourceAt)
            assertNull(currentRow.evening2d)
            assertEquals("73",db.liveDailyResultDao().get(day)?.evening2d)
        }finally{db.close()}
    }


    @Test fun calendarManualOverrideCannotResurrectDeletedOrMismatchedMetadata() {
        val session=DrawSession.EVENING
        val lock=ManualWinnerLockEntity(date=day,session=session,createdAt=1,updatedAt=1)
        val winner=WinningNumberEntity(date=day,session=session,digit="79",createdAt=1,updatedAt=1)
        val deleted=com.myanmar.ledger2d.feature.live.calendarSessionOverride("73","100","200",
            emptyList(),listOf(lock),session)
        assertNull(deleted.digit);assertNull(deleted.set);assertNull(deleted.value)
        val corrected=com.myanmar.ledger2d.feature.live.calendarSessionOverride("73","100","200",
            listOf(winner),listOf(lock),session)
        assertEquals("79",corrected.digit);assertNull(corrected.set)
        val unchanged=com.myanmar.ledger2d.feature.live.calendarSessionOverride("73","100","200",
            emptyList(),emptyList(),session)
        assertEquals("73",unchanged.digit);assertEquals("100",unchanged.set)
    }
    @Test fun statusDoesNotCallIncompleteMetadataMissingResults() {
        val message=HistoryRecoverySummary(true,day.minusDays(1),day,history=985,pending=65).message()
        assertTrue(message.contains("985 updates"))
        assertTrue(message.contains("ဒေတာမစုံ/စစ်ရန် 65 ရက်"))
        assertTrue(message.contains(day.toString()))
    }

    @Test fun closureHintsIncludeConfirmedTodayButNeverHideContradictoryEvidence() {
        val off=history(am="off",pm="off")
        assertEquals(setOf(day),historicalClosureHints(listOf(off),emptyList(),emptyList(),emptyList(),today))
        assertEquals(setOf(today),historicalClosureHints(listOf(history(today,am="off",pm="off")),emptyList(),emptyList(),emptyList(),today))
        assertTrue(historicalClosureHints(listOf(off),listOf(daily()),emptyList(),emptyList(),today).isEmpty())
        assertEquals(setOf(day),historicalClosureHints(listOf(off),emptyList(),emptyList(),emptyList(),day))
        assertTrue(historicalClosureHints(listOf(off),emptyList(),emptyList(),emptyList(),day.minusDays(1)).isEmpty())
        assertEquals(setOf(day),historicalClosureHints(listOf(off),listOf(daily(am=null)),emptyList(),emptyList(),today))
        val manualWinner=WinningNumberEntity(date=day,session=DrawSession.MORNING,digit="27",createdAt=1,updatedAt=1)
        assertTrue(historicalClosureHints(listOf(off),emptyList(),listOf(manualWinner),emptyList(),today).isEmpty())
        val manualLock=ManualWinnerLockEntity(date=day,session=DrawSession.EVENING,createdAt=1,updatedAt=1)
        assertTrue(historicalClosureHints(listOf(off),emptyList(),emptyList(),listOf(manualLock),today).isEmpty())
        assertTrue(historicalClosureHints(listOf(history()),emptyList(),emptyList(),emptyList(),today).isEmpty())
    }
}
