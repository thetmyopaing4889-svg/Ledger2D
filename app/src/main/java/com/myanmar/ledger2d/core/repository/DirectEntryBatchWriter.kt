package com.myanmar.ledger2d.core.repository

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.AuditEventEntity
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.security.MessageDigest
import java.nio.ByteBuffer

/** Each reviewed message is a separate draft; identifiers are never derived from display position. */
data class DirectEntryDraft(
    val id:String,
    val body:String,
    val format:QuickFormat=QuickFormat.MANUAL,
    val origin:String="manual",
)
data class DirectEntryScope(
    val agentId:Long,val customerId:Long,val date:LocalDate,val session:DrawSession,
    val backdated:Boolean,
)
enum class DirectDraftState { UNCHECKED, VALID, INVALID, CLOSED, OVER_LIMIT }
data class DirectBatchPreview(
    val parse:ParseResult,
    val validation:ValidationResult?=null,
    val states:Map<String,DirectDraftState> = emptyMap(),
    val issues:List<String> = emptyList(),
    val errorLines:Map<String,Set<Int>> = emptyMap(),
) {
    val canConfirm get()=parse is ParseResult.Success&&validation?.canConfirm==true&&
        issues.isEmpty()&&states.isNotEmpty()&&states.values.all{it==DirectDraftState.VALID}
}
data class DirectBatchReceipt(val ids:List<Long>)

/** The exact scope details and amounts shown to the owner before a reviewed save. */
data class DirectEntryReview(
    val agentName:String,val customerName:String,val payoutRate:Long,val commissionRateBasisPoints:Int,
    val bets:List<ExpandedBet>,val total:Long,
    val individualBets:List<List<ExpandedBet>> = emptyList(),
)
class DirectEntryReviewChangedException:IllegalStateException("စာရင်းအကြိုစစ်ဆေးချက် ပြောင်းလဲသွားပါပြီ။")

/**
 * Actual Room path. A request token is immutable for one save attempt and the
 * receipt is committed in the same transaction as all entries. No schema change.
 * Aggregate preview is advisory; save recomputes under the write transaction.
 */
