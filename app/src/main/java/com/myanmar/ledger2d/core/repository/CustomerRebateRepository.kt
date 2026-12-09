package com.myanmar.ledger2d.core.repository

import androidx.room.withTransaction
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawSession
import kotlinx.coroutines.NonCancellable
import java.math.BigInteger
import kotlinx.coroutines.withContext

/** Read-only exact source revision; no write occurs merely by opening a preview.
 * Records use historical agent ownership, not the customer's current agent.
 */
internal data class RebateStatementSnapshot(
    val customerId: Long,
    val customerName: String,
    val range: StatementRange,
    val session: DrawSession?,
    val records: List<BetEntryWithLines>,
    val winners: Map<Pair<java.time.LocalDate, DrawSession>, WinningNumberEntity>,
    val agentNames: Map<Long, String>,
    val previous: List<CustomerCommissionRebateEntity>,
) {
    val bases: List<RebateDrawBasis> = records.groupBy {
        RebateDrawKey(it.entry.agentId, it.entry.customerId, it.entry.drawDate, it.entry.drawSession)
    }.map { (key, entries) ->
        RebateDrawBasis(key,
            entries.fold(0L) { total, record ->
                record.lines.fold(total) { sum, line ->
                    require(line.amount >= 0)
                    Math.addExact(sum, line.amount)
                }
            },
            entries.fold(0L) { sum, record -> Math.addExact(sum, record.entry.commissionAmount) },
            entries.minOf { it.entry.commissionRateBasisPoints })
    }
    val maxRateBasisPoints: Int get() = bases.minOfOrNull { basis ->
        if (basis.stake == 0L) 0 else {
            val moneyCap = BigInteger.valueOf(basis.earnedCommission)
                .multiply(BigInteger.valueOf(10000L))
                .divide(BigInteger.valueOf(basis.stake))
            minOf(moneyCap, BigInteger.valueOf(basis.maxRateBasisPoints.toLong())).toInt()
        }
    } ?: 0
    val previousByKey = previous.associateBy { RebateDrawKey(it.agentId,it.customerId,it.drawDate,it.drawSession) }
    // Only actual saved confirmations count as prior rates; missing rows are not 0% choices.
    val priorRates: Set<Int> get() = previous.map { it.rateBasisPoints }.toSet()
    val hasPartiallyConfirmedScope: Boolean get() =
        previous.isNotEmpty() && bases.any { it.key !in previousByKey }
    val hasOrphanRebate: Boolean get() = previous.any { row ->
        row.rebateAmount > 0 && bases.none { it.key == RebateDrawKey(row.agentId,row.customerId,row.drawDate,row.drawSession) }
    }
}

internal class RebateSourceChangedException : IllegalStateException("စာရင်း ပြောင်းလဲထားပါသည်။ အကြိုကြည့်ရန် ပြန်ဖွင့်ပါ။")
internal class RebateCommitAfterExportException(val pages: Int, cause: Exception) :
    IllegalStateException("JPEG သိမ်းပြီးပါပြီ။ ကော်မရှင်မှတ်တမ်း မသိမ်းနိုင်သေးပါ။ ပြန်စစ်ပါ။", cause)

/** Additive transaction boundary. The existing bet, winner and commission
 * repositories are read-only here. The caller must supply the exact rendered
 * rebate total and an all-pages-successful Gallery export.
 *
 * UI activation / durable cross-process export recovery are separate gates.
 */
internal class CustomerRebateRepository(private val db: LedgerDatabase) {
    private val dao = db.customerCommissionRebateDao()

    suspend fun prepare(customerId: Long, range: StatementRange, session: DrawSession?): RebateStatementSnapshot =
        db.withTransaction { readSnapshot(customerId, range, session) }

