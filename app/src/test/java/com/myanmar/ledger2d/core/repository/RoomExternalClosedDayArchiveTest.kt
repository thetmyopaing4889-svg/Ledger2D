package com.myanmar.ledger2d.core.repository

import android.app.Application
import androidx.room.Room
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.model.DrawSession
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
class RoomExternalClosedDayArchiveTest {
    private val date = LocalDate.of(2026,12,10)
    private fun db() = Room.inMemoryDatabaseBuilder(
        RuntimeEnvironment.getApplication(), LedgerDatabase::class.java,
    ).allowMainThreadQueries().build()

    @Test fun confirmedOffIsSavedIdempotentlyWithoutCreatingUserClosedDayOrWinner() = runBlocking {
        val db = db()
        try {
            val archive = RoomExternalClosedDayArchive(db)
            assertTrue(archive.saveConfirmed(date))
            val saved = db.historyResultDao().get(date)!!
            assertTrue(MissingHistoryPolicy.explicitClosed(saved))
            assertEquals("-",saved.morningSet)
            assertEquals("-",saved.eveningValue)
            assertFalse(db.closedDayDao().isClosed(date))
            DrawSession.entries.forEach { assertNull(db.winningNumberDao().get(date,it)) }
            assertFalse(archive.saveConfirmed(date))
            assertEquals(saved,db.historyResultDao().get(date))
        } finally { db.close() }
    }

    @Test fun existingReferenceMetadataIsPreservedWhenAddingOffMarker() = runBlocking {
        val db = db()
        try {
            val old = HistoryResultEntity(date=date,morning2d="-",morningSet="1234.5",morningValue="678.9",
                evening2d="-",eveningSet="2222.2",eveningValue="333.3",modern930="12",internet930="34",
                modern200="56",internet200="78")
            db.historyResultDao().upsert(old)
            assertTrue(RoomExternalClosedDayArchive(db).saveConfirmed(date))
            val saved = db.historyResultDao().get(date)!!
            assertEquals("off",saved.morning2d)
            assertEquals("off",saved.evening2d)
            assertEquals(old.morningSet,saved.morningSet)
            assertEquals(old.morningValue,saved.morningValue)
            assertEquals(old.eveningSet,saved.eveningSet)
            assertEquals(old.eveningValue,saved.eveningValue)
            assertEquals("12",saved.modern930)
            assertEquals("78",saved.internet200)
        } finally { db.close() }
    }

    @Test fun numericResultsAndManualOwnershipAlwaysWinOverExternalOff() = runBlocking {
        val db = db()
        try {
            val archive = RoomExternalClosedDayArchive(db)
            db.winningNumberDao().upsert(WinningNumberEntity(date=date,session=DrawSession.MORNING,
                digit="21",createdAt=1,updatedAt=1))
            assertFalse(archive.saveConfirmed(date))
            assertNull(db.historyResultDao().get(date))

            db.winningNumberDao().delete(db.winningNumberDao().get(date,DrawSession.MORNING)!!)
            db.manualWinnerLockDao().upsert(ManualWinnerLockEntity(date=date,session=DrawSession.EVENING,
                createdAt=1,updatedAt=1))
            assertFalse(archive.saveConfirmed(date))
            assertNull(db.historyResultDao().get(date))

            db.manualWinnerLockDao().upsert(ManualWinnerLockEntity(date=date.minusDays(1),
                session=DrawSession.EVENING,createdAt=1,updatedAt=1))
            db.closedDayDao().upsert(ClosedDayEntity(date=date,createdAt=1,updatedAt=1))
            assertFalse(archive.saveConfirmed(date))
            assertNull(db.historyResultDao().get(date))
        } finally { db.close() }
    }

    @Test fun existingNumericHistoryAndLiveDigitsAreNeverOverwritten() = runBlocking {
        val db = db()
        try {
            db.historyResultDao().upsert(HistoryResultEntity(date=date,morning2d="27",morningSet="100",
                morningValue="10",evening2d="-",eveningSet="-",eveningValue="-",
                modern930="-",internet930="-",modern200="-",internet200="-"))
            assertFalse(RoomExternalClosedDayArchive(db).saveConfirmed(date))
            assertEquals("27",db.historyResultDao().get(date)?.morning2d)
            db.historyResultDao().upsert(HistoryResultEntity(date=date.plusDays(1),morning2d="-",
                morningSet="-",morningValue="-",evening2d="-",eveningSet="-",eveningValue="-",
                modern930="-",internet930="-",modern200="-",internet200="-"))
            db.liveDailyResultDao().upsert(LiveDailyResultEntity(date=date.plusDays(1),
                modern930=null,internet930=null,modern200=null,internet200=null,
                morning2d=null,morningSet=null,morningValue=null,evening2d="73",
                eveningSet=null,eveningValue=null,reference930SourceAt=null,reference200SourceAt=null,
                morningSourceAt=null,eveningSourceAt=1,updatedAt=1))
            assertFalse(RoomExternalClosedDayArchive(db).saveConfirmed(date.plusDays(1)))
            assertEquals("-",db.historyResultDao().get(date.plusDays(1))?.evening2d)
        } finally { db.close() }
    }
}
