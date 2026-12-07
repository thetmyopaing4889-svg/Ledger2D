package com.myanmar.ledger2d.core.repository

import androidx.room.withTransaction

import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.domain.BetParser
import com.myanmar.ledger2d.core.domain.CommissionCalculator
import com.myanmar.ledger2d.core.domain.QuickFormat
import com.myanmar.ledger2d.core.domain.RatedStake
import com.myanmar.ledger2d.core.domain.DrawRatePolicy
import com.myanmar.ledger2d.core.domain.DrawSchedule
import com.myanmar.ledger2d.core.domain.validHistoric2D
import com.myanmar.ledger2d.core.domain.SnapshotPayoutCalculator
import com.myanmar.ledger2d.core.domain.SessionScopedLimitValidator
import com.myanmar.ledger2d.core.model.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter

interface AgentRepository { fun observeAll(): Flow<List<AgentEntity>>; fun observe(id: Long): Flow<AgentEntity?>; suspend fun get(id: Long): AgentEntity?; suspend fun save(value: AgentEntity): Long; suspend fun saveWithRateSchedule(value:AgentEntity,effectiveDate:LocalDate,effectiveSession:DrawSession,forceSessionReprice:Boolean=false):Long; suspend fun rateForDraw(agentId:Long,date:LocalDate,session:DrawSession):Long? }
interface CommissionRepository {
    suspend fun rateForDraw(customerId:Long,date:LocalDate,session:DrawSession):Int?
    suspend fun schedule(customerId:Long,rateBasisPoints:Int,effectiveDate:LocalDate,effectiveSession:DrawSession)
    suspend fun overrideDraw(customerId:Long,date:LocalDate,session:DrawSession,rateBasisPoints:Int)
    suspend fun scheduleForAgent(agentId:Long,rateBasisPoints:Int,effectiveDate:LocalDate,effectiveSession:DrawSession):Int
    suspend fun overrideDrawForAgent(agentId:Long,date:LocalDate,session:DrawSession,rateBasisPoints:Int):Int
}
interface CustomerRepository { fun observeForAgent(agentId: Long): Flow<List<CustomerEntity>>; fun observe(id: Long): Flow<CustomerEntity?>; suspend fun get(id: Long): CustomerEntity?; suspend fun getForAgent(agentId: Long): List<CustomerEntity>; suspend fun save(value: CustomerEntity): Long }
interface BetRepository { fun observeCustomerTotals(customerId: Long, date: LocalDate, session: DrawSession): Flow<List<DigitTotalRow>>; fun observeAgentTotals(agentId: Long, date: LocalDate, session: DrawSession): Flow<List<DigitTotalRow>>; fun observeAgentTotalsWithCommission(agentId: Long, date: LocalDate, session: DrawSession): Flow<List<DigitCommissionRow>>; fun observeEntry(id: Long): Flow<BetEntryWithLines?>; suspend fun getEntry(id: Long): BetEntryWithLines?; fun observeCustomerEntries(customerId: Long): Flow<List<BetEntryWithLines>>; fun observeCustomerEntries(customerId: Long, date: LocalDate, session: DrawSession): Flow<List<BetEntryWithLines>>; fun observeAgentEntries(agentId: Long, date: LocalDate, session: DrawSession): Flow<List<BetEntryWithLines>>; suspend fun getCustomerTotals(customerId: Long, date: LocalDate, session: DrawSession): Map<String, Long>; suspend fun getAgentTotals(agentId: Long, date: LocalDate, session: DrawSession): Map<String, Long>; suspend fun getCustomerCommission(customerId: Long, date: LocalDate, session: DrawSession): Long; suspend fun getCustomerPayout(customerId: Long, date: LocalDate, session: DrawSession, winningDigit: String): Long; suspend fun getCustomerScenarioPayouts(customerId:Long,date:LocalDate,session:DrawSession):Map<String,Long>; suspend fun getAgentCommission(agentId: Long, date: LocalDate, session: DrawSession): Long; suspend fun getAgentPayout(agentId: Long, date: LocalDate, session: DrawSession, winningDigit: String): Long; suspend fun getAgentScenarioPayouts(agentId:Long,date:LocalDate,session:DrawSession):Map<String,Long>; suspend fun confirm(customerId: Long, agentId: Long, date: LocalDate, session: DrawSession, source: String, format: QuickFormat, bets: List<ExpandedBet>, payoutRateOverride:Long?=null, commissionOverride:Int?=null): Long; suspend fun edit(entry: BetEntryEntity, bets: List<ExpandedBet>, format: QuickFormat); suspend fun delete(entry: BetEntryEntity) }
interface WinningNumberRepository { fun observeAll(): Flow<List<WinningNumberEntity>>; fun observe(date: LocalDate, session: DrawSession): Flow<WinningNumberEntity?>; suspend fun get(date: LocalDate, session: DrawSession): WinningNumberEntity?; suspend fun save(date: LocalDate, session: DrawSession, digit: String): Long; suspend fun update(existing: WinningNumberEntity, date: LocalDate, session: DrawSession, digit: String): Long; suspend fun delete(value: WinningNumberEntity); suspend fun syncFromLive(date: LocalDate, session: DrawSession, digit: String): Boolean }
interface HistoryResultRepository {
    fun observeAll(): Flow<List<HistoryResultEntity>>
    fun observe(date: LocalDate): Flow<HistoryResultEntity?>
    suspend fun get(date: LocalDate): HistoryResultEntity?
    suspend fun sync(): HistorySyncSummary
}

