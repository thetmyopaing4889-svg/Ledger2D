package com.myanmar.ledger2d.core.database

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class RebateMigrationTest {
    @Test fun additiveUpgradeAndLatestUpdateWins()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val name="ledger2d.db"
        context.deleteDatabase(name)
        try {
            val initial=LedgerDatabase.create(context)
            val agent=initial.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val customer=initial.customerDao().upsert(CustomerEntity(agentId=agent,name="C",
                commissionRateBasisPoints=1500,createdAt=1,updatedAt=1))
            initial.close()
            SQLiteDatabase.openDatabase(context.getDatabasePath(name).absolutePath,null,
                SQLiteDatabase.OPEN_READWRITE).use { raw ->
                raw.execSQL("DROP TABLE customer_rebate_export_operations")
                raw.execSQL("DROP TABLE customer_commission_rebates")
                raw.version=12
            }
            val upgraded=LedgerDatabase.create(context)
            try {
                assertEquals(1500,upgraded.customerDao().get(customer)!!.commissionRateBasisPoints)
                assertEquals(80L,upgraded.agentDao().get(agent)!!.rate)
                assertEquals(14,upgraded.openHelper.readableDatabase.version)
                upgraded.openHelper.readableDatabase.query("SELECT COUNT(*) FROM customer_rebate_export_operations").use {
                    assertTrue(it.moveToFirst()); assertEquals(0,it.getInt(0))
                }
                val date=LocalDate.of(2026,12,1)
                val row=CustomerCommissionRebateEntity(agent,customer,date,DrawSession.MORNING,
                    "A","C",100000,15000,500,5000,1)
                val dao=upgraded.customerCommissionRebateDao()
                assertNull(dao.get(agent,customer,date,DrawSession.MORNING))
                dao.upsertAll(listOf(row))
                dao.upsertAll(listOf(row.copy(rateBasisPoints=600,rebateAmount=6000,updatedAt=2)))
                dao.upsertAll(listOf(row.copy(rateBasisPoints=0,rebateAmount=0,updatedAt=3)))
                assertEquals(0L,dao.get(agent,customer,date,DrawSession.MORNING)!!.rebateAmount)
                dao.upsertAll(listOf(row.copy(drawSession=DrawSession.EVENING)))
                assertEquals(5000L,dao.get(agent,customer,date,DrawSession.EVENING)!!.rebateAmount)
                upgraded.openHelper.readableDatabase.query("SELECT COUNT(*) FROM customer_commission_rebates").use {
                    assertTrue(it.moveToFirst());assertEquals(2,it.getInt(0))
                }
            } finally { upgraded.close() }
        } finally { context.deleteDatabase(name) }
    }
}
