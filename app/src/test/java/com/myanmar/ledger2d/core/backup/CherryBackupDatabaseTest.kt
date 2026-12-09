package com.myanmar.ledger2d.core.backup

import android.app.Application
import androidx.room.Room
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Real Room schema + actual foreign keys; verifies no user rows are dropped. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class CherryBackupDatabaseTest {
    @Test fun fullUserTableRestoreReplacesNewerRowsButKeepsOriginalForeignKeys() {
        runBlocking {
        val db=Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val agent=db.agentDao().upsert(AgentEntity(
                name="Before backup",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(
                agentId=agent,name="Before backup",createdAt=1,updatedAt=1))
            val rebate=com.myanmar.ledger2d.core.database.CustomerCommissionRebateEntity(
                agent,customer,java.time.LocalDate.of(2026,12,1),
                com.myanmar.ledger2d.core.model.DrawSession.MORNING,
                "Before backup","Before backup",100000,15000,500,5000,1)
            db.customerCommissionRebateDao().upsertAll(listOf(rebate))
            val operation=com.myanmar.ledger2d.core.database.CustomerRebateExportOperationEntity(
                "backup-operation",customer,rebate.drawDate,rebate.drawDate,"MORNING",
                500,5000,1,"Cherry2D_CustomerStatement_backup","a".repeat(64),"[]",
                "PREPARED",1,1,null)
            db.customerRebateExportOperationDao().upsert(operation)
            val sqlite=db.openHelper.writableDatabase
            val original=ByteArrayOutputStream()
            val written=CherryBackupDatabase.write(sqlite,original)
            assertTrue(written>=2L)
            assertEquals(written,CherryBackupDatabase.inspect(sqlite,
                ByteArrayInputStream(original.toByteArray())))
            db.agentDao().upsert(AgentEntity(
                name="After backup",rate=80,createdAt=2,updatedAt=2))
            db.customerCommissionRebateDao().upsertAll(listOf(rebate.copy(rateBasisPoints=600,rebateAmount=6000,updatedAt=2)))
            sqlite.beginTransaction()
            try {
                CherryBackupDatabase.importInsideTransaction(
                    sqlite,ByteArrayInputStream(original.toByteArray()))
                sqlite.setTransactionSuccessful()
            } finally { sqlite.endTransaction() }
            assertEquals(1L,sqlite.query("SELECT COUNT(*) FROM agents").use {
                it.moveToFirst();it.getLong(0)
            })
            assertEquals(1L,sqlite.query("SELECT COUNT(*) FROM customers").use {
                it.moveToFirst();it.getLong(0)
            })
            assertEquals(customer,sqlite.query("SELECT id FROM customers").use {
                it.moveToFirst();it.getLong(0)
            })
            assertEquals(agent,sqlite.query("SELECT agentId FROM customers").use {
                it.moveToFirst();it.getLong(0)
            })
            assertEquals(rebate,db.customerCommissionRebateDao().get(
                agent,customer,rebate.drawDate,rebate.drawSession))
            assertEquals(operation,db.customerRebateExportOperationDao().get(operation.operationId))
            val damaged=original.toString("UTF-8").replace(
                "\"database_version\":14","\"database_version\":99").toByteArray()
            assertThrows(Exception::class.java) {
                CherryBackupDatabase.inspect(sqlite,ByteArrayInputStream(damaged))
            }
        } finally { db.close() }
        }
    }

    @Test fun recoveredSourceReceiptSurvivesVersion14BackupRestore()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val receipt=com.myanmar.ledger2d.core.database.AuditEventEntity(
                entityType="HISTORY_RESULT_RECOVERY",entityId=20700,action="EVENING",detail="73",createdAt=1)
            db.auditDao().insert(receipt)
            val sqlite=db.openHelper.writableDatabase
            val output=ByteArrayOutputStream()
            CherryBackupDatabase.write(sqlite,output)
            assertTrue(output.toString("UTF-8").contains("\"database_version\":14"))
            sqlite.execSQL("DELETE FROM audit_events")
            assertFalse(db.auditDao().isRecoveredHistoryDigit(20700,"EVENING","73"))
            sqlite.beginTransaction()
            try{
                CherryBackupDatabase.importInsideTransaction(sqlite,ByteArrayInputStream(output.toByteArray()))
                sqlite.setTransactionSuccessful()
            }finally{sqlite.endTransaction()}
            assertTrue(db.auditDao().isRecoveredHistoryDigit(20700,"EVENING","73"))
        }finally{db.close()}
    }

}