interface LiveDailyResultRepository {
    fun observeAll(): Flow<List<LiveDailyResultEntity>>
    fun observe(date: LocalDate): Flow<LiveDailyResultEntity?>
    suspend fun get(date: LocalDate): LiveDailyResultEntity?
    suspend fun apply(patches: List<LiveDailyResultPatch>): Int
}
interface ClosedDayRepository { fun observeAll(): Flow<List<ClosedDayEntity>>; suspend fun isClosed(date: LocalDate): Boolean; suspend fun add(date: LocalDate): Long; suspend fun remove(value: ClosedDayEntity) }
interface ClosedNumberRepository { fun observe(agentId:Long,date:LocalDate,session:DrawSession):Flow<List<ClosedNumberEntity>>; suspend fun getDigits(agentId:Long,date:LocalDate,session:DrawSession):Set<String>; suspend fun add(agentId:Long,date:LocalDate,session:DrawSession,digit:String):Long; suspend fun remove(value:ClosedNumberEntity) }
interface LimitRepository { fun observeAllLimit(customerId:Long,date:LocalDate,session:DrawSession):Flow<AllLimitEntity?>; fun observeSpecial(customerId:Long,date:LocalDate,session:DrawSession):Flow<List<SpecialLimitEntity>>; suspend fun get(customerId:Long,date:LocalDate,session:DrawSession):EffectiveLimits; suspend fun setAll(customerId:Long,date:LocalDate,session:DrawSession,amount:Long?); suspend fun setSpecial(customerId:Long,date:LocalDate,session:DrawSession,digit:String,amount:Long); suspend fun deleteSpecial(value:SpecialLimitEntity) }
interface AgentLimitRepository { fun observeAllLimit(agentId:Long,date:LocalDate,session:DrawSession):Flow<AgentAllLimitEntity?>; fun observeSpecial(agentId:Long,date:LocalDate,session:DrawSession):Flow<List<AgentSpecialLimitEntity>>; suspend fun get(agentId:Long,date:LocalDate,session:DrawSession):EffectiveLimits; suspend fun setAll(agentId:Long,date:LocalDate,session:DrawSession,amount:Long?); suspend fun setSpecial(agentId:Long,date:LocalDate,session:DrawSession,digit:String,amount:Long); suspend fun deleteSpecial(value:AgentSpecialLimitEntity) }
interface AuditRepository { fun observeAll(): Flow<List<AuditEventEntity>>; suspend fun record(type: String, id: Long, action: String, detail: String = ""): Long }

class RoomAgentRepository(private val db:LedgerDatabase):AgentRepository {
    private val dao=db.agentDao()
    private val rates=db.agentRateChangeDao()
    override fun observeAll()=dao.observeAll()
    override fun observe(id:Long)=dao.observe(id)
    override suspend fun get(id:Long)=dao.get(id)
    override suspend fun rateForDraw(agentId:Long,date:LocalDate,session:DrawSession):Long? =
        rates.rateForDraw(agentId,DrawRatePolicy.key(date,session)) ?: dao.get(agentId)?.rate
    override suspend fun save(value:AgentEntity)=dao.upsert(value)
    override suspend fun saveWithRateSchedule(value:AgentEntity,effectiveDate:LocalDate,effectiveSession:DrawSession,forceSessionReprice:Boolean):Long = db.withTransaction {
        val previous=if(value.id>0L)dao.get(value.id) else null
        if(previous==null || (previous.rate==value.rate && !forceSessionReprice)) {
            dao.upsert(value)
        } else {
            require(value.rate>0 && DrawSchedule.isWeekday(effectiveDate))
            val now=System.currentTimeMillis()
            val targetKey=DrawRatePolicy.key(effectiveDate,effectiveSession)
            val active=DrawRatePolicy.currentSession(java.time.LocalDateTime.now())
            val isHistorical=targetKey<DrawRatePolicy.key(active.date,active.session)
            val selectedDrawOnly=forceSessionReprice || isHistorical
            // An explicit historical correction must not leak into later draws.
            val following=DrawRatePolicy.following(effectiveDate,effectiveSession)
            val followingKey=DrawRatePolicy.key(following.date,following.session)
            val oldFollowingRate=if(selectedDrawOnly) rates.rateForDraw(previous.id,followingKey)?:previous.rate else null
            if(rates.rateForDraw(previous.id,Long.MAX_VALUE)==null)
                rates.upsert(AgentRateChangeEntity(agentId=previous.id,effectiveDrawKey=Long.MIN_VALUE,rate=previous.rate,createdAt=now))
            val existing=rates.get(previous.id,targetKey)
            rates.upsert(AgentRateChangeEntity(id=existing?.id?:0,agentId=previous.id,
                effectiveDrawKey=targetKey,rate=value.rate,createdAt=existing?.createdAt?:now))
            if(selectedDrawOnly && rates.get(previous.id,followingKey)==null) {
                rates.upsert(AgentRateChangeEntity(agentId=previous.id,effectiveDrawKey=followingKey,
                    rate=oldFollowingRate!!,createdAt=now))
            }
            // Reprice previously accepted advance bets from this session onward.
            // Existing later scheduled rate changes still take precedence.
            // A historical correction is strictly one session; do not touch successors.
            db.betDao().getEntriesForAgentFromDate(previous.id,effectiveDate).forEach { record ->
                val drawKey=DrawRatePolicy.key(record.entry.drawDate,record.entry.drawSession)
                if(drawKey>=targetKey && (!selectedDrawOnly || drawKey==targetKey)) {
                    val effective=if(selectedDrawOnly) value.rate else (rates.rateForDraw(previous.id,drawKey) ?: previous.rate)
                    if(record.entry.payoutRate!=effective)
                        db.betDao().updateEntry(record.entry.copy(payoutRate=effective,updatedAt=now))
                }
            }
            dao.upsert(if(selectedDrawOnly)value.copy(rate=previous.rate) else value)
        }
    }
}
class RoomCustomerRepository(private val dao: CustomerDao): CustomerRepository { override fun observeForAgent(agentId:Long)=dao.observeForAgent(agentId); override fun observe(id:Long)=dao.observe(id); override suspend fun get(id:Long)=dao.get(id); override suspend fun getForAgent(agentId:Long)=dao.getForAgent(agentId); override suspend fun save(value:CustomerEntity)=dao.upsert(value) }
class RoomCommissionRepository(private val db:LedgerDatabase):CommissionRepository {
    private val rules=db.customerCommissionRuleDao()
    private val customers=db.customerDao()
    private val bets=db.betDao()