class DirectEntryBatchWriter(private val container:AppContainer) {
    private val db=container.database
    private val engine=BetExpansionEngine()
    private data class Prepared(val preview:DirectBatchPreview,val individual:List<ParseResult.Success>)
    private fun failure(drafts:List<DirectEntryDraft>,message:String)=Prepared(
        DirectBatchPreview(ParseResult.Error(message),states=drafts.associate{it.id to DirectDraftState.INVALID},issues=listOf(message)),emptyList())
    private fun validDrafts(drafts:List<DirectEntryDraft>)=drafts.size in 1..200&&
        drafts.sumOf{it.body.length.toLong()}<=250000L&&drafts.map{it.id}.distinct().size==drafts.size&&
        drafts.all{it.id.matches(Regex("[A-Za-z0-9_-]{1,100}"))&&it.origin.length in 1..180&&
            it.origin.matches(Regex("[A-Za-z0-9_./:-]+"))}
    private suspend fun prepare(scope:DirectEntryScope,drafts:List<DirectEntryDraft>):Prepared {
        if(!validDrafts(drafts))return failure(drafts,"စာရင်းတစ်ခုချင်း ပြည့်စုံစွာ ထည့်ပါ။")
        val customer=container.customers.get(scope.customerId)
        if(scope.agentId<=0||customer?.agentId!=scope.agentId||container.agents.get(scope.agentId)==null)
            return failure(drafts,"ဒိုင်နှင့် ထိုးသား ပြန်စစ်ပါ။")
        val now=LocalDateTime.now()
        if(!DrawSchedule.isWeekday(scope.date)||container.closedDays.isClosed(scope.date))
            return failure(drafts,"ပိတ်ရက်တွင် စာရင်းမသွင်းနိုင်ပါ။")
        if(!scope.backdated&&(scope.date.isBefore(now.toLocalDate())||
                (scope.date==now.toLocalDate()&&!DrawSchedule.isSessionOpenForToday(scope.session,now))||
                container.winners.get(scope.date,scope.session)!=null))
            return failure(drafts,"နောက်ကြောင်းပြန်စာရင်းသွင်းခြင်း အတည်ပြုရန် လိုပါသည်။")
        val states=drafts.associate{it.id to DirectDraftState.UNCHECKED}.toMutableMap()
        val issues=mutableListOf<String>()
        val errorLines=mutableMapOf<String,Set<Int>>()
        val individual=mutableListOf<ParseResult.Success>()
        drafts.forEachIndexed{index,draft->
            val smart=engine.smartExpand(draft.body,draft.format)
            if(smart.hasErrors||smart.bets.isEmpty()){
                states[draft.id]=DirectDraftState.INVALID
                val errors=smart.lines.filter{it.result is ParseResult.Error}
                errorLines[draft.id]=errors.map{it.sourceLine}.toSet()
                if(errors.isEmpty())issues+="စာ ${index+1} • စာရင်းအမှား"
                else errors.distinctBy{it.sourceLine to (it.result as ParseResult.Error).message}.forEach{line->
                    issues+="စာ ${index+1} • စာကြောင်း ${line.sourceLine} • "+(line.result as ParseResult.Error).message
                }
            }else{
                individual+=ParseResult.Success(smart.bets,smart.total)
            }
        }
        if(issues.isNotEmpty())return Prepared(DirectBatchPreview(ParseResult.Error("စာရင်းအမှား ပြင်ပါ။"),states=states,issues=issues,errorLines=errorLines),emptyList())
        val combined=BetParser().aggregate(individual.flatMap{it.bets})
        if(combined !is ParseResult.Success)return failure(drafts,(combined as ParseResult.Error).message)
        val check=SessionScopedLimitValidator().validate(combined.bets,
            container.bets.getAgentTotals(scope.agentId,scope.date,scope.session),
            container.bets.getCustomerTotals(scope.customerId,scope.date,scope.session),
            container.agentLimits.get(scope.agentId,scope.date,scope.session),
            container.limits.get(scope.customerId,scope.date,scope.session),
            container.closedNumbers.getDigits(scope.agentId,scope.date,scope.session))
        val closed=check.rows.filter{it.isClosed}.map{it.digit}.toSet()
        val over=check.rows.filter{it.exceedsLimit}.map{it.digit}.toSet()
        drafts.forEachIndexed{index,draft->
            val digits=individual[index].bets.map{it.digit}
            states[draft.id]=when{
                digits.any{it in closed}->DirectDraftState.CLOSED
                digits.any{it in over}->DirectDraftState.OVER_LIMIT
                else->DirectDraftState.VALID
            }
        }
        return Prepared(DirectBatchPreview(combined,check,states),individual)
    }
    suspend fun preview(scope:DirectEntryScope,drafts:List<DirectEntryDraft>):DirectBatchPreview =
        db.withTransaction{prepare(scope,drafts).preview}

    /** Same native parser/validator snapshot, including the individual message allocations. */
    suspend fun previewReviewedBatch(scope:DirectEntryScope,drafts:List<DirectEntryDraft>):Pair<DirectBatchPreview,List<ParseResult.Success>> =
        db.withTransaction{prepare(scope,drafts).let{it.preview to it.individual}}

    private fun fingerprint(scope:DirectEntryScope,drafts:List<DirectEntryDraft>,review:DirectEntryReview?):String {
        val hash=MessageDigest.getInstance("SHA-256")
        fun add(value:String){
            val bytes=value.toByteArray(Charsets.UTF_8)
            hash.update(ByteBuffer.allocate(4).putInt(bytes.size).array());hash.update(bytes)
        }
        add(scope.agentId.toString());add(scope.customerId.toString());add(scope.date.toString())
        add(scope.session.name);add(scope.backdated.toString())
        drafts.forEach{add(it.id);add(it.body);add(it.format.name);add(it.origin)}
        // Preserve the legacy fingerprint byte-for-byte. Reviewed saves bind the
        // exact displayed identity, financial terms and expanded rows as well.
        if(review!=null){
            add("review-v1");add(review.agentName);add(review.customerName)
            add(review.payoutRate.toString());add(review.commissionRateBasisPoints.toString())
            add(review.total.toString());review.bets.forEach{add(it.digit);add(it.amount.toString())}
            if(review.individualBets.isNotEmpty()){
                add("review-batch-v1");add(review.individualBets.size.toString())
                review.individualBets.forEach{rows->add(rows.size.toString());rows.forEach{add(it.digit);add(it.amount.toString())}}
            }
        }
        return hash.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
    }

    suspend fun confirm(requestId:String,scope:DirectEntryScope,drafts:List<DirectEntryDraft>):DirectBatchReceipt =
        confirmInternal(requestId,scope,drafts,null)

