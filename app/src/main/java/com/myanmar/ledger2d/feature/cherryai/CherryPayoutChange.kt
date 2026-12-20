package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.DrawRatePolicy
import com.myanmar.ledger2d.core.domain.DrawSchedule
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import java.time.LocalDateTime
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONObject

internal data class CherryPayoutEffect(val id:Long,val oldRate:Long,val newRate:Long)
internal data class CherryPayoutReview(
    val requestId:String,val action:String,val agentName:String,val profileRate:Long,val oldRate:Long,
    val entries:List<CherryPayoutEffect>,val stake:Long,val nextChange:String?,val followingRate:Long?,val digest:String
)
internal data class CherryPreparedPayout(val response:JSONObject,val review:CherryPayoutReview?=null)

internal object CherryPayoutChange {
    const val scope="payout_change"
    private fun positive(x:Any?)=x is String&&x.matches(Regex("[1-9][0-9]{0,18}"))&&x.toLongOrNull()!=null
    fun valid(a:JSONObject):Boolean {
        if(a.keys().asSequence().toSet()!=setOf("agentId","date","session","rate","mode"))return false
        val date=a.opt("date") as? String ?:return false
        val d=runCatching{LocalDate.parse(date)}.getOrNull()?:return false
        return date==d.toString()&&d.year in 1900..9998&&DrawSchedule.isWeekday(d)&&
            positive(a.opt("agentId"))&&positive(a.opt("rate"))&&a.opt("session") in setOf("MORNING","EVENING")&&a.opt("mode") in setOf("DRAW","FORWARD")
    }
    private fun draw(a:JSONObject)=a.getString("mode")=="DRAW"
    private suspend fun snapshot(c:AppContainer,a:JSONObject,id:String):CherryPayoutReview {
        require(valid(a))
        val agentId=a.getString("agentId").toLong()
        val agent=c.agents.get(agentId)?:throw CherryCommissionChanged()
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"))
        val rate=a.getString("rate").toLong();val only=draw(a);val key=DrawRatePolicy.key(date,session)
        val active=DrawRatePolicy.currentSession(LocalDateTime.now())
        // Native repository treats historical starts as one draw and skips an unchanged profile unless forced.
        // Refuse these ambiguous FORWARD requests rather than silently executing a different operation.
        require(only||key>=DrawRatePolicy.key(active.date,active.session)&&rate!=agent.rate)
        require(agent.rate>0)
        val following=DrawRatePolicy.following(date,session)
        val db=c.database
        val rules=db.agentRateChangeDao().cherryRates(agentId)
        require(rules.size<=12000&&rules.all{it.rate>0}&&rules.map{it.effectiveDrawKey}.distinct().size==rules.size)
        val later=rules.filter{it.effectiveDrawKey>key}
        val oldRate=c.agents.rateForDraw(agentId,date,session)?:throw CherryCommissionChanged()
        val followingRate=if(only)c.agents.rateForDraw(agentId,following.date,following.session)?:throw CherryCommissionChanged() else null
        fun inScope(k:Long)=k>=key&&(!only||k==key)
        val settled=db.settlementDao().cherryFromDate(agentId,date)
        require(settled.size<=2000&&settled.none{inScope(DrawRatePolicy.key(it.date,it.session))})
        val rows=db.betDao().getEntriesForAgentFromDate(agentId,date).filter{inScope(DrawRatePolicy.key(it.entry.drawDate,it.entry.drawSession))}.sortedBy{it.entry.id}
        require(rows.size<=2000&&rows.sumOf{it.lines.size}<=20000)
        val pending=db.customerRebateExportOperationDao().pending()
        require(rows.none { r->
            val e=r.entry
            pending.any{it.customerId==e.customerId&&e.drawDate>=it.rangeStart&&e.drawDate<=it.rangeEnd}||
                db.customerCommissionRebateDao().get(agentId,e.customerId,e.drawDate,e.drawSession)!=null
        })
        val hash=MessageDigest.getInstance("SHA-256")
        fun part(x:Any?){val b=(x?.toString()?:"<null>").toByteArray(Charsets.UTF_8);hash.update(b.size.toString().toByteArray());hash.update(0.toByte());hash.update(b)}
        listOf(id,a.toString(),agent.id,agent.name,agent.updatedAt,agent.rate,oldRate,followingRate).forEach{part(it)}
        for(r in rules)listOf(r.id,r.agentId,r.effectiveDrawKey,r.rate,r.createdAt).forEach{part(it)}
        var stake=0L
        val effects=rows.map{r->
            val e=r.entry;val k=DrawRatePolicy.key(e.drawDate,e.drawSession)
            require(e.payoutRate>0)
            val effective=if(only)rate else later.lastOrNull{it.effectiveDrawKey<=k}?.rate?:rate
            listOf(e.id,e.agentId,e.customerId,e.drawDate,e.drawSession,e.createdAt,e.updatedAt,e.payoutRate,e.commissionRateBasisPoints,e.commissionAmount).forEach{part(it)}
            for(l in r.lines.sortedBy{it.id}){require(l.amount>=0);listOf(l.id,l.digit,l.amount).forEach{part(it)};stake=Math.addExact(stake,l.amount)}
            CherryPayoutEffect(e.id,e.payoutRate,effective)
        }
        // Guard payout arithmetic overflow even for a conservative aggregate bound; no payout calculation here.
        Math.multiplyExact(stake,maxOf(rate,effects.maxOfOrNull{it.newRate}?:rate))
        require(!only||oldRate!=rate||effects.any{it.oldRate!=it.newRate})
        val next=later.firstOrNull()?.let{
            val d=LocalDate.ofEpochDay(Math.floorDiv(it.effectiveDrawKey,2L))
            val s=if(Math.floorMod(it.effectiveDrawKey,2L)==0L)DrawSession.MORNING else DrawSession.EVENING
            require(d.year in 1900..9998)
            "$d · ${s.name} · ${it.rate}"
        }
        return CherryPayoutReview(id,a.toString(),agent.name,agent.rate,oldRate,effects,stake,next,followingRate,
            hash.digest().joinToString(""){"%02x".format(it)})
    }
    suspend fun prepare(c:AppContainer,a:JSONObject):CherryPreparedPayout {
        val unavailable=CherryPreparedPayout(JSONObject().put("scope",scope).put("status","unavailable"))
        if(!valid(a))return unavailable
        return try{c.database.withTransaction{
            val review=snapshot(c,a,UUID.randomUUID().toString())
            CherryPreparedPayout(JSONObject().put("scope",scope).put("status","ok").put("action",a).put("state","ready"),review)
        }}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(_:Exception){unavailable}
    }
    suspend fun confirm(c:AppContainer,review:CherryPayoutReview):Long=c.database.withTransaction{
        val a=JSONObject(review.action);require(valid(a))
        require(UUID.fromString(review.requestId).toString()==review.requestId)
        val agentId=a.getString("agentId").toLong();val receiptKey="PAYOUT:"+review.requestId
        c.database.auditDao().cherryPayoutReceipt(receiptKey)?.let{
            require(it.entityId==agentId&&it.detail==review.digest+":"+review.action)
            return@withTransaction it.id
        }
        val current=try{snapshot(c,a,review.requestId)}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(_:Exception){throw CherryCommissionChanged()}
        if(current!=review)throw CherryCommissionChanged()
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"));val rate=a.getString("rate").toLong()
        val only=draw(a);val key=DrawRatePolicy.key(date,session)
        val agent=c.agents.get(agentId)?:throw CherryCommissionChanged()
        c.agents.saveWithRateSchedule(agent.copy(rate=rate,updatedAt=System.currentTimeMillis()),date,session,only)
        check(c.agents.rateForDraw(agentId,date,session)==rate)
        check(c.agents.get(agentId)?.rate==(if(only)review.profileRate else rate))
        check(c.database.agentRateChangeDao().get(agentId,key)?.rate==rate)
        if(only){
            val following=DrawRatePolicy.following(date,session)
            check(c.agents.rateForDraw(agentId,following.date,following.session)==review.followingRate)
        }
        val actual=c.database.betDao().getEntriesForAgentFromDate(agentId,date).filter{
            val k=DrawRatePolicy.key(it.entry.drawDate,it.entry.drawSession);k>=key&&(!only||k==key)
        }.sortedBy{it.entry.id}.map{it.entry.id to it.entry.payoutRate}
        check(actual==review.entries.map{it.id to it.newRate})
        c.audit.record("CHERRY_PAYOUT_CHANGE",agentId,receiptKey,review.digest+":"+review.action)
    }
}