    override suspend fun rateForDraw(customerId:Long,date:LocalDate,session:DrawSession):Int? {
        val customer=customers.get(customerId) ?: return null
        val key=DrawRatePolicy.key(date,session)
        return rules.drawOverride(customerId,key)
            ?: rules.forwardRate(customerId,key)
            ?: customer.commissionRateBasisPoints
    }


    // The same inner operations service both one-customer and agent-wide changes.
    // A single outer Room transaction makes a bulk change all-or-nothing.
    override suspend fun schedule(customerId:Long,rateBasisPoints:Int,effectiveDate:LocalDate,effectiveSession:DrawSession) =
        db.withTransaction { scheduleCustomer(customerId,rateBasisPoints,effectiveDate,effectiveSession) }

    override suspend fun overrideDraw(customerId:Long,date:LocalDate,session:DrawSession,rateBasisPoints:Int) =
        db.withTransaction { overrideCustomerDraw(customerId,date,session,rateBasisPoints) }

    override suspend fun scheduleForAgent(
        agentId:Long,rateBasisPoints:Int,effectiveDate:LocalDate,effectiveSession:DrawSession
    ):Int = db.withTransaction {
        require(db.agentDao().get(agentId)!=null) { "Agent not found" }
        val members=customers.getForAgent(agentId)
        require(members.isNotEmpty()) { "ဒီ Agent မှာ Customer မရှိသေးပါ" }
        members.forEach { scheduleCustomer(it.id,rateBasisPoints,effectiveDate,effectiveSession) }
        members.size
    }

    override suspend fun overrideDrawForAgent(
        agentId:Long,date:LocalDate,session:DrawSession,rateBasisPoints:Int
    ):Int = db.withTransaction {
        require(db.agentDao().get(agentId)!=null) { "Agent not found" }
        val members=customers.getForAgent(agentId)
        require(members.isNotEmpty()) { "ဒီ Agent မှာ Customer မရှိသေးပါ" }
        members.forEach { overrideCustomerDraw(it.id,date,session,rateBasisPoints) }
        members.size
    }

    private suspend fun scheduleCustomer(
        customerId:Long,rateBasisPoints:Int,effectiveDate:LocalDate,effectiveSession:DrawSession
    ) {
        require(rateBasisPoints in 0..10_000)
        require(DrawSchedule.isWeekday(effectiveDate))
        val next=DrawRatePolicy.currentSession(java.time.LocalDateTime.now())
        val key=DrawRatePolicy.key(effectiveDate,effectiveSession)
        require(key>=DrawRatePolicy.key(next.date,next.session)) { "ကော်မရှင်အသစ် စတင်မည့် Session ကို ပြန်စစ်ပါ" }
        val old=customers.get(customerId) ?: error("Customer not found")
        val now=System.currentTimeMillis()
        if(rules.forwardRate(customerId,Long.MAX_VALUE)==null)
            rules.upsert(CustomerCommissionRuleEntity(customerId=customerId,ruleType="FORWARD",
                drawKey=Long.MIN_VALUE,rateBasisPoints=old.commissionRateBasisPoints,createdAt=now))
        val existing=rules.get(customerId,"FORWARD",key)
        rules.upsert(CustomerCommissionRuleEntity(id=existing?.id?:0,customerId=customerId,
            ruleType="FORWARD",drawKey=key,rateBasisPoints=rateBasisPoints,
            createdAt=existing?.createdAt?:now))
        // Preserve the existing single-customer semantics at the start draw.
        rules.get(customerId,"DRAW",key)?.let { rules.upsert(it.copy(rateBasisPoints=rateBasisPoints)) }
        bets.getEntriesForCustomerFromDate(customerId,effectiveDate).forEach { record ->
            val drawKey=DrawRatePolicy.key(record.entry.drawDate,record.entry.drawSession)
            if(drawKey>=key) {
                val effective=rules.drawOverride(customerId,drawKey)
                    ?:rules.forwardRate(customerId,drawKey)
                    ?:old.commissionRateBasisPoints
                if(record.entry.commissionRateBasisPoints!=effective) {
                    val amount=record.lines.fold(0L) { sum,line->Math.addExact(sum,line.amount) }
                    bets.updateEntry(record.entry.copy(commissionRateBasisPoints=effective,
                        commissionAmount=CommissionCalculator().calculate(amount,effective),updatedAt=now))
                }
            }
        }
        customers.upsert(old.copy(commissionRateBasisPoints=rateBasisPoints,updatedAt=now))
    }

