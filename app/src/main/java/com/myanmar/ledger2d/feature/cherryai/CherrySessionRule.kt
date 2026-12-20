package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.DrawRatePolicy
import com.myanmar.ledger2d.core.domain.DrawSchedule
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.model.EffectiveLimits
import com.myanmar.ledger2d.core.repository.AgentSessionRuleWriter
import java.time.LocalDate
import java.time.LocalDateTime
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONObject

internal data class CherrySessionRuleState(val all:Long?,val special:Map<String,Long>,val closed:Set<String>)
internal data class CherryRuleDigit(val digit:String,val before:Long?,val after:Long?,val wasClosed:Boolean,val isClosed:Boolean,val stake:Long)
internal data class CherryRuleReview(
    val requestId:String,val action:String,val agentName:String,val customerName:String?,
    val old:CherrySessionRuleState,val proposed:CherrySessionRuleState,val parent:CherrySessionRuleState?,
    val rows:List<CherryRuleDigit>,val digest:String
)
internal data class CherryPreparedRule(val response:JSONObject,val review:CherryRuleReview?=null)

internal object CherrySessionRule {
    const val scope="session_rule_change"
    private val allOps=setOf("SET_ALL_LIMIT","CLEAR_ALL_LIMIT")
    private val specialOps=setOf("SET_SPECIAL_LIMIT","CLEAR_SPECIAL_LIMIT")
    private val closeOps=setOf("CLOSE_DIGITS","OPEN_DIGITS")
    private val setOps=setOf("SET_ALL_LIMIT","SET_SPECIAL_LIMIT")
    private val digitRegex=Regex("[0-9]{2}")
    private fun positive(x:Any?)=x is String&&x.matches(Regex("[1-9][0-9]{0,18}"))&&x.toLongOrNull()!=null
    fun customer(a:JSONObject)=a.has("customerId")
    fun identity(a:JSONObject)=JSONObject().put("agentId",a.opt("agentId")).put("customerId",a.opt("customerId"))
        .put("start",a.opt("date")).put("end",a.opt("date")).put("session",a.opt("session"))
    fun valid(a:JSONObject):Boolean {
        val op=a.opt("operation") as? String?:return false
        if(op !in allOps+specialOps+closeOps||customer(a)&&op in closeOps)return false
        val keys=setOf("agentId","date","session","operation")+(if(customer(a))setOf("customerId")else emptySet())+
            (if(op in setOps)setOf("amount")else emptySet())+(if(op !in allOps)setOf("digits")else emptySet())
        if(a.keys().asSequence().toSet()!=keys||!positive(a.opt("agentId"))||customer(a)&&!positive(a.opt("customerId")))return false
        val date=a.opt("date") as? String?:return false
        val d=runCatching{LocalDate.parse(date)}.getOrNull()?:return false
        if(d.toString()!=date||d.year !in 1900..9998||!DrawSchedule.isWeekday(d)||a.opt("session") !in setOf("MORNING","EVENING"))return false
        if(op in setOps&&!positive(a.opt("amount")))return false
        if(op !in allOps){
            val ar=a.optJSONArray("digits")?:return false
            if(ar.length() !in 1..100)return false
            val digits=(0 until ar.length()).map{ar.opt(it) as? String?:return false}
            if(digits.distinct().size!=digits.size||digits.any{!digitRegex.matches(it)})return false
        }
        return true
    }
    private fun digits(a:JSONObject)=a.optJSONArray("digits")?.let{ar->(0 until ar.length()).map{ar.getString(it)}.sorted()}?:emptyList()
    private suspend fun state(c:AppContainer,agent:Long,customer:Long?,date:LocalDate,session:DrawSession):CherrySessionRuleState{
        val limits=if(customer==null)c.agentLimits.get(agent,date,session)else c.limits.get(customer,date,session)
        val closed=c.closedNumbers.getDigits(agent,date,session).toSet()
        require(limits.allLimit?.let{it>0}!=false&&limits.specialLimits.all{digitRegex.matches(it.key)&&it.value>0}&&closed.all{digitRegex.matches(it)})
        return CherrySessionRuleState(limits.allLimit,limits.specialLimits.toSortedMap(),closed.toSortedSet())
    }
    private suspend fun snapshot(c:AppContainer,a:JSONObject,id:String):CherryRuleReview{
        require(valid(a))
        val aid=a.getString("agentId").toLong();val cid=if(customer(a))a.getString("customerId").toLong()else null
        val agent=c.agents.get(aid)?:throw CherryCommissionChanged()
        val customer=cid?.let{c.customers.get(it)?:throw CherryCommissionChanged()}
        require(customer==null||customer.agentId==aid)
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"));val op=a.getString("operation")
        val active=DrawRatePolicy.currentSession(LocalDateTime.now())
        val db=c.database
        require(DrawRatePolicy.key(date,session)>=DrawRatePolicy.key(active.date,active.session)&&
            !c.closedDays.isClosed(date)&&c.winners.get(date,session)==null&&db.manualWinnerLockDao().get(date,session)==null&&db.settlementDao().get(aid,date,session)==null)
        val old=state(c,aid,cid,date,session)
        val parent=if(cid!=null)state(c,aid,null,date,session) else null
        val selected=digits(a)
        val amount=if(a.has("amount"))a.getString("amount").toLong() else null
        val proposed=when(op){
            "SET_ALL_LIMIT","CLEAR_ALL_LIMIT"->old.copy(all=amount)
            "SET_SPECIAL_LIMIT"->old.copy(special=(old.special+selected.associateWith{requireNotNull(amount)}).toSortedMap())
            "CLEAR_SPECIAL_LIMIT"->old.copy(special=(old.special-selected.toSet()).toSortedMap())
            "CLOSE_DIGITS"->old.copy(closed=(old.closed+selected).toSortedSet())
            "OPEN_DIGITS"->old.copy(closed=(old.closed-selected.toSet()).toSortedSet())
            else->error("Invalid session rule")
        }
        require(old!=proposed)
        // Match native validator scope: customer totals are customer-wide even after a transfer.
        val totals=(if(cid==null)c.bets.getAgentTotals(aid,date,session)else c.bets.getCustomerTotals(cid,date,session)).toSortedMap()
        require(totals.size<=100&&totals.all{digitRegex.matches(it.key)&&it.value>=0})
        val affected=if(op in allOps)(0..99).map{it.toString().padStart(2,'0')}.filter{it !in old.special} else selected
        val oldLimits=EffectiveLimits(old.all,old.special);val newLimits=EffectiveLimits(proposed.all,proposed.special)
        val rows=affected.map{d->CherryRuleDigit(d,oldLimits.forDigit(d),newLimits.forDigit(d),d in old.closed,d in proposed.closed,totals[d]?:0L)}
        val hash=MessageDigest.getInstance("SHA-256")
        fun part(x:Any?){val b=(x?.toString()?:"<null>").toByteArray(Charsets.UTF_8);hash.update(b.size.toString().toByteArray());hash.update(0.toByte());hash.update(b)}
        listOf(id,a.toString(),agent.id,agent.name,agent.updatedAt,customer?.id,customer?.name,customer?.updatedAt,old,parent,totals).forEach{part(it)}
        // Include row identity and revision for each stored rule, not just amounts.
        part(db.agentLimitDao().getAllLimit(aid,date,session))
        db.agentLimitDao().getSpecialLimits(aid,date,session).sortedBy{it.digit}.forEach{part(it)}
        if(cid!=null){
            part(db.limitDao().getAllLimit(cid,date,session))
            db.limitDao().getSpecialLimits(cid,date,session).sortedBy{it.digit}.forEach{part(it)}
        }
        for(d in old.closed.sorted())part(db.closedNumberDao().get(aid,date,session,d))
        return CherryRuleReview(id,a.toString(),agent.name,customer?.name,old,proposed,parent,rows,hash.digest().joinToString(""){"%02x".format(it)})
    }
    suspend fun prepare(c:AppContainer,a:JSONObject):CherryPreparedRule{
        val unavailable=CherryPreparedRule(JSONObject().put("scope",scope).put("status","unavailable"))
        if(!valid(a))return unavailable
        return try{c.database.withTransaction{
            val r=snapshot(c,a,UUID.randomUUID().toString())
            CherryPreparedRule(JSONObject().put("scope",scope).put("status","ok").put("action",a).put("state","ready"),r)
        }}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(_:Exception){unavailable}
    }
    suspend fun confirm(c:AppContainer,r:CherryRuleReview):Long=c.database.withTransaction{
        val a=JSONObject(r.action);require(valid(a));require(UUID.fromString(r.requestId).toString()==r.requestId)
        val aid=a.getString("agentId").toLong();val cid=if(customer(a))a.getString("customerId").toLong()else null
        val receipt="RULE:"+r.requestId
        c.database.auditDao().cherrySessionRuleReceipt(receipt)?.let{
            require(it.entityId==(cid?:aid)&&it.detail==r.digest+":"+r.action)
            return@withTransaction it.id
        }
        val current=try{snapshot(c,a,r.requestId)}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(_:Exception){throw CherryCommissionChanged()}
        if(current!=r)throw CherryCommissionChanged()
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"));val op=a.getString("operation")
        val amount=if(a.has("amount"))a.getString("amount").toLong() else null
        val ds=digits(a);val writer=AgentSessionRuleWriter(c.database,c.audit)
        when(op){
            "SET_ALL_LIMIT","CLEAR_ALL_LIMIT"->if(cid==null)c.agentLimits.setAll(aid,date,session,amount) else c.limits.setAll(cid,date,session,amount)
            "SET_SPECIAL_LIMIT","CLEAR_SPECIAL_LIMIT"->if(cid==null)writer.specialLimits(aid,date,session,ds,amount,op=="CLEAR_SPECIAL_LIMIT") else {
                for(d in ds){
                    if(op=="SET_SPECIAL_LIMIT"){
                        if(r.old.special[d]!=amount)c.limits.setSpecial(cid,date,session,d,requireNotNull(amount))
                    }else c.database.limitDao().getSpecial(cid,date,session,d)?.let{
                        c.limits.deleteSpecial(it);c.audit.record("SPECIAL_LIMIT",it.id,"DELETE","$date/$session/$d")
                    }
                }
            }
            "CLOSE_DIGITS","OPEN_DIGITS"->writer.closed(aid,date,session,ds,op=="CLOSE_DIGITS")
            else->error("Invalid rule")
        }
        check(state(c,aid,cid,date,session)==r.proposed)
        if(cid!=null)check(state(c,aid,null,date,session)==r.parent)
        c.audit.record("CHERRY_SESSION_RULE",cid?:aid,receipt,r.digest+":"+r.action)
    }
}
