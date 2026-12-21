package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.CustomerRiskPlanner
import com.myanmar.ledger2d.core.domain.RiskHedgePlan
import com.myanmar.ledger2d.core.domain.RiskSnapshot
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.feature.main.CustomerRiskReadSource
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** The app's exact native scenario engine; summary only, no executed ticket or prediction. */
internal object CherryQuickReview {
    private fun snapshot(s:RiskSnapshot)=JSONObject()
        .put("stake",s.totalStake.toString()).put("covered",s.coveredDigits)
        .put("profitCount",s.profitableDigits).put("lossCount",s.losingDigits)
        .put("equalCount",s.breakEvenDigits).put("best",s.bestProfit.toString())
        .put("worst",s.worstProfit.toString()).put("worstLoss",s.worstLoss.toString())
        .put("riskDigits",JSONArray(s.riskDigits))
    private fun plan(p:RiskHedgePlan)=JSONObject().put("id",p.id)
        .put("upstreamTotal",p.upstreamTotal.toString()).put("keptCash",p.keptCash.toString())
        .put("best",p.bestProfit.toString()).put("worst",p.worstProfit.toString())
        .put("worstLoss",p.worstLoss.toString()).put("profitCount",p.profitableDigits)
        .put("lossCount",p.losingDigits).put("equalCount",p.breakEvenDigits)
        .put("hedgeCount",p.hedges.size)
    const val planView="QUICK_REVIEW_PLAN"
    const val warningPage="CUSTOMER_LIMIT_WARNING_PAGE"
    val planIds=setOf("low","balance","middle","growth","guaranteed","budget")
    val detailViews=setOf("QUICK_REVIEW_ALL_AGENTS","QUICK_REVIEW_DETAIL","CUSTOMER_LIMIT_WARNINGS",planView,warningPage)
    suspend fun detail(container:AppContainer,aid:Long,cid:Long?,date:LocalDate,session:DrawSession,a:JSONObject,out:JSONObject,snapshotKey:String?){
        val reader=CustomerRiskReadSource(container)
        if(cid!=null)check(container.customers.get(cid)?.agentId==aid)
        if(a.getString("view") in setOf("CUSTOMER_LIMIT_WARNINGS",warningPage)){
            val members=if(cid==null)container.customers.getForAgent(aid) else listOf(checkNotNull(container.customers.get(cid)))
            require(members.size<=100)
            val warnings=if(cid==null)reader.customerLimitWarnings(aid,date,session) else {
                val customer=members.single()
                listOfNotNull(com.myanmar.ledger2d.core.domain.CustomerLimitWarningCalculator.inspect(
                    customer.id,customer.name,container.bets.getCustomerTotals(cid,date,session),reader.effectiveLimits(aid,cid,date,session)))
            }
            val rows=warnings.map{w->JSONObject().put("id",w.customerId.toString()).put("name",w.name)
                .put("warning",JSONArray(w.warningDigits)).put("near",JSONArray(w.nearDigits)).put("full",JSONArray(w.fullDigits))}
            out.put("scopeKind","CURRENT_CUSTOMERS_ALL_RECORDED_AGENTS").put("memberCount",members.size)
            if(a.getString("view")==warningPage){
                require(!snapshotKey.isNullOrBlank())
                val identity=JSONObject().apply{a.keys().asSequence().filter{it!="offset"&&it!="snapshot"}.sorted().forEach{put(it,a.get(it))}}
                val digest=java.security.MessageDigest.getInstance("SHA-256").digest(
                    (snapshotKey+":"+identity+":"+members.size+":"+JSONArray(rows)).toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
                val offset=a.optInt("offset",0)
                if(a.has("offset"))check(a.getString("snapshot")==digest&&offset<rows.size)
                out.put("rowCount",rows.size).put("rows",JSONArray(rows.drop(offset).take(5)))
                    .put("snapshot",digest).put("nextOffset",if(offset+5<rows.size)offset+5 else JSONObject.NULL)
            }else{
                require(rows.size<=20)
                out.put("rows",JSONArray(rows))
            }
            return
        }
        val allAgents=a.getString("view")=="QUICK_REVIEW_ALL_AGENTS"
        if(allAgents)require(cid!=null)
        if(cid!=null){
            val recorded=container.bets.observeCustomerEntries(cid,date,session).first().map{it.entry.agentId}.toSet()
            if(allAgents){
                out.put("recordedAgentCount",recorded.size).put("includesOtherAgents",recorded.any{it!=aid})
            }else check(recorded.all{it==aid})
        }
        val source=if(cid==null)reader.aggregateAnalysis(aid,date,session) else reader.analysis(cid,date,session)
        if(a.getString("view")==planView){
            val rate=container.agents.rateForDraw(aid,date,session)?:0L
            val rates=reader.analysisSavedPayoutRates(aid,cid?:-1L,date,session)
            require(rate>=0&&rates.size<=100&&rates.all{it>=0})
            val planner=CustomerRiskPlanner(hedgeStep=50L)
            val decision=planner.calculate(source,rate)
            val id=a.getString("planId")
            val picked=when(id){
                "budget"->planner.planForLossBudget(source,rate,a.getString("lossBudget").toLong())
                "guaranteed"->decision.guaranteedPlan
                else->decision.plans.firstOrNull{it.id==id}
            }
            out.put("scopeKind",if(cid==null)"RECORDED_AGENT" else "CURRENT_CUSTOMER_RECORDED_AGENT")
                .put("baseline",snapshot(decision.baseline)).put("currentRate",rate.toString())
                .put("savedRates",JSONArray(rates.map{it.toString()}))
                .put("savedWinner",container.winners.get(date,session)?.digit?:JSONObject.NULL)
                .put("selectedPlan",picked?.let{p->plan(p).put("balanceRatio",p.balanceRatioLabel)
                    .put("rows",JSONArray(p.hedges.sortedBy{it.digit}.map{h->JSONObject()
                        .put("digit",h.digit).put("amount",h.amount.toString()).put("originalStake",h.originalStake.toString())}))}?:JSONObject.NULL)
            return
        }
        val selected=if(a.has("digit"))source.scenarios.filter{it.digit==a.getString("digit")} else source.scenarios
        require(selected.size==if(a.has("digit"))1 else 100)
        out.put("scopeKind",if(allAgents)"CURRENT_CUSTOMER_ALL_RECORDED_AGENTS" else if(cid==null)"RECORDED_AGENT" else "CURRENT_CUSTOMER_RECORDED_AGENT")
            .put("summary",JSONObject().put("stake",source.totalBet.toString()).put("distinct",source.distinctDigits)
                .put("limited",source.limitedDigits).put("warning",source.warningDigits).put("near",source.nearDigits).put("full",source.fullDigits))
            .put("rows",JSONArray(selected.map{d->JSONObject().put("digit",d.digit).put("stake",d.stake.toString())
                .put("payout",d.payout.toString()).put("profitLoss",d.profitLoss.toString())
                .put("limit",d.limit?.toString()?:JSONObject.NULL).put("percentUsed",d.percentUsed?:JSONObject.NULL)
                .put("closed",d.closed).put("reject",d.digit in source.rejectDigits)}))
    }
    suspend fun read(container:AppContainer,aid:Long,cid:Long?,date:LocalDate,session:DrawSession,a:JSONObject,out:JSONObject){
        // Original specific-customer calculator is customer-wide. Refuse a mixed recorded-agent draw.
        if(cid!=null){
            check(container.customers.get(cid)?.agentId==aid)
            check(container.bets.observeCustomerEntries(cid,date,session).first().all{it.entry.agentId==aid})
        }
        val reader=CustomerRiskReadSource(container)
        val source=if(cid==null)reader.aggregateAnalysis(aid,date,session) else reader.analysis(cid,date,session)
        val rate=container.agents.rateForDraw(aid,date,session)?:0L
        val rates=reader.analysisSavedPayoutRates(aid,cid?:-1L,date,session)
        require(rates.size<=100&&rates.all{it>=0}&&rate>=0)
        val planner=CustomerRiskPlanner(hedgeStep=50L)
        val decision=planner.calculate(source,rate)
        val budget=if(a.has("lossBudget"))a.getString("lossBudget").toLong() else null
        val budgetPlan=budget?.let{planner.planForLossBudget(source,rate,it)}
        out.put("baseline",snapshot(decision.baseline)).put("currentRate",rate.toString())
            .put("savedRates",JSONArray(rates.map{it.toString()}))
            .put("missingRate",decision.missingHedgeRate)
            .put("alreadyGuaranteed",decision.alreadyGuaranteed)
            .put("plans",JSONArray(decision.plans.map(::plan)))
            .put("guaranteed",decision.guaranteedPlan?.let(::plan)?:JSONObject.NULL)
            .put("budgetPlan",budgetPlan?.let(::plan)?:JSONObject.NULL)
    }
}