    private suspend fun overrideCustomerDraw(
        customerId:Long,date:LocalDate,session:DrawSession,rateBasisPoints:Int
    ) {
        require(rateBasisPoints in 0..10_000)
        require(DrawSchedule.isWeekday(date))
        val customer=customers.get(customerId) ?: error("Customer not found")
        val key=DrawRatePolicy.key(date,session)
        val now=System.currentTimeMillis()
        val existing=rules.get(customerId,"DRAW",key)
        rules.upsert(CustomerCommissionRuleEntity(id=existing?.id?:0,customerId=customerId,
            ruleType="DRAW",drawKey=key,rateBasisPoints=rateBasisPoints,
            createdAt=existing?.createdAt?:now))
        val entries=bets.getEntriesForCustomerDraw(customerId,date,session)
        entries.forEach { record->
            val amount=record.lines.fold(0L){total,line->Math.addExact(total,line.amount)}
            bets.updateEntry(record.entry.copy(
                commissionRateBasisPoints=rateBasisPoints,
                commissionAmount=CommissionCalculator().calculate(amount,rateBasisPoints),
                updatedAt=now
            ))
        }
    }

}
class RoomBetRepository(private val db: LedgerDatabase): BetRepository {
    private val dao=db.betDao()
    override fun observeCustomerTotals(customerId:Long,date:LocalDate,session:DrawSession)=dao.observeCustomerTotals(customerId,date,session)
    override fun observeAgentTotals(agentId:Long,date:LocalDate,session:DrawSession)=dao.observeAgentTotals(agentId,date,session)
    override fun observeAgentTotalsWithCommission(agentId:Long,date:LocalDate,session:DrawSession)=dao.observeAgentEntries(agentId,date,session).map { entries ->
        val totals = mutableMapOf<String, Long>()
        val commissions = mutableMapOf<String, Long>()
        entries.forEach { entry ->
            val ordered = entry.lines.sortedBy { it.digit }
            val total = ordered.sumOf { it.amount }
            if (total > 0) {
                fun proportional(line: BetLineEntity) = Math.multiplyExact(entry.entry.commissionAmount, line.amount) / total
                val allocated = ordered.dropLast(1).sumOf(::proportional)
                ordered.forEach { line -> totals[line.digit] = Math.addExact(totals[line.digit] ?: 0L, line.amount) }
                ordered.forEachIndexed { index, line ->
                    val commission = if (index == ordered.lastIndex) Math.subtractExact(entry.entry.commissionAmount, allocated) else proportional(line)
                    commissions[line.digit] = Math.addExact(commissions[line.digit] ?: 0L, commission)
                }
            }
        }
        totals.keys.sorted().map { digit -> DigitCommissionRow(digit, totals.getValue(digit), commissions[digit] ?: 0L) }
    }
    override fun observeEntry(id:Long)=dao.observeEntry(id)
    override suspend fun getEntry(id:Long)=dao.getEntry(id)
    override fun observeCustomerEntries(customerId:Long)=dao.observeCustomerEntries(customerId)
    override fun observeCustomerEntries(customerId:Long,date:LocalDate,session:DrawSession)=dao.observeCustomerEntries(customerId,date,session)
    override fun observeAgentEntries(agentId:Long,date:LocalDate,session:DrawSession)=dao.observeAgentEntries(agentId,date,session)
    override suspend fun getCustomerTotals(customerId:Long,date:LocalDate,session:DrawSession)=dao.getCustomerTotals(customerId,date,session).associate { it.digit to it.amount }
    override suspend fun getAgentTotals(agentId:Long,date:LocalDate,session:DrawSession)=dao.getAgentTotals(agentId,date,session).associate { it.digit to it.amount }
    override suspend fun getCustomerCommission(customerId:Long,date:LocalDate,session:DrawSession)=dao.getCustomerCommission(customerId,date,session)
    override suspend fun getCustomerPayout(customerId:Long,date:LocalDate,session:DrawSession,winningDigit:String):Long =
        SnapshotPayoutCalculator().calculate(dao.getCustomerPayoutComponents(customerId,date,session,winningDigit).map { RatedStake(it.amount,it.payoutRate) })
    override suspend fun getAgentCommission(agentId:Long,date:LocalDate,session:DrawSession)=dao.getAgentCommission(agentId,date,session)
    override suspend fun getAgentPayout(agentId:Long,date:LocalDate,session:DrawSession,winningDigit:String):Long =
        SnapshotPayoutCalculator().calculate(dao.getAgentPayoutComponents(agentId,date,session,winningDigit).map { RatedStake(it.amount,it.payoutRate) })
    private fun scenarioPayouts(rows:List<RatedDigitStake>):Map<String,Long> {
        val map=mutableMapOf<String,Long>()
        rows.forEach{ row->map[row.digit]=Math.addExact(map[row.digit]?:0L,Math.multiplyExact(row.amount,row.payoutRate)) }
        return map
    }
    override suspend fun getCustomerScenarioPayouts(customerId:Long,date:LocalDate,session:DrawSession)=scenarioPayouts(dao.getCustomerRatedDigits(customerId,date,session))
    override suspend fun getAgentScenarioPayouts(agentId:Long,date:LocalDate,session:DrawSession)=scenarioPayouts(dao.getAgentRatedDigits(agentId,date,session))
    /** The UI preview is advisory; recheck limits and closures atomically with the write. */
    private suspend fun validateWithinDraw(
        agentId:Long,customerId:Long,date:LocalDate,session:DrawSession,
        bets:List<ExpandedBet>,existing:BetEntryWithLines?=null
    ){
        val aTotals=dao.getAgentTotals(agentId,date,session).associate{it.digit to it.amount}.toMutableMap()
        val cTotals=dao.getCustomerTotals(customerId,date,session).associate{it.digit to it.amount}.toMutableMap()
        val sameDraw=existing?.entry?.drawDate==date&&existing.entry.drawSession==session
        if(sameDraw) existing!!.lines.forEach{line->
            aTotals[line.digit]=Math.subtractExact(aTotals[line.digit]?:0L,line.amount)
            cTotals[line.digit]=Math.subtractExact(cTotals[line.digit]?:0L,line.amount)
        }
        val a=db.agentLimitDao()
        val c=db.limitDao()
        val al=com.myanmar.ledger2d.core.model.EffectiveLimits(
            a.getAllLimit(agentId,date,session)?.amount,
            a.getSpecialLimits(agentId,date,session).associate{it.digit to it.amount})
        val cl=com.myanmar.ledger2d.core.model.EffectiveLimits(
            c.getAllLimit(customerId,date,session)?.amount,
            c.getSpecialLimits(customerId,date,session).associate{it.digit to it.amount})
        val closed=db.closedNumberDao().getDigits(agentId,date,session).toSet()
        val old=if(sameDraw)existing!!.lines.associate{it.digit to it.amount}else null
        require(SessionScopedLimitValidator().validate(bets,aTotals,cTotals,al,cl,closed,old).canConfirm){
            "ဒီ Session အတွက် ပိတ်ဂဏန်း/Limit ကန့်သတ်ချက် မကိုက်ညီပါ"
        }
    }
    private fun validateLines(bets:List<ExpandedBet>) { require(bets.isNotEmpty()); require(bets.all { com.myanmar.ledger2d.core.domain.BetParser.validDigit(it.digit) && it.amount > 0 }); require(bets.map { it.digit }.distinct().size == bets.size) }
    private fun total(bets:List<ExpandedBet>) = bets.fold(0L) { sum, bet -> Math.addExact(sum, bet.amount) }
    override suspend fun confirm(customerId:Long,agentId:Long,date:LocalDate,session:DrawSession,source:String,format:QuickFormat,bets:List<ExpandedBet>,payoutRateOverride:Long?,commissionOverride:Int?):Long = db.withTransaction {
        validateLines(bets)
        require(source.isNotBlank())
        val customer=db.customerDao().get(customerId) ?: error("Customer not found")
        require(customer.agentId==agentId)
        val agent=db.agentDao().get(agentId) ?: error("Agent not found")
        val key=DrawRatePolicy.key(date,session)
        // Entry-level overrides would allow a backdated entry to break the
        // single-rate-per-session rule. The selected draw owns both rates.
        val entryRate=db.agentRateChangeDao().rateForDraw(agentId,key) ?: agent.rate
        val bp=db.customerCommissionRuleDao().drawOverride(customerId,key)
            ?:db.customerCommissionRuleDao().forwardRate(customerId,key)
            ?:customer.commissionRateBasisPoints
        require(entryRate>0 && bp in 0..10000)
        validateWithinDraw(agentId,customerId,date,session,bets)
        val now=System.currentTimeMillis()
        val amount=total(bets)
        val id=dao.insertEntry(BetEntryEntity(customerId=customerId,agentId=agentId,
            drawDate=date,drawSession=session,sourceText=source,inputFormat=format.name,
            commissionRateBasisPoints=bp,commissionAmount=CommissionCalculator().calculate(amount,bp),
            payoutRate=entryRate,createdAt=now,updatedAt=now))
        dao.insertLines(bets.map { BetLineEntity(betEntryId=id,digit=it.digit,amount=it.amount) })
        id
    }
    override suspend fun edit(entry:BetEntryEntity,bets:List<ExpandedBet>,format:QuickFormat) = db.withTransaction {
        validateLines(bets)
        require(entry.sourceText.isNotBlank())
        val original=dao.getEntry(entry.id) ?: error("Bet entry not found")
        val old=original.entry
        require(old.updatedAt==entry.updatedAt) { "စာရင်းကို တခြားနေရာမှ ပြင်ထားပြီးဖြစ်လို့ ပြန်ဖွင့်ပါ" }
        require(old.agentId==entry.agentId && old.customerId==entry.customerId) { "မူလဒိုင်/ထိုးသား မပြောင်းရပါ" }
        val sameDraw=old.drawDate==entry.drawDate && old.drawSession==entry.drawSession
        // Post-result corrections within the same draw are allowed. Moving a
        // completed draw to another date/session remains forbidden.
        require(sameDraw || (db.winningNumberDao().get(old.drawDate,old.drawSession)==null &&
            db.winningNumberDao().get(entry.drawDate,entry.drawSession)==null))
        validateWithinDraw(old.agentId,old.customerId,entry.drawDate,entry.drawSession,bets,original.takeIf{sameDraw})
        val amount=total(bets)
        // Moving an entry to another draw must adopt that draw's uniform rates.
        val targetKey=DrawRatePolicy.key(entry.drawDate,entry.drawSession)
        val targetRate=if(sameDraw)old.payoutRate else
            (db.agentRateChangeDao().rateForDraw(old.agentId,targetKey)?:db.agentDao().get(old.agentId)?.rate
                ?:error("Agent not found"))
        val targetCommission=if(sameDraw)old.commissionRateBasisPoints else
            (db.customerCommissionRuleDao().drawOverride(old.customerId,targetKey)
                ?:db.customerCommissionRuleDao().forwardRate(old.customerId,targetKey)
                ?:db.customerDao().get(old.customerId)?.commissionRateBasisPoints
                ?:error("Customer not found"))
        dao.updateEntry(old.copy(drawDate=entry.drawDate,drawSession=entry.drawSession,
            sourceText=entry.sourceText,inputFormat=format.name,
            commissionRateBasisPoints=targetCommission,
            payoutRate=targetRate,
            commissionAmount=CommissionCalculator().calculate(amount,targetCommission),
            updatedAt=System.currentTimeMillis()))
        dao.deleteLines(entry.id)
        dao.insertLines(bets.map { BetLineEntity(betEntryId=entry.id,digit=it.digit,amount=it.amount) })
        // Reopening a confirmed draw must not leave a stale settlement snapshot.
        Unit
    }
    override suspend fun delete(entry:BetEntryEntity) = db.withTransaction {
        val current=dao.getEntry(entry.id)?.entry ?: error("Bet entry not found")
        require(current.updatedAt==entry.updatedAt) { "စာရင်းကို တခြားနေရာမှ ပြင်ထားပြီးဖြစ်လို့ ပြန်ဖွင့်ပါ" }
        dao.deleteEntry(current)
        Unit
    }
}
class RoomWinningNumberRepository(private val db: LedgerDatabase) : WinningNumberRepository {
    private val dao = db.winningNumberDao()
    private val manualLocks = db.manualWinnerLockDao()

