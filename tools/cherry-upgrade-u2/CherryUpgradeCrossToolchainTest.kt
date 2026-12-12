package com.myanmar.ledger2d.core.backup

import android.app.Application
import android.content.Context
import android.net.Uri
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.database.AuditEventEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.domain.QuickFormat
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.model.ExpandedBet
import com.myanmar.ledger2d.core.profile.ProfileKind
import com.myanmar.ledger2d.core.profile.ProfilePhotoStore
import com.myanmar.ledger2d.core.repository.RoomBetRepository
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Synthetic only: independently compiled against 2204 and U1.
 * No application source changes, real user database or real credentials. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33], manifest=Config.NONE, application=Application::class)
class CherryUpgradeCrossToolchainTest {
    private val day = LocalDate.of(2026,12,1)
    private val password = "Synthetic-U2-fixture-only#2026"
    private val photo = byteArrayOf(0xFF.toByte(),0xD8.toByte(),0xFF.toByte(),1,2,3)
    private val dbName = "ledger2d.db"
    private val prefsName = "cherry_upgrade_u2_qa"

    private fun dir(): File = File(requireNotNull(System.getenv("CHERRY_U2_FIXTURES")))
    private fun ctx(): Application = RuntimeEnvironment.getApplication()
    private fun reset(c: Context) {
        c.deleteDatabase(dbName)
        ProfilePhotoStore.photoDirectory(c).deleteRecursively()
        c.getSharedPreferences(prefsName,Context.MODE_PRIVATE).edit().clear().commit()
    }

    private suspend fun verify(db: LedgerDatabase) {
        assertEquals("Synthetic agent", db.agentDao().get(1L)!!.name)
        assertEquals(80L, db.agentDao().get(1L)!!.rate)
        assertEquals("Synthetic customer", db.customerDao().get(1L)!!.name)
        assertEquals(1500, db.customerDao().get(1L)!!.commissionRateBasisPoints)
        val entry = RoomBetRepository(db).getEntry(1L)!!.entry
        assertEquals(80L, entry.payoutRate)
        assertTrue(db.auditDao().isRecoveredHistoryDigit(20700,"EVENING","73"))
        val sql = db.openHelper.readableDatabase
        assertEquals(14, sql.version)
        sql.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok",it.getString(0)); assertFalse(it.moveToNext()) }
        sql.query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
        for (table in listOf("agents","customers","bet_entries","bet_lines")) {
            sql.query("SELECT COUNT(*) FROM " + table).use { assertTrue(it.moveToFirst()); assertEquals(table,1L,it.getLong(0)) }
        }
    }

    @Test fun produce() { runBlocking {
        val c=ctx()
        reset(c)
        val output=dir()
        output.mkdirs()
        val db=LedgerDatabase.create(c)
        try {
            val a=db.agentDao().upsert(AgentEntity(name="Synthetic agent",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=a,name="Synthetic customer",commissionRateBasisPoints=1500,createdAt=1,updatedAt=1))
            assertEquals(1L,a); assertEquals(1L,customer)
            val entry=RoomBetRepository(db).confirm(customer,a,day,DrawSession.MORNING,
                "33 1000",QuickFormat.MANUAL,listOf(ExpandedBet("33",1000L)))
            assertEquals(1L,entry)
            db.auditDao().insert(AuditEventEntity(entityType="HISTORY_RESULT_RECOVERY",entityId=20700,action="EVENING",detail="73",createdAt=1))
            verify(db)
            val f=ProfilePhotoStore(c).photoFile(ProfileKind.AGENT,a)
            f.parentFile!!.mkdirs()
            f.writeBytes(photo)
            assertTrue(c.getSharedPreferences(prefsName,Context.MODE_PRIVATE).edit().putString("sentinel","original").commit())
            CherryBackupManager(c,db).backup(Uri.fromFile(File(output,"fixture.cherrybackup")),password.toCharArray())
            db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { assertTrue(it.moveToFirst()); assertEquals(0,it.getInt(0)) }
        } finally { db.close() }
        val actual=c.getDatabasePath(dbName)
        assertTrue(actual.isFile)
        assertFalse(File(actual.path+"-wal").let { it.exists() && it.length()>0 })
        actual.copyTo(File(output,"fixture.db"),overwrite=true)
        assertTrue(File(output,"fixture.cherrybackup").length()>0)
        reset(c)
    } }

    @Test fun consume() { runBlocking {
        val c=ctx()
        reset(c)
        val input=dir()
        val actual=c.getDatabasePath(dbName)
        actual.parentFile!!.mkdirs()
        File(input,"fixture.db").copyTo(actual,overwrite=true)
        val db=LedgerDatabase.create(c)
        try {
            // Open the other toolchain's actual persisted database; do not migrate/destructively recreate.
            verify(db)
            db.agentDao().upsert(db.agentDao().get(1L)!!.copy(name="Mutated"))
            val f=ProfilePhotoStore(c).photoFile(ProfileKind.AGENT,1L)
            f.parentFile!!.mkdirs()
            f.writeBytes(byteArrayOf(9))
            val prefs=c.getSharedPreferences(prefsName,Context.MODE_PRIVATE)
            assertTrue(prefs.edit().putString("sentinel","mutated").commit())
            var cleanups=0
            CherryBackupManager(c,db) { cleanups++ }.restore(Uri.fromFile(File(input,"fixture.cherrybackup")),password.toCharArray())
            verify(db)
            assertArrayEquals(photo,f.readBytes())
            assertEquals("original",prefs.getString("sentinel",null))
            assertEquals(1,cleanups)
            // Candidate can write and reopen the existing schema after restore.
            db.agentDao().upsert(db.agentDao().get(1L)!!.copy(name="Written after restore"))
            assertEquals("Written after restore",db.agentDao().get(1L)!!.name)
        } finally { db.close() }
        val reopened=LedgerDatabase.create(c)
        try { assertEquals("Written after restore",reopened.agentDao().get(1L)!!.name) }
        finally { reopened.close(); reset(c) }
    } }
}
