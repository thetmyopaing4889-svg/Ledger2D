package com.myanmar.ledger2d.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Query
import androidx.room.Upsert
import com.myanmar.ledger2d.core.model.DrawSession
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Latest confirmed statement allocation. Historical identity and amount survive
 * removal of underlying entries; no FK cascade/restriction on legacy profiles.
 * Writes will be routed exclusively through the validated statement repository.
 */
@Entity(tableName = "customer_commission_rebates",
    primaryKeys = ["agentId", "customerId", "drawDate", "drawSession"],
    indices = [Index("drawDate")])
data class CustomerCommissionRebateEntity(
    val agentId: Long,
    val customerId: Long,
    val drawDate: LocalDate,
    val drawSession: DrawSession,
    val agentName: String,
    val customerName: String,
    val stake: Long,
    val earnedCommission: Long,
    val rateBasisPoints: Int,
    val rebateAmount: Long,
    val updatedAt: Long,
) {
    init {
        require(agentId > 0 && customerId > 0)
        require(stake >= 0 && earnedCommission >= 0)
        require(rateBasisPoints in 0..10000 && rebateAmount in 0..earnedCommission)
        require(rateBasisPoints != 0 || rebateAmount == 0L)
    }
}

@Dao
interface CustomerCommissionRebateDao {
    @Query("SELECT * FROM customer_commission_rebates WHERE drawDate <= :through ORDER BY drawDate, drawSession, agentId, customerId")
    fun observeThrough(through: LocalDate): Flow<List<CustomerCommissionRebateEntity>>

    @Query("SELECT * FROM customer_commission_rebates WHERE agentId=:agentId AND customerId=:customerId AND drawDate=:date AND drawSession=:session")
    suspend fun get(agentId: Long, customerId: Long, date: LocalDate, session: DrawSession): CustomerCommissionRebateEntity?

    @Query("SELECT * FROM customer_commission_rebates WHERE customerId=:customerId AND drawDate BETWEEN :start AND :end ORDER BY drawDate, drawSession, agentId, customerId")
    suspend fun getCustomerRange(customerId: Long, start: LocalDate, end: LocalDate): List<CustomerCommissionRebateEntity>

    @Upsert
    suspend fun upsertAll(rows: List<CustomerCommissionRebateEntity>)
}
