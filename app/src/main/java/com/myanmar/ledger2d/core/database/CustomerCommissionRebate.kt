package com.myanmar.ledger2d.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Query
import androidx.room.Upsert
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.domain.NetCommissionLine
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

private const val NET_COMMISSION_ROWS = """SELECT g.agentId, g.agentName, g.customerId, g.customerName, g.date, g.session,
        g.grossAmount, g.currentStake, g.currentMaxRate,
        r.rebateAmount AS savedRebate, r.earnedCommission AS snapshotGross,
        r.stake AS snapshotStake, r.rateBasisPoints AS savedRate, r.updatedAt AS rebateUpdatedAt
        FROM (SELECT be.agentId AS agentId, a.name AS agentName, be.customerId AS customerId,
            c.name AS customerName, be.drawDate AS date, be.drawSession AS session,
            SUM(be.commissionAmount) AS grossAmount,
            SUM(COALESCE((SELECT SUM(bl.amount) FROM bet_lines bl WHERE bl.betEntryId = be.id), 0)) AS currentStake,
            MIN(be.commissionRateBasisPoints) AS currentMaxRate
            FROM bet_entries be INNER JOIN agents a ON a.id = be.agentId
            INNER JOIN customers c ON c.id = be.customerId
            WHERE be.drawDate <= :through
            GROUP BY be.agentId, a.name, be.customerId, c.name, be.drawDate, be.drawSession) g
        LEFT JOIN customer_commission_rebates r ON r.agentId = g.agentId AND r.customerId = g.customerId
            AND r.drawDate = g.date AND r.drawSession = g.session
        UNION ALL
        SELECT r.agentId, r.agentName, r.customerId, r.customerName, r.drawDate AS date,
            r.drawSession AS session, 0 AS grossAmount, NULL AS currentStake, NULL AS currentMaxRate,
            r.rebateAmount AS savedRebate, r.earnedCommission AS snapshotGross,
            r.stake AS snapshotStake, r.rateBasisPoints AS savedRate, r.updatedAt AS rebateUpdatedAt
        FROM customer_commission_rebates r
        WHERE r.drawDate <= :through AND NOT EXISTS (
            SELECT 1 FROM bet_entries be INNER JOIN agents a ON a.id = be.agentId
            INNER JOIN customers c ON c.id = be.customerId
            WHERE be.agentId = r.agentId AND be.customerId = r.customerId
            AND be.drawDate = r.drawDate AND be.drawSession = r.drawSession)
        ORDER BY date DESC, session DESC, agentName, customerName"""

@Dao
interface CustomerCommissionRebateDao {
    // One SQLite read: no combine() window with mismatched gross and rebate revisions.
    // Aggregate each entry's lines separately, so gross is never multiplied by bet-line count.
    @Query(NET_COMMISSION_ROWS)
    fun observeNetCommissionLedger(through: LocalDate): Flow<List<NetCommissionLine>>

    // Keep the app's union and orphan rules. Only return the requested agent and period.
    @Query("SELECT * FROM (" + NET_COMMISSION_ROWS + ") AS ledger WHERE ledger.agentId = :agentId AND ledger.date >= :start")
    suspend fun agentCommissionRows(agentId: Long, start: LocalDate, through: LocalDate): List<NetCommissionLine>

    @Query("SELECT * FROM customer_commission_rebates WHERE drawDate <= :through ORDER BY drawDate, drawSession, agentId, customerId")
    fun observeThrough(through: LocalDate): Flow<List<CustomerCommissionRebateEntity>>

    @Query("SELECT * FROM customer_commission_rebates WHERE agentId=:agentId AND customerId=:customerId AND drawDate=:date AND drawSession=:session")
    suspend fun get(agentId: Long, customerId: Long, date: LocalDate, session: DrawSession): CustomerCommissionRebateEntity?

    @Query("SELECT * FROM customer_commission_rebates WHERE customerId=:customerId AND drawDate BETWEEN :start AND :end ORDER BY drawDate, drawSession, agentId, customerId")
    suspend fun getCustomerRange(customerId: Long, start: LocalDate, end: LocalDate): List<CustomerCommissionRebateEntity>

    @Upsert
    suspend fun upsertAll(rows: List<CustomerCommissionRebateEntity>)
}
