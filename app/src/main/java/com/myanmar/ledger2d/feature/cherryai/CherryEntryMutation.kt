package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.AuditEventEntity
import com.myanmar.ledger2d.core.database.BetEntryWithLines
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.*
import com.myanmar.ledger2d.core.repository.*
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** Only local, reviewed corrections. The gateway never receives an executable approval. */
internal data class CherryMutationReview(
    val operation:String,val entryId:Long,val beforeHash:String,val beforeRaw:String,val beforeFormat:String,
    val beforeBets:List<ExpandedBet>,val beforeCommission:Long,val afterCommission:Long,
)

internal object CherryEntryMutation {
    const val scope="entry_mutation"
    const val readScope="entry_candidates"
    private val identity=setOf("agentId","customerId","date","session")
    private fun id(v:Any?)=(v as? String)?.takeIf{it.matches(Regex("[1-9][0-9]{0,18}"))}?.toLongOrNull()
    private fun base(a:JSONObject)=JSONObject().also{o->identity.forEach{o.put(it,a.opt(it))}}
    private fun validScope(a:JSONObject)=CherryEntryDraft.validAction(base(a).put("format","MANUAL").put("raw","scope"))
    fun validRead(a:JSONObject,recorded:Boolean=false,latestExtended:Boolean=false):Boolean {
        val keys=a.keys().asSequence().toSet()
        val selectors=setOf(identity,identity+"entryId",if(recorded)identity+setOf("afterId","snapshot") else identity+"afterId",identity+"latestCount")+
            (if(recorded&&latestExtended)setOf(identity+setOf("afterId","snapshot","latestCount")) else emptySet())
        return validScope(a)&&keys in selectors&&
            (!recorded||!a.has("afterId")||(a.opt("snapshot") as? String)?.matches(Regex("[a-f0-9]{64}"))==true)&&
            (!a.has("entryId")||id(a.opt("entryId"))!=null)&&(!a.has("afterId")||id(a.opt("afterId"))!=null)&&
            (!a.has("latestCount")||(a.opt("latestCount") as? Int)?.let{it in 1..(if(latestExtended)20 else 5)}==true)
    }
    fun validAction(a:JSONObject):Boolean {
        if(!validScope(a)||id(a.opt("entryId"))==null)return false
        val keys=a.keys().asSequence().toSet()
        return when(a.opt("operation")){
            "edit"->keys==identity+setOf("entryId","operation","format","raw")&&CherryEntryDraft.validAction(base(a).put("format",a.opt("format")).put("raw",a.opt("raw")))
            "delete"->keys==identity+setOf("entryId","operation")
            else->false
        }
    }
    private fun target(a:JSONObject)=DirectEntryScope(a.getString("agentId").toLong(),a.getString("customerId").toLong(),
        LocalDate.parse(a.getString("date")),DrawSession.valueOf(a.getString("session")),false)
    private fun matches(e:BetEntryWithLines,s:DirectEntryScope)=e.entry.agentId==s.agentId&&e.entry.customerId==s.customerId&&e.entry.drawDate==s.date&&e.entry.drawSession==s.session
    private fun rows(e:BetEntryWithLines)=e.lines.map{ExpandedBet(it.digit,it.amount)}.sortedBy{it.digit}.also{b->
        check(b.size in 1..100&&b.map{it.digit}.distinct().size==b.size&&b.all{it.digit.matches(Regex("[0-9]{2}"))&&it.amount>0})
    }
    private fun total(b:List<ExpandedBet>)=b.fold(0L){sum,v->Math.addExact(sum,v.amount)}
    private fun rowJson(b:List<ExpandedBet>)=JSONArray().also{a->b.forEach{a.put(JSONObject().put("digit",it.digit).put("amount",it.amount.toString()))}}
    private fun hash(values:List<String>):String {
        val h=MessageDigest.getInstance("SHA-256")
        values.forEach{v->val bytes=v.toByteArray(Charsets.UTF_8);h.update(ByteBuffer.allocate(4).putInt(bytes.size).array());h.update(bytes)}
        return h.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    internal fun beforeHash(e:BetEntryWithLines):String {
        val x=e.entry
        return hash(listOf(x.id.toString(),x.agentId.toString(),x.customerId.toString(),x.drawDate.toString(),x.drawSession.name,
            x.sourceText,x.inputFormat,x.payoutRate.toString(),x.commissionRateBasisPoints.toString(),x.commissionAmount.toString(),
            x.createdAt.toString(),x.updatedAt.toString())+e.lines.sortedBy{it.digit}.flatMap{listOf(it.id.toString(),it.betEntryId.toString(),it.digit,it.amount.toString())})
    }
    internal suspend fun scopedRecords(container:AppContainer,agentId:Long,customerId:Long,date:LocalDate,session:DrawSession):List<BetEntryWithLines> =
        container.database.betDao().getEntriesForCustomerDraw(customerId,date,session)
            .filter{it.entry.agentId==agentId&&it.entry.customerId==customerId&&it.entry.drawDate==date&&it.entry.drawSession==session}
            .sortedBy{it.entry.id}.also{check(it.size<=1000)}
    internal fun scopeSnapshot(key:String,agentId:Long,customerId:Long,date:LocalDate,session:DrawSession,records:List<BetEntryWithLines>):String {
        require(key.isNotBlank())
        return hash(listOf(key,agentId.toString(),customerId.toString(),date.toString(),session.name)+records.map(::beforeHash))
    }
    suspend fun read(container:AppContainer,a:JSONObject,evidence:MutableMap<Long,String>?=null,recorded:Boolean=false,snapshotKey:String?=null,latestExtended:Boolean=false):JSONObject=container.database.withTransaction {
        require(validRead(a,recorded,latestExtended));val s=target(a)
        val out=base(a).put("scope",readScope).put("status","ok")
        val requested=id(a.opt("entryId"));val after=id(a.opt("afterId"))
        val agent=container.agents.get(s.agentId);val customer=container.customers.get(s.customerId)
        val all=if(recorded){
            check(agent!=null&&customer!=null&&!snapshotKey.isNullOrBlank())
            val full=scopedRecords(container,s.agentId,s.customerId,s.date,s.session)
            val fingerprint=scopeSnapshot(checkNotNull(snapshotKey),s.agentId,s.customerId,s.date,s.session,full)
            val selection=if(a.has("latestCount"))full.takeLast(a.getInt("latestCount")) else full
            if(after!=null)check(a.getString("snapshot")==fingerprint&&selection.any{it.entry.id==after})
            out.put("snapshot",fingerprint)
            selection.filter{(requested==null||it.entry.id==requested)&&(after==null||it.entry.id>after)}
        }else if(agent==null||customer?.agentId!=s.agentId)emptyList() else if(requested!=null)
            listOfNotNull(container.bets.getEntry(requested)).filter{matches(it,s)}
        else container.database.betDao().getEntriesForCustomerDraw(s.customerId,s.date,s.session)
            .filter{matches(it,s)&&(after==null||it.entry.id>after)}.sortedBy{it.entry.id}
        // Saved-entry UI sorts by descending ID. Return selected IDs ascending.
        val latest=a.optInt("latestCount",0)
        val selected=if(latest>0)all.takeLast(latest) else all
        val page=selected.take(5)
        val entries=JSONArray()
        page.forEach{e->
            val b=rows(e);val visible=if(requested!=null)b else b.take(12)
            entries.put(JSONObject().put("entryId",e.entry.id.toString()).put("total",total(b).toString())
                .put("rowCount",b.size).put("rows",rowJson(visible)))
        }
        // Only successful candidate rows create local evidence, not model-supplied IDs.
        if(customer?.agentId==s.agentId)page.forEach{e->evidence?.set(e.entry.id,beforeHash(e))}
        out.put("count",selected.size).put("entries",entries)
            .put("nextAfterId",if(selected.size>page.size)page.last().entry.id.toString() else JSONObject.NULL)
    }

    private suspend fun isProtected(container:AppContainer,s:DirectEntryScope):Boolean {
        val now=LocalDateTime.now()
        val db=container.database
        return !DrawSchedule.isWeekday(s.date)||s.date.isBefore(now.toLocalDate())||
            (s.date==now.toLocalDate()&&!DrawSchedule.isSessionOpenForToday(s.session,now))||
            container.closedDays.isClosed(s.date)||container.winners.get(s.date,s.session)!=null||
            db.manualWinnerLockDao().get(s.date,s.session)!=null||
            db.settlementDao().get(s.agentId,s.date,s.session)!=null||
            db.customerCommissionRebateDao().get(s.agentId,s.customerId,s.date,s.session)!=null||
            db.customerRebateExportOperationDao().pending().any{it.customerId==s.customerId&&s.date>=it.rangeStart&&s.date<=it.rangeEnd}
    }
    suspend fun prepare(container:AppContainer,a:JSONObject):CherryPreparedEntry=container.database.withTransaction {
        require(validAction(a))
        val s=target(a);val operation=a.getString("operation");val eid=a.getString("entryId").toLong()
        val out=base(a).put("scope",scope).put("status","ok").put("entryId",eid.toString()).put("operation",operation)
        fun reject(issue:String)=CherryPreparedEntry(out.put("state","rejected").put("beforeTotal",JSONObject.NULL).put("afterTotal",JSONObject.NULL).put("issue",issue))
        val agent=container.agents.get(s.agentId);val customer=container.customers.get(s.customerId)
        val existing=container.bets.getEntry(eid)
        if(agent==null||customer==null||customer.agentId!=s.agentId||existing==null||!matches(existing,s))
            return@withTransaction reject("မူလစာရင်းနှင့် ဒိုင်၊ ထိုးသား၊ ရက်စွဲ၊ အချိန်ကို ပြန်စစ်ပါ။")
        if(isProtected(container,s))return@withTransaction reject("ပိတ်ပြီးသည့် သို့မဟုတ် ငွေစာရင်းချုပ်ထားသည့် စာရင်းကို မပြင်နိုင်ပါ။")
        val old=existing.entry;val oldBets=rows(existing);val oldTotal=total(oldBets)
        if(old.sourceText.toByteArray(Charsets.UTF_8).size>3200||old.payoutRate<=0||old.commissionRateBasisPoints !in 0..10000||old.commissionAmount<0)
            return@withTransaction reject("မူလစာရင်းကို App ထဲတွင် ကိုယ်တိုင်ပြန်စစ်ပါ။")
        val format=if(operation=="edit")QuickFormat.valueOf(a.getString("format")) else QuickFormat.MANUAL
        val raw=if(operation=="edit")a.getString("raw") else "delete"
        val newBets=if(operation=="edit"){
            val smart=BetExpansionEngine().smartExpand(raw,format)
            if(smart.hasErrors||smart.bets.isEmpty())return@withTransaction reject("ပြင်မည့်စာရင်းတွင် စာကြောင်းအမှားရှိပါသည်။")
            val parsed=BetParser().aggregate(smart.bets) as? ParseResult.Success?:return@withTransaction reject("ပြင်မည့်စာရင်းကို ပြန်စစ်ပါ။")
            parsed.bets.sortedBy{it.digit}
        }else emptyList()
        val newTotal=total(newBets)
        if(operation=="edit"){
            val at=container.bets.getAgentTotals(s.agentId,s.date,s.session).toMutableMap()
            val ct=container.bets.getCustomerTotals(s.customerId,s.date,s.session).toMutableMap()
            oldBets.forEach{b->at[b.digit]=Math.subtractExact(at[b.digit]?:0L,b.amount);ct[b.digit]=Math.subtractExact(ct[b.digit]?:0L,b.amount)}
            val checked=SessionScopedLimitValidator().validate(newBets,at,ct,
                container.agentLimits.get(s.agentId,s.date,s.session),container.limits.get(s.customerId,s.date,s.session),
                container.closedNumbers.getDigits(s.agentId,s.date,s.session),oldBets.associate{it.digit to it.amount})
            if(!checked.canConfirm)return@withTransaction CherryPreparedEntry(out.put("state","blocked")
                .put("beforeTotal",oldTotal.toString()).put("afterTotal",newTotal.toString()).put("issue","ပိတ်ဂဏန်း သို့မဟုတ် လက်ခံငွေ ကန့်သတ်ချက်ကို ပြန်စစ်ပါ။"))
        }
        val m=CherryMutationReview(operation,eid,beforeHash(existing),old.sourceText,old.inputFormat,oldBets,
            old.commissionAmount,if(operation=="edit")CommissionCalculator().calculate(newTotal,old.commissionRateBasisPoints) else 0L)
        val review=CherryEntryReview(UUID.randomUUID().toString(),s,DirectEntryDraft("cherry_ai_preview",raw,format,"cherry_ai"),
            DirectEntryReview(agent.name,customer.name,old.payoutRate,old.commissionRateBasisPoints,newBets,newTotal),mutation=m)
        CherryPreparedEntry(out.put("state","ready").put("beforeTotal",oldTotal.toString()).put("afterTotal",newTotal.toString()).put("issue",JSONObject.NULL),review)
    }
    fun action(review:CherryEntryReview):JSONObject {
        val s=review.target;val m=checkNotNull(review.mutation)
        return JSONObject().put("agentId",s.agentId.toString()).put("customerId",s.customerId.toString())
            .put("date",s.date.toString()).put("session",s.session.name).put("entryId",m.entryId.toString()).put("operation",m.operation).also{
                if(m.operation=="edit")it.put("format",review.draft.format.name).put("raw",review.draft.body)
            }
    }
    private fun receiptDigest(review:CherryEntryReview):String {
        val m=checkNotNull(review.mutation);require(!review.target.backdated&&review.additionalDrafts.isEmpty()&&review.terms.individualBets.isEmpty())
        require(UUID.fromString(review.requestId).toString()==review.requestId)
        require(validAction(action(review)))
        val t=review.terms
        val s=review.target
        return hash(listOf("mutation-v1",s.agentId.toString(),s.customerId.toString(),s.date.toString(),s.session.name,
            m.entryId.toString(),m.operation,review.draft.body,review.draft.format.name,m.beforeHash,m.beforeRaw,m.beforeFormat,
            m.beforeCommission.toString(),m.afterCommission.toString(),t.agentName,t.customerName,t.payoutRate.toString(),
            t.commissionRateBasisPoints.toString(),t.total.toString(),m.beforeBets.size.toString())+
            m.beforeBets.flatMap{listOf(it.digit,it.amount.toString())}+listOf(t.bets.size.toString())+
            t.bets.flatMap{listOf(it.digit,it.amount.toString())})
    }
    suspend fun readReceipt(container:AppContainer,review:CherryEntryReview):DirectBatchReceipt? {
        val digest=receiptDigest(review);val m=checkNotNull(review.mutation)
        val token="MUTATION:${review.requestId}"
        val prior=container.database.auditDao().directBatchReceipt(token)?:return null
        require(prior.action==token&&prior.entityId==m.entryId&&prior.detail==digest+"|"+m.entryId)
        return DirectBatchReceipt(listOf(m.entryId))
    }
    suspend fun confirm(container:AppContainer,review:CherryEntryReview):DirectBatchReceipt=container.database.withTransaction {
        val digest=receiptDigest(review)
        val m=checkNotNull(review.mutation);val a=action(review);val t=review.terms
        val token="MUTATION:${review.requestId}"
        val db=container.database
        readReceipt(container,review)?.let{return@withTransaction it}
        val fresh=prepare(container,a).review
        if(fresh==null||fresh.copy(requestId=review.requestId)!=review)throw DirectEntryReviewChangedException()
        val old=checkNotNull(container.bets.getEntry(m.entryId)).entry
        if(m.operation=="edit")container.bets.edit(old.copy(sourceText=review.draft.body),t.bets,review.draft.format)
        else container.bets.delete(old)
        container.audit.record("BET",m.entryId,if(m.operation=="edit")"UPDATE" else "DELETE",
            "${old.drawDate}/${old.drawSession.name}/direct:cherry_ai")
        db.auditDao().insert(AuditEventEntity(entityType="DIRECT_ENTRY_BATCH",entityId=m.entryId,action=token,detail=digest+"|"+m.entryId,createdAt=System.currentTimeMillis()))
        DirectBatchReceipt(listOf(m.entryId))
    }
}
