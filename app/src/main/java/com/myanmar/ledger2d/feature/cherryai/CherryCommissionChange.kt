package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.CommissionCalculator
import com.myanmar.ledger2d.core.domain.DrawSchedule
import com.myanmar.ledger2d.core.domain.DrawRatePolicy
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import java.time.LocalDateTime
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONObject

internal data class CherryCommissionEntryEffect(val id:Long,val rate:Int,val amount:Long)
internal data class CherryCommissionReview(
    val requestId:String,val action:String,val agentName:String,val customerName:String,
    val oldRate:Int,val entries:Int,val stake:Long,val oldCommission:Long,val newCommission:Long,val digest:String,
    val changedEntries:Int=entries,val profileRate:Int?=null,val nextChange:String?=null,
    val effects:List<CherryCommissionEntryEffect> = emptyList(),
    val members:List<CherryCommissionReview> = emptyList(),val lineCount:Int=0,val ruleCount:Int=0
)
internal data class CherryPreparedCommission(val response:JSONObject,val review:CherryCommissionReview?=null)
internal class CherryCommissionChanged:Exception()

/** One current pair or explicit all members of one agent. Exact draw or forward start; native repository is sole writer. */
internal object CherryCommissionChange {
    const val scope="commission_change"
    fun identity(a:JSONObject)=JSONObject().put("agentId",a.opt("agentId")).put("customerId",a.opt("customerId"))
        .put("start",a.opt("date")).put("end",a.opt("date")).put("session",a.opt("session"))
    fun bulk(a:JSONObject)=a.opt("mode") in setOf("BULK_DRAW","BULK_FORWARD")
    fun forward(a:JSONObject)=a.opt("mode") in setOf("FORWARD","BULK_FORWARD")
    fun valid(a:JSONObject,allowForward:Boolean=true,allowBulk:Boolean=true):Boolean {
        val isBulk=bulk(a)
        if(isBulk&&(!allowBulk||(forward(a)&&!allowForward)))return false
        val base=setOf("agentId","date","session","rateBasisPoints")+(if(isBulk)emptySet() else setOf("customerId"))
        if(a.keys().asSequence().toSet()!=base+(if(isBulk||(allowForward&&forward(a)))setOf("mode") else emptySet()))return false
        val d=runCatching{LocalDate.parse(a.getString("date"))}.getOrNull()?:return false
        return d.year in 1900..9998&&DrawSchedule.isWeekday(d)&&(if(isBulk)CherryAgentReport.validAction(
            JSONObject().put("agentId",a.opt("agentId")).put("start",a.opt("date")).put("end",a.opt("date"))
                .put("session",a.opt("session")).put("view","REPORT")) else CherryCustomerStatement.validAction(identity(a)))&&
            a.opt("rateBasisPoints") is Int&&a.getInt("rateBasisPoints") in 0..10000
    }
    private suspend fun snapshot(c:AppContainer,a:JSONObject,id:String,allowNoop:Boolean=false):CherryCommissionReview {
        require(valid(a))
        if(bulk(a))return bulkSnapshot(c,a,id)
        val agent=c.agents.get(a.getString("agentId").toLong())?:throw CherryCommissionChanged()
        val customer=c.customers.get(a.getString("customerId").toLong())?:throw CherryCommissionChanged()
        if(customer.agentId!=agent.id)throw CherryCommissionChanged()
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"))
        val bp=a.getInt("rateBasisPoints")
        if(forward(a))return forwardSnapshot(c,a,id,agent.name,customer.name,customer.commissionRateBasisPoints,agent.updatedAt,customer.updatedAt,allowNoop)
        // Native override recalculates every entry of this customer on the draw, including recorded former agents.
        // Reject mixed scope, and existing confirmed/orphan rebate rows rather than invalidating a settlement.
        val rows=c.database.betDao().getEntriesForCustomerDraw(customer.id,date,session).sortedBy{it.entry.id}
        require(rows.size<=2000&&rows.all{it.entry.agentId==agent.id}&&rows.sumOf{it.lines.size}<=20000)
        require(c.database.customerRebateExportOperationDao().pending().none{it.customerId==customer.id})
        require(c.database.customerCommissionRebateDao().getCustomerRange(customer.id,date,date).none{it.drawSession==session})
        val oldRate=c.commissions.rateForDraw(customer.id,date,session)?:throw CherryCommissionChanged()
        val rule=c.database.customerCommissionRuleDao().get(customer.id,"DRAW",DrawRatePolicy.key(date,session))
        require(allowNoop||rule?.rateBasisPoints!=bp||rows.any{r->r.entry.commissionRateBasisPoints!=bp||r.entry.commissionAmount!=CommissionCalculator().calculate(r.lines.fold(0L){n,l->Math.addExact(n,l.amount)},bp)})
        val hash=MessageDigest.getInstance("SHA-256")
        fun part(x:Any?){val b=(x?.toString()?:"<null>").toByteArray(Charsets.UTF_8);hash.update(b.size.toString().toByteArray());hash.update(0.toByte());hash.update(b)}
        listOf(id,agent.id,customer.id,date,session,bp).forEach{part(it)}
        listOf(agent.id,agent.name,agent.updatedAt,customer.id,customer.name,customer.agentId,customer.updatedAt,oldRate,
            rule?.id,rule?.rateBasisPoints,rule?.createdAt).forEach{part(it)}
        var stake=0L;var old=0L;var proposed=0L
        val effects=mutableListOf<CherryCommissionEntryEffect>()
        for(r in rows){
            val e=r.entry
            listOf(e.id,e.agentId,e.customerId,e.drawDate,e.drawSession,e.createdAt,e.updatedAt,e.commissionRateBasisPoints,e.commissionAmount,e.payoutRate).forEach{part(it)}
            var amount=0L
            for(l in r.lines.sortedBy{it.id}){require(l.amount>=0);listOf(l.id,l.digit,l.amount).forEach{part(it)};amount=Math.addExact(amount,l.amount)}
            require(e.commissionAmount>=0)
            stake=Math.addExact(stake,amount);old=Math.addExact(old,e.commissionAmount)
            val calculated=CommissionCalculator().calculate(amount,bp)
            proposed=Math.addExact(proposed,calculated)
            effects.add(CherryCommissionEntryEffect(e.id,bp,calculated))
        }
        return CherryCommissionReview(id,a.toString(),agent.name,customer.name,oldRate,rows.size,stake,old,proposed,hash.digest().joinToString(""){"%02x".format(it)},effects=effects,lineCount=rows.sumOf{it.lines.size})
    }
    /** Project the native schedule semantics without writing a rule or recalculating saved entries in preview. */
    private suspend fun forwardSnapshot(c:AppContainer,a:JSONObject,id:String,agentName:String,customerName:String,
        profileRate:Int,agentUpdated:Long,customerUpdated:Long,allowNoop:Boolean):CherryCommissionReview {
        val agentId=a.getString("agentId").toLong();val customerId=a.getString("customerId").toLong()
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"))
        val key=DrawRatePolicy.key(date,session);val bp=a.getInt("rateBasisPoints")
        val earliest=DrawRatePolicy.currentSession(LocalDateTime.now())
        require(key>=DrawRatePolicy.key(earliest.date,earliest.session))
        val rules=c.database.customerCommissionRuleDao().cherryScheduleRules(customerId)
        require(rules.size<=12000&&rules.all{it.ruleType in setOf("DRAW","FORWARD")&&it.rateBasisPoints in 0..10000}&&
            rules.map{it.ruleType to it.drawKey}.distinct().size==rules.size)
        val draws=rules.filter{it.ruleType=="DRAW"}.associateBy{it.drawKey}
        val scheduled=rules.filter{it.ruleType=="FORWARD"&&it.drawKey>key}.sortedBy{it.drawKey}
        val next=scheduled.firstOrNull()?.let{
            val d=LocalDate.ofEpochDay(Math.floorDiv(it.drawKey,2L))
            val s=if(Math.floorMod(it.drawKey,2L)==0L)DrawSession.MORNING else DrawSession.EVENING
            require(d.year in 1900..9998)
            "$d · ${s.name}"
        }
        val rows=c.database.betDao().getEntriesForCustomerFromDate(customerId,date)
            .filter{DrawRatePolicy.key(it.entry.drawDate,it.entry.drawSession)>=key}.sortedBy{it.entry.id}
        require(rows.size<=2000&&rows.all{it.entry.agentId==agentId}&&rows.sumOf{it.lines.size}<=20000)
        require(c.database.customerRebateExportOperationDao().pending().none{it.customerId==customerId})
        require(c.database.customerCommissionRebateDao().getCustomerRange(customerId,date,LocalDate.of(9998,12,31))
            .none{DrawRatePolicy.key(it.drawDate,it.drawSession)>=key})
        val oldRate=c.commissions.rateForDraw(customerId,date,session)?:throw CherryCommissionChanged()
        val hash=MessageDigest.getInstance("SHA-256")
        fun part(x:Any?){val b=(x?.toString()?:"<null>").toByteArray(Charsets.UTF_8);hash.update(b.size.toString().toByteArray());hash.update(0.toByte());hash.update(b)}
        listOf(id,agentId,customerId,date,session,bp,agentName,customerName,agentUpdated,customerUpdated,profileRate,oldRate).forEach{part(it)}
        for(rule in rules)listOf(rule.id,rule.customerId,rule.ruleType,rule.drawKey,rule.rateBasisPoints,rule.createdAt).forEach{part(it)}
        var stake=0L;var old=0L;var proposed=0L;var changed=0
        val effects=rows.map{r->
            val e=r.entry;val rowKey=DrawRatePolicy.key(e.drawDate,e.drawSession)
            // Native schedule changes any starting-draw override and preserves later explicit overrides/schedules.
            val effective=if(rowKey==key)bp else draws[rowKey]?.rateBasisPoints
                ?:scheduled.lastOrNull{it.drawKey<=rowKey}?.rateBasisPoints?:bp
            listOf(e.id,e.agentId,e.customerId,e.drawDate,e.drawSession,e.createdAt,e.updatedAt,e.commissionRateBasisPoints,e.commissionAmount,e.payoutRate).forEach{part(it)}
            var amount=0L
            for(l in r.lines.sortedBy{it.id}){require(l.amount>=0);listOf(l.id,l.digit,l.amount).forEach{part(it)};amount=Math.addExact(amount,l.amount)}
            require(e.commissionAmount>=0)
            // Repository only recalculates rows whose saved basis points change.
            val result=if(e.commissionRateBasisPoints!=effective){changed++;CommissionCalculator().calculate(amount,effective)}else e.commissionAmount
            stake=Math.addExact(stake,amount);old=Math.addExact(old,e.commissionAmount);proposed=Math.addExact(proposed,result)
            CherryCommissionEntryEffect(e.id,effective,result)
        }
        require(allowNoop||rules.none{it.ruleType=="FORWARD"&&it.drawKey==key&&it.rateBasisPoints==bp}||
            profileRate!=bp||oldRate!=bp||changed>0)
        return CherryCommissionReview(id,a.toString(),agentName,customerName,oldRate,rows.size,stake,old,proposed,
            hash.digest().joinToString(""){"%02x".format(it)},changed,profileRate,next,effects,lineCount=rows.sumOf{it.lines.size},ruleCount=rules.size)
    }
    /** Exactly the current members of one agent. Every reviewed child must remain identical at confirmation. */
    private suspend fun bulkSnapshot(c:AppContainer,a:JSONObject,id:String):CherryCommissionReview {
        val agentId=a.getString("agentId").toLong()
        val agent=c.agents.get(agentId)?:throw CherryCommissionChanged()
        val members=c.database.customerDao().getForAgent(agentId).sortedBy{it.id}
        require(members.size in 1..20)
        val previews=mutableListOf<CherryCommissionReview>()
        var entries=0;var lines=0;var rules=0;var changed=0
        var stake=0L;var old=0L;var proposed=0L
        for(member in members){
            val child=JSONObject(a.toString()).apply{
                remove("mode");put("customerId",member.id.toString())
                if(forward(a))put("mode","FORWARD")
            }
            val r=snapshot(c,child,id,allowNoop=true)
            entries=Math.addExact(entries,r.entries);lines=Math.addExact(lines,r.lineCount);rules=Math.addExact(rules,r.ruleCount)
            require(entries<=2000&&lines<=20000&&rules<=12000)
            changed=Math.addExact(changed,r.changedEntries)
            stake=Math.addExact(stake,r.stake);old=Math.addExact(old,r.oldCommission);proposed=Math.addExact(proposed,r.newCommission)
            previews.add(r)
        }
        val digest=MessageDigest.getInstance("SHA-256").digest(
            (id+"|"+a.toString()+"|"+previews.joinToString("|"){it.digest}).toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it)}
        return CherryCommissionReview(id,a.toString(),agent.name,"ထိုးသားအားလုံး ("+members.size+")",
            previews.first().oldRate,entries,stake,old,proposed,digest,changedEntries=changed,members=previews,lineCount=lines,ruleCount=rules)
    }
    private suspend fun verifyApplied(c:AppContainer,review:CherryCommissionReview){
        val a=JSONObject(review.action);val customer=a.getString("customerId").toLong()
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"));val bp=a.getInt("rateBasisPoints")
        val key=DrawRatePolicy.key(date,session)
        check(c.commissions.rateForDraw(customer,date,session)==bp)
        check(c.database.customerCommissionRuleDao().get(customer,if(forward(a))"FORWARD" else "DRAW",key)?.rateBasisPoints==bp)
        if(forward(a))check(c.customers.get(customer)?.commissionRateBasisPoints==bp)
        val rows=if(forward(a))c.database.betDao().getEntriesForCustomerFromDate(customer,date)
            .filter{DrawRatePolicy.key(it.entry.drawDate,it.entry.drawSession)>=key}
            else c.database.betDao().getEntriesForCustomerDraw(customer,date,session)
        check(rows.sortedBy{it.entry.id}.map{CherryCommissionEntryEffect(it.entry.id,it.entry.commissionRateBasisPoints,it.entry.commissionAmount)}==review.effects)
    }
    suspend fun prepare(c:AppContainer,a:JSONObject):CherryPreparedCommission {
        val unavailable=CherryPreparedCommission(JSONObject().put("scope",scope).put("status","unavailable"))
        if(!valid(a))return unavailable
        return try{c.database.withTransaction {
            val review=snapshot(c,a,UUID.randomUUID().toString())
            // No names, entry values, stake or commission amounts are sent to the provider.
            CherryPreparedCommission(JSONObject().put("scope",scope).put("status","ok").put("action",a).put("state","ready"),review)
        }}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(_:Exception){unavailable}
    }
    suspend fun confirm(c:AppContainer,review:CherryCommissionReview):Long=c.database.withTransaction {
        val a=JSONObject(review.action);require(valid(a))
        require(UUID.fromString(review.requestId).toString()==review.requestId)
        val receiptKey=(if(bulk(a))a.getString("mode")+":" else if(forward(a))"FORWARD:" else "DRAW_OVERRIDE:")+review.requestId
        val customer=a.getString(if(bulk(a))"agentId" else "customerId").toLong()
        // Receipt and mutation share the transaction. Same local approval cannot execute twice.
        c.database.auditDao().cherryCommissionReceipt(receiptKey)?.let{
            require(it.entityId==customer&&it.detail==review.digest+":"+review.action)
            return@withTransaction it.id
        }
        val current=try{snapshot(c,a,review.requestId)}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(_:Exception){throw CherryCommissionChanged()}
        if(current!=review)throw CherryCommissionChanged()
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"));val bp=a.getInt("rateBasisPoints")
        if(bulk(a)){
            val count=if(forward(a))c.commissions.scheduleForAgent(customer,bp,date,session)
                else c.commissions.overrideDrawForAgent(customer,date,session,bp)
            check(count==review.members.size)
            for(member in review.members)verifyApplied(c,member)
            c.audit.record("COMMISSION_AGENT",customer,a.getString("mode"),"$date/${session.name}/$bp/$count")
            return@withTransaction c.audit.record("CHERRY_COMMISSION_OVERRIDE",customer,receiptKey,review.digest+":"+review.action)
        }
        if(forward(a)){
            c.commissions.schedule(customer,bp,date,session)
            check(c.commissions.rateForDraw(customer,date,session)==bp)
            check(c.customers.get(customer)?.commissionRateBasisPoints==bp)
            val key=DrawRatePolicy.key(date,session)
            check(c.database.customerCommissionRuleDao().get(customer,"FORWARD",key)?.rateBasisPoints==bp)
            val actual=c.database.betDao().getEntriesForCustomerFromDate(customer,date)
                .filter{DrawRatePolicy.key(it.entry.drawDate,it.entry.drawSession)>=key}.sortedBy{it.entry.id}
                .map{CherryCommissionEntryEffect(it.entry.id,it.entry.commissionRateBasisPoints,it.entry.commissionAmount)}
            check(actual==review.effects)
            return@withTransaction c.audit.record("CHERRY_COMMISSION_OVERRIDE",customer,receiptKey,review.digest+":"+review.action)
        }
        c.commissions.overrideDraw(customer,date,session,bp)
        check(c.commissions.rateForDraw(customer,date,session)==bp)
        val rows=c.database.betDao().getEntriesForCustomerDraw(customer,date,session)
        check(rows.size==review.entries&&rows.all{it.entry.commissionRateBasisPoints==bp})
        check(rows.fold(0L){n,r->Math.addExact(n,r.entry.commissionAmount)}==review.newCommission)
        c.audit.record("COMMISSION",customer,"DRAW_OVERRIDE","$date/${session.name}/$bp")
        c.audit.record("CHERRY_COMMISSION_OVERRIDE",customer,receiptKey,review.digest+":"+review.action)
    }
}
