package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.DrawCalculation
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.feature.main.DrawFinancialReadSource
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/** Existing Customer Report workspace. Not the recorded-pair statement or settlement. */
internal object CherryCustomerWorkspaceReport {
    val views=setOf("CUSTOMER_DRAW_REPORT","CUSTOMER_WEEK_REPORT")
    fun valid(a:JSONObject):Boolean {
        if(a.opt("view") !in views||a.opt("reportMode") !in setOf("BEFORE","AFTER"))return false
        val daily=a.opt("view")=="CUSTOMER_DRAW_REPORT"
        val fields=setOf("view","agentId","date","reportMode")+(if(daily)setOf("session")else emptySet())+
            (if(a.has("customerId"))setOf("customerId")else emptySet())
        if(a.keys().asSequence().toSet()!=fields||daily&&a.opt("session") !in setOf("MORNING","EVENING"))return false
        val identity=identity(a)
        return if(a.has("customerId"))CherryCustomerStatement.validAction(identity) else CherryAgentReport.validAction(identity.put("view","REPORT"))
    }
    fun identity(a:JSONObject)=JSONObject().put("agentId",a.opt("agentId")).put("start",a.opt("date")).put("end",a.opt("date")).apply{
        if(a.has("customerId"))put("customerId",a.opt("customerId"))
        if(a.has("session"))put("session",a.opt("session"))
    }
    suspend fun describe(c:AppContainer,a:JSONObject):String?{
        if(!valid(a))return null
        val agent=c.agents.get(a.getString("agentId").toLong())?:return null
        val customer=if(a.has("customerId"))c.customers.get(a.getString("customerId").toLong())?:return null else null
        if(customer!=null&&customer.agentId!=agent.id)return null
        val daily=a.getString("view")=="CUSTOMER_DRAW_REPORT"
        val scope=if(customer!=null)"ထိုးသား ${customer.name} (#${customer.id}) · မှတ်တမ်းပါ ဒိုင်အားလုံး"
            else if(daily)"ဒိုင်မှတ်တမ်းပါ ထိုးသားအားလုံး" else "လက်ရှိထိုးသားအားလုံး · မှတ်တမ်းပါ ဒိုင်အားလုံး"
        val period=if(daily)a.getString("session") else {
            val monday=LocalDate.parse(a.getString("date")).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            "$monday မှ ${monday.plusDays(4)} · မနက်/ညနေ"
        }
        return "လက်ရှိဒိုင် ${agent.name} (#${agent.id})\n$scope\n${a.getString("date")} · $period · ${a.getString("reportMode")}\nဖတ်ရန်သာ"
    }
    private fun financial(c:DrawCalculation)=JSONObject().put("slots",c.distinctSlots)
        .put("stake",c.totalBet.toString()).put("winningStake",c.winningStake.toString()).put("payout",c.payout.toString())
        .put("commission",c.commission.toString()).put("profitLoss",c.profitLoss.toString())
    suspend fun read(c:AppContainer,a:JSONObject):JSONObject{
        checkNotNull(describe(c,a))
        val aid=a.getString("agentId").toLong()
        val cid=if(a.has("customerId"))a.getString("customerId").toLong()else null
        val date=LocalDate.parse(a.getString("date"))
        val after=a.getString("reportMode")=="AFTER"
        val daily=a.getString("view")=="CUSTOMER_DRAW_REPORT"
        val source=DrawFinancialReadSource(c)
        val members=if(cid!=null)1 else if(daily)null else c.customers.getForAgent(aid).size.also{require(it<=100)}
        val kind=if(cid!=null)"CUSTOMER_ALL_RECORDED_AGENTS" else if(daily)"RECORDED_AGENT" else "CURRENT_CUSTOMERS_ALL_RECORDED_AGENTS"
        val out=JSONObject().put("scope","dashboard_detail").put("status","ok").put("action",a)
            .put("observedAt",System.currentTimeMillis()).put("scopeKind",kind).put("memberCount",members?:JSONObject.NULL)
        fun row(d:LocalDate,s:DrawSession,calc:DrawCalculation?,winner:String?)=JSONObject()
            .put("date",d.toString()).put("session",s.name).put("winner",winner?:JSONObject.NULL)
            .put("state",if(calc==null){if(members==0)"NO_MEMBERS" else "PENDING"}else if(after)"CONFIRMED" else "PROVISIONAL")
            .put("financial",calc?.let(::financial)?:JSONObject.NULL)
        if(daily){
            val session=DrawSession.valueOf(a.getString("session"))
            val report=if(cid!=null)source.customerReport(cid,date,session,after) else source.aggregateCustomerReport(aid,date,session,after)
            return out.put("rows",JSONArray().put(row(date,session,report.calculation.takeIf{report.winnerAvailable},report.winningDigit)))
                .put("summary",report.calculation.takeIf{report.winnerAvailable}?.let(::financial)?:JSONObject.NULL)
        }
        val report=if(cid!=null)source.weeklyCustomerReport(cid,date,after) else source.aggregateWeeklyCustomerReport(aid,date,after)
        val rows=report.rows
        val calculations=rows.mapNotNull{it.calculation}
        // Exact original weekly totals. Blank native rows are preserved as null, not confirmed zero.
        val totals=JSONObject().put("slots",calculations.sumOf{it.distinctSlots})
            .put("stake",report.totalBet.toString()).put("winningStake",calculations.fold(0L){sum,x->Math.addExact(sum,x.winningStake)}.toString())
            .put("payout",report.payout.toString()).put("commission",report.commission.toString()).put("profitLoss",report.profitLoss.toString())
        return out.put("rows",JSONArray(rows.map{row(it.date,it.session,it.calculation,it.winningDigit)}))
            .put("summary",totals)
    }
}
