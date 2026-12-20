package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.BetEntryWithLines
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import java.util.UUID
import org.json.JSONObject

/** In-memory review; source text and revision fingerprints never leave the phone. */
internal data class CherryVoucherReview(
    val id:String,val agentId:Long,val customerId:Long,val agentName:String,val customerName:String,
    val date:LocalDate,val session:DrawSession,val entries:List<BetEntryWithLines>,val fingerprints:Map<Long,String>,
    val scopeSnapshot:String?=null,val snapshotKey:String?=null,val latestCount:Int?=null
) {
    val entryIds get()=entries.map{it.entry.id}
}

internal data class CherryPreparedVoucher(val response:JSONObject,val review:CherryVoucherReview?=null)

internal object CherryVoucherPreview {
    const val scope="voucher_preview"
    private val fields=setOf("agentId","customerId","date","session")
    private fun base(a:JSONObject)=JSONObject().also{b->fields.forEach{b.put(it,a.opt(it))}}
    private fun id(x:Any?)=(x as? String)?.takeIf{it.matches(Regex("[1-9][0-9]{0,18}"))}?.toLongOrNull()
    private fun ids(a:JSONObject):List<Long>? {
        val array=a.optJSONArray("entryIds")?:return null
        if(array.length() !in 1..20)return null
        val result=(0 until array.length()).map{id(array.opt(it))?:return null}
        return result.takeIf{it.distinct().size==it.size}
    }
    fun validAction(a:JSONObject,bound:Boolean=false):Boolean {
        val expected=fields+"entryIds"+(if(bound)setOf("snapshot")+(if(a.has("latestCount"))setOf("latestCount") else emptySet()) else emptySet())
        return a.keys().asSequence().toSet()==expected&&CherryEntryMutation.validRead(base(a))&&ids(a)!=null&&
            (!bound||((a.opt("snapshot") as? String)?.matches(Regex("[a-f0-9]{64}"))==true&&
                (!a.has("latestCount")||(a.opt("latestCount") as? Int)?.let{it in 1..20}==true)))
    }
    fun identityAction(a:JSONObject)=JSONObject().put("agentId",a.opt("agentId")).put("customerId",a.opt("customerId"))
        .put("start",a.opt("date")).put("end",a.opt("date")).put("session",a.opt("session"))
    private fun unavailable()=CherryPreparedVoucher(JSONObject().put("scope",scope).put("status","unavailable"))

    suspend fun prepare(container:AppContainer,a:JSONObject,evidence:Map<Long,String>,bound:Boolean=false,snapshotKey:String?=null):CherryPreparedVoucher=container.database.withTransaction {
        require(validAction(a,bound))
        val aid=a.getString("agentId").toLong();val cid=a.getString("customerId").toLong()
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"))
        val agent=container.agents.get(aid)?:return@withTransaction unavailable()
        val customer=container.customers.get(cid)?:return@withTransaction unavailable()
        if(customer.agentId!=aid)return@withTransaction unavailable()
        val selected=checkNotNull(ids(a))
        val latest=if(a.has("latestCount"))a.getInt("latestCount") else null
        val snapshot=if(bound)a.getString("snapshot") else null
        if(bound){
            val key=snapshotKey?:return@withTransaction unavailable()
            val all=CherryEntryMutation.scopedRecords(container,aid,cid,date,session)
            if(CherryEntryMutation.scopeSnapshot(key,aid,cid,date,session,all)!=snapshot||
                latest!=null&&all.takeLast(latest).map{it.entry.id}.toSet()!=selected.toSet())return@withTransaction unavailable()
        }
        val entries=selected.map{eid->
            val e=container.bets.getEntry(eid)?:return@withTransaction unavailable()
            if(e.entry.agentId!=aid||e.entry.customerId!=cid||e.entry.drawDate!=date||e.entry.drawSession!=session||
                evidence[eid]!=CherryEntryMutation.beforeHash(e))return@withTransaction unavailable()
            e
        }
        var total=0L
        entries.forEach{e->e.lines.forEach{line->require(line.amount>0);total=Math.addExact(total,line.amount)}}
        check(total>0)
        val review=CherryVoucherReview(UUID.randomUUID().toString(),aid,cid,agent.name,customer.name,date,session,
            entries.sortedBy{it.entry.id},entries.associate{it.entry.id to CherryEntryMutation.beforeHash(it)},snapshot,if(bound)snapshotKey else null,latest)
        CherryPreparedVoucher(JSONObject().put("scope",scope).put("status","ok").put("action",a)
            .put("state","ready").put("entryCount",entries.size).put("stake",total.toString()),review)
    }

    /** Compare the same identity and exact records immediately before export. No write here. */
    suspend fun stillCurrent(container:AppContainer,review:CherryVoucherReview):Boolean=container.database.withTransaction {
        val agent=container.agents.get(review.agentId)
        val customer=container.customers.get(review.customerId)
        if(agent?.name!=review.agentName||customer?.name!=review.customerName||customer?.agentId!=review.agentId)return@withTransaction false
        if(review.scopeSnapshot!=null){
            val key=review.snapshotKey?:return@withTransaction false
            val all=CherryEntryMutation.scopedRecords(container,review.agentId,review.customerId,review.date,review.session)
            if(CherryEntryMutation.scopeSnapshot(key,review.agentId,review.customerId,review.date,review.session,all)!=review.scopeSnapshot||
                review.latestCount?.let{all.takeLast(it).map{e->e.entry.id}!=review.entryIds}==true)return@withTransaction false
        }
        review.entryIds.all{id->
            val e=container.bets.getEntry(id)
            e!=null&&e.entry.agentId==review.agentId&&e.entry.customerId==review.customerId&&
                e.entry.drawDate==review.date&&e.entry.drawSession==review.session&&CherryEntryMutation.beforeHash(e)==review.fingerprints[id]
        }
    }
}