    private suspend fun readSnapshot(customerId: Long, range: StatementRange, session: DrawSession?): RebateStatementSnapshot {
        require(customerId > 0)
        val customer = db.customerDao().get(customerId) ?: throw RebateSourceChangedException()
        val records = db.betDao().rebateStatementEntries(customerId, range.start, range.end)
            .filter { session == null || it.entry.drawSession == session }
            .map { it.copy(lines = it.lines.sortedBy { line -> line.id }) }
        require(records.isNotEmpty()) { "ရွေးထားသောကာလအတွင်း ထိုးစာရင်းမရှိပါ။" }
        val winners = linkedMapOf<Pair<java.time.LocalDate, DrawSession>, WinningNumberEntity>()
        for (key in records.map { it.entry.drawDate to it.entry.drawSession }.distinct()) {
            val winner = db.winningNumberDao().get(key.first, key.second)
            require(winner != null && winner.digit.matches(Regex("[0-9]{2}"))) { "ပေါက်ဂဏန်း အတည်ပြုရန် လိုအပ်ပါသည်။" }
            winners[key] = winner
        }
        val names = linkedMapOf<Long, String>()
        for (id in records.map { it.entry.agentId }.distinct()) {
            names[id] = db.agentDao().get(id)?.name ?: throw RebateSourceChangedException()
        }
        val previous = dao.getCustomerRange(customerId, range.start, range.end)
            .filter { session == null || it.drawSession == session }
        return RebateStatementSnapshot(customerId, customer.name, range, session, records, winners, names, previous)
    }

    /** No DB writes. Reject over-cap and inconsistent rendered totals rather than
     * silently changing the JPEG amount. Explicit 0 means cancellation.
     */
    fun allocations(snapshot: RebateStatementSnapshot, rateBasisPoints: Int, renderedAmount: Long): List<RebateAllocation> {
        if (rateBasisPoints > 0) {
            require(!snapshot.hasOrphanRebate) {
                "မူလထိုးစာရင်းဖျက်ထားသော ယခင်ကော်မရှင်ရှိသည်။ 0% ဖြင့် အရင်ရှင်းပါ။"
            }
        }
        val allocations = NetCommissionCalculator.allocate(snapshot.bases, rateBasisPoints)
        require(allocations.fold(0L) { sum, allocation -> Math.addExact(sum, allocation.amount) } == renderedAmount) {
            "JPEG နှင့် ကော်မရှင်ပမာဏ မကိုက်ညီပါ။"
        }
        return allocations
    }

    private suspend fun validateCurrent(snapshot: RebateStatementSnapshot) {
        if (readSnapshot(snapshot.customerId,snapshot.range,snapshot.session) != snapshot)
            throw RebateSourceChangedException()
    }

    /** Gallery I/O is outside the Room transaction. Revalidate both before
     * export and inside the atomic write, including prior rebate revisions.
     * A failed export never writes rebate rows; a post-export failure is
     * explicitly distinct from a Gallery failure.
     */
    suspend fun exportAndCommit(
        snapshot: RebateStatementSnapshot,
        rateBasisPoints: Int,
        renderedAmount: Long,
        export: suspend () -> Int,
    ): Int {
        val planned = allocations(snapshot,rateBasisPoints,renderedAmount)
        db.withTransaction { validateCurrent(snapshot) }
        val pages = export()
        require(pages > 0) { "JPEG သိမ်း၍ မရပါ။" }
        try {
            withContext(NonCancellable) {
                db.withTransaction {
                    validateCurrent(snapshot)
                    val now = maxOf(System.currentTimeMillis(), Math.addExact(snapshot.previous.maxOfOrNull { it.updatedAt } ?: 0L,1L))
                    val currentKeys = planned.map { it.basis.key }.toSet()
                    val rows = planned.map { allocation ->
                        val basis = allocation.basis
                        val key = basis.key
                        CustomerCommissionRebateEntity(key.agentId,key.customerId,key.date,key.session,
                            snapshot.agentNames.getValue(key.agentId),snapshot.customerName,basis.stake,
                            basis.earnedCommission,allocation.rateBasisPoints,allocation.amount,now)
                    }.toMutableList()
                    // A positive historical rebate can outlive deleted bet rows. A confirmed
                    // 0% export cancels that orphan without inventing a JPEG statement row.
                    if (rateBasisPoints == 0) {
                        snapshot.previous.filter { old ->
                            old.rebateAmount > 0 && RebateDrawKey(old.agentId,old.customerId,old.drawDate,old.drawSession) !in currentKeys
                        }.forEach { old ->
                            rows += old.copy(rateBasisPoints = 0, rebateAmount = 0, updatedAt = now)
                        }
                    }
                    dao.upsertAll(rows)
                }
            }
        } catch (error: Exception) {
            throw RebateCommitAfterExportException(pages,error)
        }
        return pages
    }
}
