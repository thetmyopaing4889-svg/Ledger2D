package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.ParseResult
import com.myanmar.ledger2d.core.domain.QuickFormat
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.DirectEntryBatchWriter
import com.myanmar.ledger2d.core.repository.DirectEntryDraft
import com.myanmar.ledger2d.core.repository.DirectEntryReview
import com.myanmar.ledger2d.core.repository.DirectEntryScope
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** One atomic native review for multiple messages in one exact scope. */
internal object CherryEntryBatch {
    const val scope="entry_batch"
    private val identity=listOf("agentId","customerId","date","session")
    private fun single(a:JSONObject,d:JSONObject)=JSONObject().also{out->
        identity.forEach{out.put(it,a.opt(it))}
        out.put("format",d.opt("format")).put("raw",d.opt("raw"))
    }
    fun validAction(a:JSONObject):Boolean {
        if(a.keys().asSequence().toSet()!=(identity+"drafts").toSet())return false
        val drafts=a.optJSONArray("drafts")?:return false
        if(drafts.length() !in 2..6||a.toString().toByteArray(Charsets.UTF_8).size>4200)return false
        var bytes=0
        for(i in 0 until drafts.length()){
            val d=drafts.optJSONObject(i)?:return false
            if(d.keys().asSequence().toSet()!=setOf("format","raw")||!CherryEntryDraft.validAction(single(a,d)))return false
            bytes+=d.getString("raw").toByteArray(Charsets.UTF_8).size
        }
        return bytes<=3200
    }
    suspend fun prepare(container:AppContainer,a:JSONObject):CherryPreparedEntry=container.database.withTransaction{
        require(validAction(a))
        val target=DirectEntryScope(a.getString("agentId").toLong(),a.getString("customerId").toLong(),
            LocalDate.parse(a.getString("date")),DrawSession.valueOf(a.getString("session")),false)
        val inputs=a.getJSONArray("drafts")
        val drafts=(0 until inputs.length()).map{i->
            val d=inputs.getJSONObject(i)
            DirectEntryDraft("cherry_ai_batch_${i+1}",d.getString("raw"),QuickFormat.valueOf(d.getString("format")),"cherry_ai")
        }
        val (preview,individual)=DirectEntryBatchWriter(container).previewReviewedBatch(target,drafts)
        val out=JSONObject().put("scope",scope).put("status","ok")
        identity.forEach{out.put(it,a.getString(it))}
        val parsed=preview.parse
        if(parsed is ParseResult.Error){
            val issue=(preview.issues.firstOrNull()?:parsed.message).takeIf{it.isNotBlank()&&it.toByteArray(Charsets.UTF_8).size<=400}
                ?:"စာရင်းအားလုံးကို ပြန်စစ်ပါ။"
            return@withTransaction CherryPreparedEntry(out.put("state","rejected").put("rows",JSONArray())
                .put("total",JSONObject.NULL).put("issue",issue).put("draftTotals",JSONArray()))
        }
        check(parsed is ParseResult.Success&&individual.size==drafts.size)
        val checked=checkNotNull(preview.validation).rows.associateBy{it.digit}
        val bets=parsed.bets.sortedBy{it.digit}
        check(bets.isNotEmpty()&&bets.size<=100&&bets.map{it.digit}.distinct().size==bets.size&&checked.keys==bets.map{it.digit}.toSet())
        val rows=JSONArray()
        var total=0L
        var blocked=false
        bets.forEach{bet->
            check(bet.digit.matches(Regex("[0-9]{2}"))&&bet.amount>0)
            total=Math.addExact(total,bet.amount)
            val row=checkNotNull(checked[bet.digit])
            blocked=blocked||row.isClosed||row.exceedsLimit
            rows.put(JSONObject().put("digit",bet.digit).put("amount",bet.amount.toString()).put("isClosed",row.isClosed).put("exceedsLimit",row.exceedsLimit))
        }
        val individualRows=individual.map{it.bets.sortedBy{b->b.digit}}
        val totals=JSONArray()
        var sum=0L
        individual.forEachIndexed{i,result->
            val group=individualRows[i]
            check(group.isNotEmpty()&&group.size<=100&&group.map{it.digit}.distinct().size==group.size)
            val groupTotal=group.fold(0L){acc,b->check(b.digit.matches(Regex("[0-9]{2}"))&&b.amount>0);Math.addExact(acc,b.amount)}
            check(groupTotal==result.total)
            sum=Math.addExact(sum,groupTotal);totals.put(groupTotal.toString())
        }
        check(total==parsed.total&&sum==total&&preview.canConfirm==!blocked)
        val response=out.put("state",if(blocked)"blocked" else "ready").put("rows",rows).put("total",total.toString())
            .put("issue",JSONObject.NULL).put("draftTotals",totals)
        val review=if(preview.canConfirm){
            val agent=checkNotNull(container.agents.get(target.agentId))
            val customer=checkNotNull(container.customers.get(target.customerId))
            check(customer.agentId==agent.id)
            CherryEntryReview(UUID.randomUUID().toString(),target,drafts.first(),
                DirectEntryReview(agent.name,customer.name,
                    checkNotNull(container.agents.rateForDraw(target.agentId,target.date,target.session)),
                    checkNotNull(container.commissions.rateForDraw(target.customerId,target.date,target.session)),
                    bets,total,individualRows),drafts.drop(1))
        }else null
        CherryPreparedEntry(response,review)
    }
}