    override fun observeAll() = dao.observeAll()
    override fun observe(date: LocalDate, session: DrawSession) = dao.observe(date, session)
    override suspend fun get(date: LocalDate, session: DrawSession) = dao.get(date, session)

    /** Manual Save and the persistent override marker are committed together. */
    override suspend fun save(date: LocalDate, session: DrawSession, digit: String): Long =
        db.withTransaction {
            require(BetParser.validDigit(digit))
            require(com.myanmar.ledger2d.core.domain.DrawSchedule.isWeekday(date))
            val old = dao.get(date, session)
            // A stale UI can race with Auto Save. It may take ownership of an
            // auto-owned row even when bets exist, but never silently replace
            // a row already marked as manual.
            require(old == null || manualLocks.get(date, session) == null) {
                "ဒီ draw အတွက် ရလဒ်ရှိပြီးသားပါ"
            }
            val now = System.currentTimeMillis()
            val id = dao.upsert(
                WinningNumberEntity(
                    id = old?.id ?: 0,
                    date = date,
                    session = session,
                    digit = digit,
                    createdAt = old?.createdAt ?: now,
                    updatedAt = now,
                ),
            )
            markManual(date, session, now)
            id
        }

    /** Same-draw digit edits remain allowed even if bet entries already exist. */
    override suspend fun update(
        existing: WinningNumberEntity,
        date: LocalDate,
        session: DrawSession,
        digit: String,
    ): Long = db.withTransaction {
        require(BetParser.validDigit(digit))
        require(com.myanmar.ledger2d.core.domain.DrawSchedule.isWeekday(date))

        val sameDraw = existing.date == date && existing.session == session
        if (!sameDraw) {
            // Preserve the existing protections for moving a result between draws.
            require(db.betDao().countEntries(existing.date, existing.session) == 0)
            require(db.betDao().countEntries(date, session) == 0)
        }

        val now = System.currentTimeMillis()
        dao.delete(existing)
        val id = dao.upsert(
            WinningNumberEntity(
                id = existing.id,
                date = date,
                session = session,
                digit = digit,
                createdAt = existing.createdAt,
                updatedAt = now,
            ),
        )
        // Lock both identities if a result was moved, so Auto Save cannot
        // recreate the old row or take over the destination.
        markManual(existing.date, existing.session, now)
        markManual(date, session, now)
        id
    }

