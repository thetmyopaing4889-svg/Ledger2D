package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.ParseResult
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.domain.QuickFormat
import com.myanmar.ledger2d.core.repository.DirectEntryBatchWriter
import com.myanmar.ledger2d.core.repository.DirectEntryDraft
import com.myanmar.ledger2d.core.repository.DirectEntryScope
import com.myanmar.ledger2d.core.repository.DirectEntryReview
import java.util.UUID
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/** Local-only immutable review. The request ID is random and never crosses the gateway. */
internal data class CherryEntryReview(
    val requestId:String,val target:DirectEntryScope,val draft:DirectEntryDraft,val terms:DirectEntryReview,
    val additionalDrafts:List<DirectEntryDraft> = emptyList(),
    val mutation:CherryMutationReview?=null,
){
    val drafts get()=listOf(draft)+additionalDrafts
}
internal data class CherryPreparedEntry(val response:JSONObject,val review:CherryEntryReview?=null)

/** The gateway receives only the v9 preview; the phone alone retains the review. */
internal object CherryEntryDraft {
    const val scope="entry_draft"
    private val identity=listOf("agentId","customerId","date","session","format")
    private val formats=setOf("MANUAL","POWER","ASTROLOGY","DOUBLES","SIBLINGS","COMBINATION",
        "COMBINATION_DOUBLES","ROUND","HEAD","TAIL","EVEN_ODD","ODD_EVEN","EVEN_EVEN","ODD_ODD")
    private fun id(v:Any?)=(v as? String)?.takeIf{it.matches(Regex("[1-9][0-9]{0,18}"))}?.toLongOrNull()
    private fun date(v:Any?)=(v as? String)?.takeIf{it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))&&!it.startsWith("0000")}
        ?.let{runCatching{LocalDate.parse(it)}.getOrNull()}
    fun validAction(a:JSONObject):Boolean {
        val raw=a.opt("raw") as? String ?: return false
        return a.keys().asSequence().toSet()==(identity+"raw").toSet()&&
            id(a.opt("agentId"))!=null&&id(a.opt("customerId"))!=null&&date(a.opt("date"))!=null&&
            a.opt("session") in setOf("MORNING","EVENING")&&a.opt("format") in formats&&
            raw.isNotBlank()&&raw.toByteArray(Charsets.UTF_8).size<=1200&&
            raw.split(Regex("\\r\\n|\\r|\\n")).size<=20&&
            raw.none{it.code in 0..8||it.code in 11..12||it.code in 14..31||it.code==127}
    }
    suspend fun read(container:AppContainer,a:JSONObject):JSONObject = prepare(container,a).response

    suspend fun prepare(container:AppContainer,a:JSONObject):CherryPreparedEntry = container.database.withTransaction {
        require(validAction(a))
        val draft=DirectEntryDraft("cherry_ai_preview",a.getString("raw"),QuickFormat.valueOf(a.getString("format")),origin="cherry_ai")
        val target=DirectEntryScope(checkNotNull(id(a.opt("agentId"))),checkNotNull(id(a.opt("customerId"))),
            checkNotNull(date(a.opt("date"))),DrawSession.valueOf(a.getString("session")),backdated=false)
        val preview=DirectEntryBatchWriter(container).preview(target,listOf(draft))
        val out=JSONObject().put("scope",scope).put("status","ok")
        identity.forEach{out.put(it,a.getString(it))}
        val parsed=preview.parse
        if(parsed is ParseResult.Error){
            val issue=(preview.issues.firstOrNull()?:parsed.message).takeIf{it.isNotBlank()&&it.toByteArray(Charsets.UTF_8).size<=400}
                ?: "စာရင်းကို ပြန်စစ်ပါ။"
            return@withTransaction CherryPreparedEntry(out.put("state","rejected").put("rows",JSONArray()).put("total",JSONObject.NULL).put("issue",issue))
        }
        check(parsed is ParseResult.Success)
        val checked=checkNotNull(preview.validation).rows.associateBy{it.digit}
        val rows=JSONArray()
        var total=0L
        var blocked=false
        val bets=parsed.bets.sortedBy{it.digit}
        check(bets.isNotEmpty()&&bets.size<=100&&bets.map{it.digit}.distinct().size==bets.size&&checked.keys==bets.map{it.digit}.toSet())
        for(bet in bets){
            check(bet.digit.matches(Regex("[0-9]{2}"))&&bet.amount>0)
            val row=checkNotNull(checked[bet.digit])
            total=Math.addExact(total,bet.amount)
            blocked=blocked||row.isClosed||row.exceedsLimit
            rows.put(JSONObject().put("digit",bet.digit).put("amount",bet.amount.toString())
                .put("isClosed",row.isClosed).put("exceedsLimit",row.exceedsLimit))
        }
        check(total==parsed.total&&preview.canConfirm==!blocked)
        val response=out.put("state",if(blocked)"blocked" else "ready").put("rows",rows).put("total",total.toString()).put("issue",JSONObject.NULL)
        val review=if(preview.canConfirm){
            val agent=checkNotNull(container.agents.get(target.agentId))
            val customer=checkNotNull(container.customers.get(target.customerId))
            check(customer.agentId==agent.id)
            CherryEntryReview(UUID.randomUUID().toString(),target,draft,
                DirectEntryReview(agent.name,customer.name,
                    checkNotNull(container.agents.rateForDraw(target.agentId,target.date,target.session)),
                    checkNotNull(container.commissions.rateForDraw(target.customerId,target.date,target.session)),
                    bets.toList(),total))
        }else null
        CherryPreparedEntry(response,review)
    }
    fun state(result:JSONObject):String?=if(result.optString("scope") in setOf(scope,CherryEntryBatch.scope,CherryEntryMutation.scope)&&result.optString("status")=="ok")
        result.optString("state").takeIf{it in setOf("ready","blocked","rejected")} else null
}
