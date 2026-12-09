package com.myanmar.ledger2d.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Query
import androidx.room.Upsert
import java.time.LocalDate

/** Durable bridge between Gallery JPEG publication and rebate database commit. */
@Entity(
    tableName = "customer_rebate_export_operations",
    indices = [Index("status"), Index(value = ["customerId", "rangeStart"])],
)
data class CustomerRebateExportOperationEntity(
    @androidx.room.PrimaryKey val operationId: String,
    val customerId: Long,
    val rangeStart: LocalDate,
    val rangeEnd: LocalDate,
    val sessionName: String?,
    val rateBasisPoints: Int,
    val renderedAmount: Long,
    val expectedPageCount: Int,
    val fileBaseName: String,
    val sourceFingerprint: String,
    val payloadJson: String,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastError: String?,
) {
    init {
        require(operationId.isNotBlank() && customerId > 0)
        require(rangeEnd >= rangeStart)
        require(rateBasisPoints in 0..10000 && renderedAmount >= 0)
        require(expectedPageCount > 0 && fileBaseName.isNotBlank())
        require(status in setOf("PREPARED", "COMMITTED", "ABORTED", "NEEDS_REVIEW"))
    }
}

@Dao
interface CustomerRebateExportOperationDao {
    @Upsert
    suspend fun upsert(operation: CustomerRebateExportOperationEntity)

    @Query("SELECT * FROM customer_rebate_export_operations WHERE status IN ('PREPARED','NEEDS_REVIEW') ORDER BY createdAt, operationId")
    suspend fun pending(): List<CustomerRebateExportOperationEntity>

    @Query("SELECT * FROM customer_rebate_export_operations WHERE operationId=:operationId")
    suspend fun get(operationId: String): CustomerRebateExportOperationEntity?

    @Query("UPDATE customer_rebate_export_operations SET status=:status, updatedAt=:updatedAt, lastError=:lastError WHERE operationId=:operationId")
    suspend fun setStatus(operationId: String, status: String, updatedAt: Long, lastError: String?): Int
}