    /** Deleting a result leaves a manual tombstone so Room cannot restore it. */
    override suspend fun delete(value: WinningNumberEntity) = db.withTransaction {
        require(db.betDao().countEntries(value.date, value.session) == 0)
        dao.delete(value)
        markManual(value.date, value.session, System.currentTimeMillis())
    }

    /** Atomic Live sync: only an unlocked draw can be inserted or updated. */
    override suspend fun syncFromLive(
        date: LocalDate,
        session: DrawSession,
        digit: String,
    ): Boolean = db.withTransaction {
        if (!BetParser.validDigit(digit) ||
            !com.myanmar.ledger2d.core.domain.DrawSchedule.isWeekday(date)
        ) {
            return@withTransaction false
        }
        if (manualLocks.get(date, session) != null) return@withTransaction false

        val old = dao.get(date, session)
        if (old?.digit == digit) return@withTransaction false

        val now = System.currentTimeMillis()
        dao.upsert(
            WinningNumberEntity(
                id = old?.id ?: 0,
                date = date,
                session = session,
                digit = digit,
                createdAt = old?.createdAt ?: now,
                updatedAt = now,
            ),
        )
        true
    }

    private suspend fun markManual(date: LocalDate, session: DrawSession, now: Long) {
        val old = manualLocks.get(date, session)
        manualLocks.upsert(
            ManualWinnerLockEntity(
                id = old?.id ?: 0,
                date = date,
                session = session,
                createdAt = old?.createdAt ?: now,
                updatedAt = now,
            ),
        )
    }
}
class RoomLiveDailyResultRepository(private val db: LedgerDatabase): LiveDailyResultRepository {
    private val dao = db.liveDailyResultDao()

    override fun observeAll() = dao.observeAll()
    override fun observe(date: LocalDate) = dao.observe(date)
    override suspend fun get(date: LocalDate) = dao.get(date)

    override suspend fun apply(patches: List<LiveDailyResultPatch>): Int =
        db.withTransaction {
            var changed = 0
            patches.forEach { patch ->
                val old = dao.get(patch.date)
                val merged = LiveDailyResultMerger.merge(
                    old = old,
                    patch = patch,
                    updatedAt = System.currentTimeMillis(),
                )
                if (merged != old) {
                    dao.upsert(merged)
                    changed++
                }
            }
            changed
        }
}

