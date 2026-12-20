package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.DigitViewFilter
import com.myanmar.ledger2d.core.domain.DigitViewSelector
import com.myanmar.ledger2d.core.domain.DigitViewSort
import com.myanmar.ledger2d.core.model.DrawSession
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Exact display-only CustomerDigitViewsWorkspace data; one saved draw, no mutations. */
internal object CherryCustomerDigitView {
    const val view="CUSTOMER_DIGIT_VIEW"
    fun valid(a:JSONObject):Boolean {
        val keys=setOf("view","agentId","date","session","digitFilter","digitSort")+
            (if(a.has("customerId"))setOf("customerId")else emptySet())+
            (if(a.has("digitSearch"))setOf("digitSearch")else emptySet())
        if(a.keys().asSequence().toSet()!=keys||a.opt("view")!=view||a.opt("session") !in setOf("MORNING","EVENING")||
            DigitViewFilter.values().none{it.name==a.opt("digitFilter")}||DigitViewSort.values().none{it.name==a.opt("digitSort")})return false
        if(a.has("digitSearch")&&(a.opt("digitSearch") as? String)?.matches(Regex("[0-9၀-၉]{1,2}"))!=true)return false
        val i=CherryDashboardRead.identityAction(a)
        return if(a.has("customerId"))CherryCustomerStatement.validAction(i.put("customerId",a.opt("customerId")))
            else CherryAgentReport.validAction(i.put("view","REPORT"))
    }

    suspend fun describe(c:AppContainer,a:JSONObject):String? {
        if(!valid(a))return null
        val agent=c.agents.get(a.getString("agentId").toLong())?:return null
        val customer=if(a.has("customerId"))c.customers.get(a.getString("customerId").toLong())?:return null else null
        if(customer!=null&&customer.agentId!=agent.id)return null
        val scope=if(customer==null)"ဒိုင်မှတ်တမ်းတင်စာရင်းစုစုပေါင်း" else "ထိုးသား ${customer.name} (#${customer.id}) · ဒိုင်အားလုံးတွင် မှတ်တမ်းတင်ထားသောစာရင်း"
        val session=if(a.getString("session")=="MORNING")"မနက်ပွဲ" else "ညနေပွဲ"
        return "ဒိုင် ${agent.name} (#${agent.id})\n$scope\n${a.getString("date")} · $session\nဂဏန်းစာရင်း · ${a.getString("digitFilter")} · ${a.getString("digitSort")} · ${a.optString("digitSearch","အားလုံး")}"
    }

    /** Called inside the dashboard's existing read transaction. */
    suspend fun read(c:AppContainer,a:JSONObject):JSONObject {
        checkNotNull(describe(c,a))
        val aid=a.getString("agentId").toLong()
        val cid=if(a.has("customerId"))a.getString("customerId").toLong()else null
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"))
        val amounts=if(cid==null)c.bets.getAgentTotals(aid,date,session) else c.bets.getCustomerTotals(cid,date,session)
        require(amounts.size<=100&&amounts.all{(d,v)->d.matches(Regex("[0-9]{2}"))&&v>=0})
        val agent=c.agentLimits.get(aid,date,session)
        val customer=cid?.let{c.limits.get(it,date,session)}
        val closed=c.closedNumbers.getDigits(aid,date,session)
        val winner=c.winners.get(date,session)?.digit
        val special=agent.specialLimits.keys+(customer?.specialLimits?.keys?:emptySet())
        val selected=DigitViewSelector.select(amounts,DigitViewFilter.valueOf(a.getString("digitFilter")),
            DigitViewSort.valueOf(a.getString("digitSort")),a.optString("digitSearch",""))
        val rows=selected.map{row->
            val limit=DigitViewSelector.effectiveLimit(row.digit,agent.allLimit,agent.specialLimits,
                customer?.allLimit,customer?.specialLimits?:emptyMap(),aggregate=cid==null)
            JSONObject().put("digit",row.digit).put("stake",row.stake.toString())
                .put("limit",limit?.toString()?:JSONObject.NULL)
                .put("percentUsed",DigitViewSelector.percentUsed(row.stake,limit)?:JSONObject.NULL)
                .put("special",row.digit in special).put("closed",row.digit in closed).put("winner",row.digit==winner)
        }
        val staked=amounts.count{it.value>0L}
        return JSONObject().put("scope",CherryDashboardRead.scope).put("status","ok").put("action",a)
            .put("observedAt",System.currentTimeMillis()).put("scopeKind",if(cid==null)"RECORDED_AGENT" else "CUSTOMER_ALL_RECORDED_AGENTS")
            .put("totalStake",amounts.values.fold(0L,Math::addExact).toString()).put("stakedCount",staked)
            .put("emptyCount",100-staked).put("savedWinner",winner?:JSONObject.NULL).put("rows",JSONArray(rows))
    }
}