    /** Locally approved, immutable single draft. Revalidation and receipt are atomic. */
    suspend fun confirmReviewed(requestId:String,scope:DirectEntryScope,draft:DirectEntryDraft,review:DirectEntryReview):DirectBatchReceipt {
        require(!scope.backdated&&draft.origin=="cherry_ai"&&review.individualBets.isEmpty())
        return confirmInternal(requestId,scope,listOf(draft),review.copy(bets=review.bets.toList()))
    }

    /** Atomic same-scope multi-message save; bind both aggregate and individual allocations. */
    suspend fun confirmReviewedBatch(requestId:String,scope:DirectEntryScope,drafts:List<DirectEntryDraft>,review:DirectEntryReview):DirectBatchReceipt {
        require(!scope.backdated&&drafts.size in 2..6&&drafts.all{it.origin=="cherry_ai"}&&review.individualBets.size==drafts.size)
        return confirmInternal(requestId,scope,drafts,review.copy(bets=review.bets.toList(),
            individualBets=review.individualBets.map{it.toList()}))
    }

    /** Historical receipt lookup only. Never calls prepare, confirm or another writer. */
    suspend fun readReviewedReceipt(requestId:String,scope:DirectEntryScope,drafts:List<DirectEntryDraft>,review:DirectEntryReview):DirectBatchReceipt? {
        require(!scope.backdated&&drafts.all{it.origin=="cherry_ai"}&&
            (drafts.size==1&&review.individualBets.isEmpty()||drafts.size in 2..6&&review.individualBets.size==drafts.size))
        require(requestId.matches(Regex("[A-Za-z0-9_-]{1,100}"))&&validDrafts(drafts))
        return findReceipt("CREATE:$requestId",fingerprint(scope,drafts,review),drafts.size)
    }
    private suspend fun findReceipt(action:String,digest:String,count:Int):DirectBatchReceipt? {
        val prior=db.auditDao().directBatchReceipt(action)?:return null
        val parts=prior.detail.split("|",limit=2)
        require(parts.size==2&&parts[0]==digest){"စာရင်းအတည်ပြုချက် မတူပါ။"}
        val ids=parts[1].split(",").map{it.toLong()}
        require(ids.size==count&&ids.distinct().size==count&&ids.all{it>0}&&prior.entityId==ids.first()&&prior.action==action)
        return DirectBatchReceipt(ids)
    }

    private suspend fun confirmInternal(requestId:String,scope:DirectEntryScope,drafts:List<DirectEntryDraft>,review:DirectEntryReview?):DirectBatchReceipt {
        require(requestId.matches(Regex("[A-Za-z0-9_-]{1,100}")))
        require(validDrafts(drafts))
        val frozen=drafts.toList()
        val digest=fingerprint(scope,frozen,review)
        val action="CREATE:$requestId"
        return db.withTransaction {
            findReceipt(action,digest,frozen.size)?.let{return@withTransaction it}
            val prepared=prepare(scope,frozen)
            if(review!=null){
                val agent=container.agents.get(scope.agentId)
                val customer=container.customers.get(scope.customerId)
                val parsed=prepared.preview.parse as? ParseResult.Success
                if(!prepared.preview.canConfirm||parsed==null||agent==null||customer==null||
                    customer.agentId!=scope.agentId||agent.name!=review.agentName||customer.name!=review.customerName||
                    container.agents.rateForDraw(scope.agentId,scope.date,scope.session)!=review.payoutRate||
                    container.commissions.rateForDraw(scope.customerId,scope.date,scope.session)!=review.commissionRateBasisPoints||
                    parsed.total!=review.total||parsed.bets.sortedBy{it.digit}!=review.bets||
                    (review.individualBets.isNotEmpty()&&prepared.individual.map{it.bets.sortedBy{bet->bet.digit}}!=review.individualBets))
                    throw DirectEntryReviewChangedException()
            }
            require(prepared.preview.canConfirm){"စာရင်းအားလုံးကို ပြန်စစ်ပါ။"}
            val ids=frozen.mapIndexed{index,draft->
                val id=container.bets.confirm(scope.customerId,scope.agentId,scope.date,scope.session,
                    draft.body,draft.format,prepared.individual[index].bets)
                container.audit.record("BET",id,"CREATE",
                    "${scope.date}/${scope.session.name}/direct:${draft.origin}")
                id
            }
            db.auditDao().insert(AuditEventEntity(entityType="DIRECT_ENTRY_BATCH",entityId=ids.first(),
                action=action,detail=digest+"|"+ids.joinToString(","),createdAt=System.currentTimeMillis()))
            DirectBatchReceipt(ids)
        }
    }
}