internal object LiveDailyResultMerger {
    fun merge(
        old: LiveDailyResultEntity?,
        patch: LiveDailyResultPatch,
        updatedAt: Long,
    ): LiveDailyResultEntity {
        val current = old ?: LiveDailyResultEntity(
            date = patch.date,
            modern930 = null,
            internet930 = null,
            modern200 = null,
            internet200 = null,
            morning2d = null,
            morningSet = null,
            morningValue = null,
            evening2d = null,
            eveningSet = null,
            eveningValue = null,
            reference930SourceAt = null,
            reference200SourceAt = null,
            morningSourceAt = null,
            eveningSourceAt = null,
            updatedAt = updatedAt,
        )

        var modern930 = current.modern930
        var internet930 = current.internet930
        var modern200 = current.modern200
        var internet200 = current.internet200
        var morning2d = current.morning2d
        var morningSet = current.morningSet
        var morningValue = current.morningValue
        var evening2d = current.evening2d
        var eveningSet = current.eveningSet
        var eveningValue = current.eveningValue
        var reference930SourceAt = current.reference930SourceAt
        var reference200SourceAt = current.reference200SourceAt
        var morningSourceAt = current.morningSourceAt
        var eveningSourceAt = current.eveningSourceAt

        if ((patch.modern930 != null || patch.internet930 != null) &&
            (reference930SourceAt == null || patch.reference930SourceAt == null || patch.reference930SourceAt >= reference930SourceAt)
        ) {
            patch.modern930?.let { modern930 = it }
            patch.internet930?.let { internet930 = it }
            patch.reference930SourceAt?.let { reference930SourceAt = maxOf(reference930SourceAt ?: Long.MIN_VALUE, it) }
        }

        if ((patch.modern200 != null || patch.internet200 != null) &&
            (reference200SourceAt == null || patch.reference200SourceAt == null || patch.reference200SourceAt >= reference200SourceAt)
        ) {
            patch.modern200?.let { modern200 = it }
            patch.internet200?.let { internet200 = it }
            patch.reference200SourceAt?.let { reference200SourceAt = maxOf(reference200SourceAt ?: Long.MIN_VALUE, it) }
        }

        if ((patch.morning2d != null || patch.morningSet != null || patch.morningValue != null) &&
            (morningSourceAt == null || patch.morningSourceAt == null || patch.morningSourceAt >= morningSourceAt)
        ) {
            patch.morning2d?.let { morning2d = it }
            patch.morningSet?.let { morningSet = it }
            patch.morningValue?.let { morningValue = it }
            patch.morningSourceAt?.let { morningSourceAt = maxOf(morningSourceAt ?: Long.MIN_VALUE, it) }
        }

        if ((patch.evening2d != null || patch.eveningSet != null || patch.eveningValue != null) &&
            (eveningSourceAt == null || patch.eveningSourceAt == null || patch.eveningSourceAt >= eveningSourceAt)
        ) {
            patch.evening2d?.let { evening2d = it }
            patch.eveningSet?.let { eveningSet = it }
            patch.eveningValue?.let { eveningValue = it }
            patch.eveningSourceAt?.let { eveningSourceAt = maxOf(eveningSourceAt ?: Long.MIN_VALUE, it) }
        }

        val candidate = current.copy(
            modern930 = modern930,
            internet930 = internet930,
            modern200 = modern200,
            internet200 = internet200,
            morning2d = morning2d,
            morningSet = morningSet,
            morningValue = morningValue,
            evening2d = evening2d,
            eveningSet = eveningSet,
            eveningValue = eveningValue,
            reference930SourceAt = reference930SourceAt,
            reference200SourceAt = reference200SourceAt,
            morningSourceAt = morningSourceAt,
            eveningSourceAt = eveningSourceAt,
            updatedAt = updatedAt,
        )

        return if (candidate.copy(updatedAt = current.updatedAt) == current) {
            current
        } else {
            candidate
        }
    }
}

class RoomHistoryResultRepository(private val db: LedgerDatabase): HistoryResultRepository {
    private val dao = db.historyResultDao()

    override fun observeAll() = dao.observeAll()
    override fun observe(date: LocalDate) = dao.observe(date)
    override suspend fun get(date: LocalDate) = dao.get(date)

    override suspend fun sync(): HistorySyncSummary {
        val today = LocalDate.now()
        val start = LocalDate.of(today.year - 3, 1, 1)
        val end = today.minusDays(1)
        if (end.isBefore(start)) return HistorySyncSummary(start, end, 0)

        // History Result has one source of truth: the public 2D_history dataset.
        // WinningNumber/Bet/Settlement data are deliberately not touched here.
        val rows = HistorySync.fetch2DHistory(start, end)
        if (rows.isEmpty()) error("2D History source မှ data မရပါ")

        var updated = 0
        rows.forEach { row -> updated += upsertIfChanged(row) }

        // Do not delete existing history before this rolling download window.
        // Long-term historical analysis must preserve previously synced records.

        return HistorySyncSummary(start, end, updated)
    }

    private suspend fun upsertIfChanged(incoming: HistoryResultEntity): Int {
        val old = dao.get(incoming.date)
        if (old == incoming) return 0
        dao.upsert(
            if (old == null) incoming
            else incoming.copy(id = old.id)
        )
        return 1
    }
}

object HistorySync {
    private const val HISTORY_URL =
        "https://raw.githubusercontent.com/2d3dthailand/2d3dthailand/main/2D_history"

    private val sourceDateFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")

