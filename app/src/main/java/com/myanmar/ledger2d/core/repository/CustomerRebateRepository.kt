package com.myanmar.ledger2d.core.repository

import androidx.room.withTransaction
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawSession
import kotlinx.coroutines.NonCancellable
import java.math.BigInteger
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONArray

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

internal data class RebateRecoveryReport(val recovered: Int, val needsReview: Int)

/** Durable export journal. No writes to the original bet or commission engine.
 * A confirmed operation is committed only when all pages have been published,
 * the source is still identical, and the saved payload matches recomputation.
 */
internal class CustomerRebateRepository(private val db: LedgerDatabase) {
    private val dao = db.customerCommissionRebateDao()
    private val journal = db.customerRebateExportOperationDao()
    private val gate = Mutex()
    private val active = mutableSetOf<String>()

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
        require(rateBasisPoints in 0..snapshot.maxRateBasisPoints)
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

    // Length-prefixed JSON arrays keep strings containing punctuation unambiguous.
    private fun fingerprint(snapshot: RebateStatementSnapshot): String {
        val fields = JSONArray()
        fun add(vararg values: Any?) {
            fields.put(JSONArray().apply { values.forEach { put(it ?: JSONObjectNull) } })
        }
        add("v1", snapshot.customerId, snapshot.customerName, snapshot.range.start.toString(),
            snapshot.range.end.toString(), snapshot.session?.name)
        snapshot.records.sortedBy { it.entry.id }.forEach { record ->
            val e = record.entry
            add("entry",e.id,e.customerId,e.agentId,e.drawDate.toString(),e.drawSession.name,
                e.sourceText,e.inputFormat,e.commissionRateBasisPoints,e.commissionAmount,e.payoutRate,e.createdAt,e.updatedAt)
            record.lines.sortedBy { it.id }.forEach { l -> add("line",l.id,l.betEntryId,l.digit,l.amount) }
        }
        snapshot.winners.values.sortedWith(compareBy<WinningNumberEntity>{it.date}.thenBy{it.session.ordinal})
            .forEach { w -> add("winner",w.id,w.date.toString(),w.session.name,w.digit,w.createdAt,w.updatedAt) }
        snapshot.agentNames.toSortedMap().forEach { (id,name) -> add("agent",id,name) }
        snapshot.previous.forEach { row -> add("prior", row.agentId,row.customerId,row.drawDate.toString(),
            row.drawSession.name,row.agentName,row.customerName,row.stake,row.earnedCommission,
            row.rateBasisPoints,row.rebateAmount,row.updatedAt) }
        return MessageDigest.getInstance("SHA-256").digest(fields.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    private val JSONObjectNull get() = org.json.JSONObject.NULL

    private fun rows(snapshot: RebateStatementSnapshot, rate: Int, amount: Long, time: Long): List<CustomerCommissionRebateEntity> {
        val planned = allocations(snapshot,rate,amount)
        val keys = planned.map { it.basis.key }.toSet()
        val result = planned.map { allocation ->
            val basis = allocation.basis; val key = basis.key
            CustomerCommissionRebateEntity(key.agentId,key.customerId,key.date,key.session,
                snapshot.agentNames.getValue(key.agentId),snapshot.customerName,basis.stake,
                basis.earnedCommission,allocation.rateBasisPoints,allocation.amount,time)
        }.toMutableList()
        if (rate == 0) snapshot.previous.filter { old ->
            old.rebateAmount > 0 && RebateDrawKey(old.agentId,old.customerId,old.drawDate,old.drawSession) !in keys
        }.forEach { result += it.copy(rateBasisPoints=0,rebateAmount=0,updatedAt=time) }
        return result
    }

    private fun payload(rows: List<CustomerCommissionRebateEntity>): String = JSONArray().apply {
        rows.sortedWith(compareBy<CustomerCommissionRebateEntity>{it.drawDate}.thenBy{it.drawSession.ordinal}
            .thenBy{it.agentId}.thenBy{it.customerId}).forEach { r ->
            put(JSONArray().apply {
                listOf(r.agentId,r.customerId,r.drawDate.toString(),r.drawSession.name,r.agentName,
                    r.customerName,r.stake,r.earnedCommission,r.rateBasisPoints,r.rebateAmount,r.updatedAt)
                    .forEach { put(it) }
            })
        }
    }.toString()

    internal suspend fun stageExportOperation(snapshot: RebateStatementSnapshot, rate: Int,
        amount: Long, pages: Int, rejectPending:Boolean=false): CustomerRebateExportOperationEntity {
        require(pages > 0)
        val time = maxOf(System.currentTimeMillis(),Math.addExact(snapshot.previous.maxOfOrNull { it.updatedAt } ?: 0L,1L))
        val planned = rows(snapshot,rate,amount,time)
        val id = UUID.randomUUID().toString()
        val base = "Cherry2D_CustomerStatement_${snapshot.range.start}_${snapshot.range.end}_${id.replace("-","")}"
        val operation = CustomerRebateExportOperationEntity(id,snapshot.customerId,snapshot.range.start,snapshot.range.end,
            snapshot.session?.name,rate,amount,pages,base,fingerprint(snapshot),payload(planned),"PREPARED",time,time,null)
        db.withTransaction {
            if(rejectPending)check(journal.pending().none{it.customerId==snapshot.customerId}) {
                "Previous customer JPEG export requires review"
            }
            validateCurrent(snapshot); journal.upsert(operation)
        }
        return operation
    }

    private suspend fun commit(operation: CustomerRebateExportOperationEntity) = withContext(NonCancellable) {
        db.withTransaction {
            val stored = journal.get(operation.operationId) ?: throw RebateSourceChangedException()
            if (stored.status == "COMMITTED") return@withTransaction
            check(stored.status == "PREPARED" && stored == operation)
            val session = stored.sessionName?.let(DrawSession::valueOf)
            val snapshot = readSnapshot(stored.customerId,StatementRange(stored.rangeStart,stored.rangeEnd),session)
            if (fingerprint(snapshot) != stored.sourceFingerprint) throw RebateSourceChangedException()
            val planned = rows(snapshot,stored.rateBasisPoints,stored.renderedAmount,stored.createdAt)
            check(payload(planned) == stored.payloadJson) { "Rebate recovery payload mismatch" }
            dao.upsertAll(planned)
            check(journal.setStatus(stored.operationId,"COMMITTED",System.currentTimeMillis(),null)==1)
        }
    }

    private suspend fun status(id: String, value: String, error: Throwable?) = withContext(NonCancellable) {
        journal.setStatus(id,value,System.currentTimeMillis(),error?.message?.take(500))
    }

    suspend fun exportAndCommit(snapshot: RebateStatementSnapshot, rateBasisPoints: Int,
        renderedAmount: Long, expectedPageCount: Int, export: suspend (String) -> Int): Int {
        return exportAndCommitInternal(snapshot,rateBasisPoints,renderedAmount,expectedPageCount,false,export)
    }

    suspend fun exportAndCommitReviewed(snapshot:RebateStatementSnapshot,rateBasisPoints:Int,
        renderedAmount:Long,expectedPageCount:Int,export:suspend (String)->Int):Int =
        exportAndCommitInternal(snapshot,rateBasisPoints,renderedAmount,expectedPageCount,true,export)

    private suspend fun exportAndCommitInternal(snapshot:RebateStatementSnapshot,rateBasisPoints:Int,
        renderedAmount:Long,expectedPageCount:Int,rejectPending:Boolean,export:suspend (String)->Int):Int {
        val operation = gate.withLock {
            stageExportOperation(snapshot,rateBasisPoints,renderedAmount,expectedPageCount,rejectPending)
                .also { active.add(it.operationId) }
        }
        try {
            val pages = try { export(operation.fileBaseName) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                // Explicitly failed export may never be recovered as a successful one.
                status(operation.operationId,"ABORTED",error)
                throw error
            }
            if (pages != expectedPageCount) {
                val error = IllegalStateException("JPEG page count mismatch")
                status(operation.operationId,"ABORTED",error)
                throw error
            }
            try { commit(operation) }
            catch (error: Exception) {
                // Source mismatch requires a new confirmation; transient IO/DB failure
                // keeps PREPARED so a verified complete export can be retried.
                if (error is RebateSourceChangedException)
                    status(operation.operationId,"NEEDS_REVIEW",error)
                throw RebateCommitAfterExportException(pages,error)
            }
            return pages
        } finally {
            withContext(NonCancellable) { gate.withLock { active.remove(operation.operationId) } }
        }
    }

    /** Explicit cancellation of an orphaned confirmation, without requiring an impossible JPEG.
     * Recheck both the exact revision and absence of the original key atomically.
     */
    suspend fun cancelOrphanRebate(line: NetCommissionLine) = gate.withLock {
        require(line.orphan && line.requiresReconciliation)
        db.withTransaction {
            val old = dao.get(line.agentId,line.customerId,line.date,line.session)
                ?: throw RebateSourceChangedException()
            if (old.updatedAt != line.rebateUpdatedAt || old.rebateAmount != line.savedRebate ||
                old.rateBasisPoints != line.savedRate || old.earnedCommission != line.snapshotGross ||
                old.stake != line.snapshotStake) throw RebateSourceChangedException()
            val existing = db.betDao().rebateStatementEntries(line.customerId,line.date,line.date)
                .any { it.entry.agentId == line.agentId && it.entry.drawSession == line.session }
            if (existing) throw RebateSourceChangedException()
            val time = maxOf(System.currentTimeMillis(), Math.addExact(old.updatedAt,1L))
            dao.upsertAll(listOf(old.copy(rateBasisPoints=0,rebateAmount=0,updatedAt=time)))
        }
    }

    /** Conservative recovery: never delete Gallery files and never infer success
     * from a missing, incomplete, inaccessible or ambiguous page set. */
    suspend fun recoverPending(isComplete: (String,Int)->Boolean): RebateRecoveryReport = gate.withLock {
        var recovered = 0; var review = 0
        for (operation in journal.pending()) {
            if (operation.operationId in active) continue
            if (operation.status == "NEEDS_REVIEW") { review++; continue }
            try {
                if (!isComplete(operation.fileBaseName,operation.expectedPageCount)) {
                    // Preserve the operation so permission/storage availability can be retried.
                    review++; continue
                }
                commit(operation)
                recovered++
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (error is RebateSourceChangedException)
                    status(operation.operationId,"NEEDS_REVIEW",error)
                review++
            }
        }
        RebateRecoveryReport(recovered,review)
    }
}