    suspend fun fetch2DHistory(
        start: LocalDate,
        end: LocalDate
    ): List<HistoryResultEntity> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val body = httpGet(HISTORY_URL)
            parse2DHistory(body, start, end)
        }

    /** Recovery needs original duplicate evidence, not the legacy display tie-break. */
    internal suspend fun fetchRecoveryRows(start: LocalDate, end: LocalDate): List<HistoryResultEntity> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            parseRecoveryRows(httpGet(HISTORY_URL), start, end)
        }

    internal fun parseRecoveryRows(
        body: String,
        start: LocalDate,
        end: LocalDate
    ): List<HistoryResultEntity> {
        val data = org.json.JSONArray(body)
        val out = ArrayList<HistoryResultEntity>(data.length())

        for (i in 0 until data.length()) {
            val o = data.getJSONObject(i)
            val date = LocalDate.parse(
                o.getString("date"),
                sourceDateFormatter
            )

            if (date.isBefore(start) || date.isAfter(end)) continue

            out += HistoryResultEntity(
                date = date,
                morning2d = o.optString("result_1200", "-"),
                morningSet = o.optString("set_1200", "-"),
                morningValue = o.optString("val_1200", "-"),
                evening2d = o.optString("result_430", "-"),
                eveningSet = o.optString("set_430", "-"),
                eveningValue = o.optString("val_430", "-"),
                modern930 = o.optString("modern_930", "-"),
                internet930 = o.optString("internet_930", "-"),
                modern200 = o.optString("modern_200", "-"),
                internet200 = o.optString("internet_200", "-")
            )
        }

        return out
    }

    internal fun parse2DHistory(body: String, start: LocalDate, end: LocalDate): List<HistoryResultEntity> {
        val out = parseRecoveryRows(body, start, end)
        // The public feed sometimes supplies contradictory rows for one day
        // (e.g. 2025-06-10 has both off/off and genuine 55/60). Keep the
        // most complete verified 2D record, not whichever row appears first.
        // Equal-completeness ties remain first-in-source for stable behavior.
        // Do not merge AM/PM from conflicting rows into an invented record.
        return out.groupBy { it.date }
            .values.map { duplicates ->
                duplicates.maxByOrNull { row ->
                    (if (validHistoric2D(row.morning2d)) 1 else 0) +
                        (if (validHistoric2D(row.evening2d)) 1 else 0)
                }!!
            }.sortedByDescending { it.date }
    }

    private fun httpGet(url: String): String {
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/json")
        return try {
            if (connection.responseCode !in 200..299) {
                error("HTTP " + connection.responseCode)
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

class RoomClosedDayRepository(private val dao:ClosedDayDao):ClosedDayRepository { override fun observeAll()=dao.observeAll(); override suspend fun isClosed(date:LocalDate)=dao.isClosed(date); override suspend fun add(date:LocalDate):Long { require(!date.isBefore(LocalDate.now())); val now=System.currentTimeMillis(); val old=dao.get(date); return dao.upsert(ClosedDayEntity(id=old?.id?:0,date=date,createdAt=old?.createdAt?:now,updatedAt=now)) }; override suspend fun remove(value:ClosedDayEntity)=dao.delete(value) }

class RoomClosedNumberRepository(private val dao:ClosedNumberDao):ClosedNumberRepository {
    override fun observe(agentId:Long,date:LocalDate,session:DrawSession)=dao.observe(agentId,date,session)
    override suspend fun getDigits(agentId:Long,date:LocalDate,session:DrawSession)=dao.getDigits(agentId,date,session).toSet()
    override suspend fun add(agentId:Long,date:LocalDate,session:DrawSession,digit:String):Long {
        require(BetParser.validDigit(digit));val now=System.currentTimeMillis()
        val old=dao.get(agentId,date,session,digit)
        return dao.upsert(ClosedNumberEntity(id=old?.id?:0,agentId=agentId,digit=digit,createdAt=old?.createdAt?:now,updatedAt=now,drawDate=date,drawSession=session))
    }
    override suspend fun remove(value:ClosedNumberEntity)=dao.delete(value)
}
class RoomLimitRepository(private val dao:LimitDao):LimitRepository {
    override fun observeAllLimit(customerId:Long,date:LocalDate,session:DrawSession)=dao.observeAllLimit(customerId,date,session)
    override fun observeSpecial(customerId:Long,date:LocalDate,session:DrawSession)=dao.observeSpecialLimits(customerId,date,session)
    override suspend fun get(customerId:Long,date:LocalDate,session:DrawSession)=EffectiveLimits(dao.getAllLimit(customerId,date,session)?.amount,dao.getSpecialLimits(customerId,date,session).associate{it.digit to it.amount})
    override suspend fun setAll(customerId:Long,date:LocalDate,session:DrawSession,amount:Long?) {
        if(amount==null) dao.clearAll(customerId,date,session) else {
            require(amount>0L);val now=System.currentTimeMillis();val old=dao.getAllLimit(customerId,date,session)
            dao.upsert(AllLimitEntity(id=old?.id?:0,customerId=customerId,amount=amount,createdAt=old?.createdAt?:now,updatedAt=now,drawDate=date,drawSession=session))
        }
    }
    override suspend fun setSpecial(customerId:Long,date:LocalDate,session:DrawSession,digit:String,amount:Long) {
        require(BetParser.validDigit(digit)&&amount>0L);val now=System.currentTimeMillis();val old=dao.getSpecial(customerId,date,session,digit)
        dao.upsert(SpecialLimitEntity(id=old?.id?:0,customerId=customerId,digit=digit,amount=amount,createdAt=old?.createdAt?:now,updatedAt=now,drawDate=date,drawSession=session))
    }
    override suspend fun deleteSpecial(value:SpecialLimitEntity)=dao.delete(value)
}
class RoomAgentLimitRepository(private val dao:AgentLimitDao):AgentLimitRepository {
    override fun observeAllLimit(agentId:Long,date:LocalDate,session:DrawSession)=dao.observeAllLimit(agentId,date,session)
    override fun observeSpecial(agentId:Long,date:LocalDate,session:DrawSession)=dao.observeSpecialLimits(agentId,date,session)
    override suspend fun get(agentId:Long,date:LocalDate,session:DrawSession)=EffectiveLimits(dao.getAllLimit(agentId,date,session)?.amount,dao.getSpecialLimits(agentId,date,session).associate{it.digit to it.amount})
    override suspend fun setAll(agentId:Long,date:LocalDate,session:DrawSession,amount:Long?) {
        if(amount==null) dao.clearAll(agentId,date,session) else {
            require(amount>0L);val now=System.currentTimeMillis();val old=dao.getAllLimit(agentId,date,session)
            dao.upsert(AgentAllLimitEntity(id=old?.id?:0,agentId=agentId,amount=amount,createdAt=old?.createdAt?:now,updatedAt=now,drawDate=date,drawSession=session))
        }
    }
    override suspend fun setSpecial(agentId:Long,date:LocalDate,session:DrawSession,digit:String,amount:Long) {
        require(BetParser.validDigit(digit)&&amount>0L);val now=System.currentTimeMillis();val old=dao.getSpecial(agentId,date,session,digit)
        dao.upsert(AgentSpecialLimitEntity(id=old?.id?:0,agentId=agentId,digit=digit,amount=amount,createdAt=old?.createdAt?:now,updatedAt=now,drawDate=date,drawSession=session))
    }
    override suspend fun deleteSpecial(value:AgentSpecialLimitEntity)=dao.deleteSpecial(value)
}
class RoomAuditRepository(private val dao: AuditDao): AuditRepository { override fun observeAll()=dao.observeAll(); override suspend fun record(type:String,id:Long,action:String,detail:String)=dao.insert(AuditEventEntity(entityType=type,entityId=id,action=action,detail=detail,createdAt=System.currentTimeMillis())) }
