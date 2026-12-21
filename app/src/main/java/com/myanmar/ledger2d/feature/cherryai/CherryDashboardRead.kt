package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.model.EffectiveLimits
import java.time.LocalDate
import java.time.DayOfWeek
import com.myanmar.ledger2d.core.domain.CommissionLedgerCalculator
import com.myanmar.ledger2d.core.domain.NetCommissionLedger
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** Read-only digit totals or saved terms for one exact draw, never an update. */
internal object CherryDashboardRead {
    const val scope="dashboard_detail"
    private val fields=setOf("agentId","date","session","view")
    val extendedViews = setOf(
        "AGENT_PROFILE", "CUSTOMER_PROFILE", "AGENT_DIGIT_GROUPS", "QUICK_REVIEW_ALL_AGENTS",
        "HISTORY_LONG_STATISTICS", "HISTORY_RESEARCH_ALL", "SUCCESS_RANKING"
    )
    fun identityAction(a:JSONObject)=JSONObject().put("agentId",a.opt("agentId"))
        .put("start",a.opt("date")).put("end",a.opt("date")).put("session",a.opt("session"))
    fun validAction(a:JSONObject):Boolean {
        if(a.opt("view")==ImportTarget.VIEW)return ImportTarget.from(a)!=null
        if(a.opt("view")==CherryHomeWeeklyGrid.view)return CherryHomeWeeklyGrid.valid(a)
        if(a.opt("view")==CherryCustomerDigitView.view)return CherryCustomerDigitView.valid(a)
        if(a.opt("view") in CherryCustomerWorkspaceReport.views)return CherryCustomerWorkspaceReport.valid(a)
        if(a.opt("view")==CherryAgentDrawReport.view)return CherryAgentDrawReport.valid(a)
        if(a.opt("view")==CherryCommissionDetail.view)return CherryCommissionDetail.valid(a)
        if(a.opt("view")==CherryAgentEntryHistory.view)return CherryAgentEntryHistory.valid(a)
        if(a.opt("view")==CherryScreenHandoff.view)return CherryScreenDestination.fromAction(a)!=null
        if(a.opt("view") in CherryHistoryAnalytics.views)return CherryHistoryAnalytics.valid(a)
        if(a.opt("view") in CherrySettingsRead.views)return CherrySettingsRead.valid(a)
        if(a.opt("view") in CherryDrawOverview.views)return CherryDrawOverview.valid(a)
        if(a.opt("view")=="HOME_COMMISSION")return a.keys().asSequence().toSet()==setOf("view","date")&&
            CherryAgentReport.validAction(JSONObject().put("agentId","1").put("view","REPORT").put("start",a.opt("date")).put("end",a.opt("date")))
        if(a.opt("view") in CherryPeriodBreakdown.views)return CherryPeriodBreakdown.valid(a)
        if(a.opt("view") in CherryDashboardInventory.views)return CherryDashboardInventory.valid(a)
        val keys=a.keys().asSequence().toSet()
        val quick=a.opt("view")=="QUICK_REVIEW"
        val detail=a.opt("view") in setOf("QUICK_REVIEW_DETAIL","QUICK_REVIEW_ALL_AGENTS")
        when(a.opt("view")){
            "CUSTOMER_PROFILE","QUICK_REVIEW_ALL_AGENTS" -> if(!a.has("customerId"))return false
            "AGENT_PROFILE" -> if(a.has("customerId"))return false
        }
        val plan=a.opt("view")==CherryQuickReview.planView
        val warningPage=a.opt("view")==CherryQuickReview.warningPage
        if(warningPage&&(a.has("customerId")||a.has("offset")&&((a.opt("offset") as? Int)?.let{it in 5..100&&it%5==0}!=true||
            (a.opt("snapshot") as? String)?.matches(Regex("[a-f0-9]{64}"))!=true)))return false
        if(plan&&(a.opt("planId") !in CherryQuickReview.planIds||a.has("lossBudget")!=(a.opt("planId")=="budget")))return false
        if(a.has("digit")&&(!detail||(a.opt("digit") as? String)?.matches(Regex("[0-9]{2}"))!=true))return false
        val expected=fields+(if(a.has("customerId"))setOf("customerId")else emptySet())+
            (if((quick||plan)&&a.has("lossBudget"))setOf("lossBudget")else emptySet())+(if(detail&&a.has("digit"))setOf("digit")else emptySet())+(if(plan)setOf("planId")else emptySet())+(if(warningPage&&a.has("offset"))setOf("offset","snapshot")else emptySet())
        if(keys!=expected)return false
        if(a.has("lossBudget")&&((a.opt("lossBudget") as? String)?.let{it.matches(Regex("0|[1-9][0-9]{0,18}"))&&it.toLongOrNull()!=null}!=true))return false
        if(a.opt("view") !in (setOf("TOTALS","TERMS","QUICK_REVIEW","AGENT_PROFILE","CUSTOMER_PROFILE")+CherryQuickReview.detailViews)||a.opt("session") !in setOf("MORNING","EVENING"))return false
        val identity=identityAction(a)
        return if(a.has("customerId"))CherryCustomerStatement.validAction(identity.put("customerId",a.opt("customerId")))
            else CherryAgentReport.validAction(identity.put("view","REPORT"))
    }
    private fun rows(values:Map<String,Long>)=JSONArray().also{out->
        require(values.size<=100)
        values.toSortedMap().forEach{(digit,amount)->
            require(digit.matches(Regex("[0-9]{2}"))&&amount>=0)
            out.put(JSONObject().put("digit",digit).put("amount",amount.toString()))
        }
    }
    private fun limits(value:EffectiveLimits)=JSONObject()
        .put("all",value.allLimit?.also{require(it>=0)}?.toString()?:JSONObject.NULL)
        .put("special",rows(value.specialLimits))

    suspend fun describe(container:AppContainer,a:JSONObject):String? {
        if(!validAction(a))return null
        if(a.opt("view")==ImportTarget.VIEW){
            val target=ImportTarget.from(a)?:return null
            val names=target.names(container)?:return null
            return "Smart Import · သွင်းပြီးသားစာရင်း စစ်ရန်\n$names\n${target.label}\nအရေအတွက်သာ AI ဆီပို့မည်။ Chat မဖွင့်သေးပါ။"
        }
        if(a.opt("view")==CherryHomeWeeklyGrid.view)return CherryHomeWeeklyGrid.describe(a)
        if(a.opt("view")==CherryCustomerDigitView.view)return CherryCustomerDigitView.describe(container,a)
        if(a.opt("view") in CherryCustomerWorkspaceReport.views)return CherryCustomerWorkspaceReport.describe(container,a)
        if(a.opt("view")==CherryAgentDrawReport.view)return CherryAgentDrawReport.describe(container,a)
        if(a.opt("view")==CherryCommissionDetail.view)return CherryCommissionDetail.describe(container,a)
        if(a.opt("view")==CherryAgentEntryHistory.view)return CherryAgentEntryHistory.describe(container,a)
        if(a.opt("view")==CherryScreenHandoff.view)return CherryScreenHandoff.describe(a)
        if(a.opt("view") in CherryHistoryAnalytics.views)return CherryHistoryAnalytics.describe(a)
        if(a.opt("view") in CherryDrawOverview.views)return CherryDrawOverview.describe(a)
        if(a.opt("view")=="HOME_COMMISSION")return "မှတ်တမ်းပါ ဒိုင်အားလုံး · ထိုးသားအားလုံး\n${a.getString("date")} ရက်နေ့နှင့် ယင်းရက်အထိ\nပင်မစာမျက်နှာ ကော်မရှင်ရငွေနှင့် အသားတင်ရငွေ ဖတ်ရန်"
        if(a.opt("view") in CherryPeriodBreakdown.views)return CherryPeriodBreakdown.describe(container,a)
        if(a.opt("view") in CherryDashboardInventory.views)return CherryDashboardInventory.describe(container,a)
        val agent=container.agents.get(a.getString("agentId").toLong())?:return null
        val customer=if(a.has("customerId"))container.customers.get(a.getString("customerId").toLong())?:return null else null
        if(a.getString("view")!="TOTALS"&&customer!=null&&customer.agentId!=agent.id)return null
        val target="ဒိုင် ${agent.name} (#${agent.id})"+ if(customer!=null)
            "\nထိုးသား ${customer.name} (#${customer.id}) · လက်ရှိဒိုင် ID #${customer.agentId}" else if(a.optString("view") in setOf("QUICK_REVIEW","QUICK_REVIEW_DETAIL",CherryQuickReview.planView))"\nဒိုင်၏ မှတ်တမ်းတင်ထားသော ထိုးသားအားလုံး စုစုပေါင်း" else ""
        val view=when(a.getString("view")){
            "AGENT_PROFILE"->"ဒိုင်၏ လက်ရှိနှုန်း၊ ထိုးသားအရေအတွက်နှင့် ရွေးထားသောပွဲအတွက် နှုန်း"
            "CUSTOMER_PROFILE"->"လက်ရှိဒိုင်၊ ထိုးသား၏ လက်ရှိကော်မရှင်နှင့် ရွေးထားသောပွဲအတွက် ကော်မရှင်"
            "QUICK_REVIEW_ALL_AGENTS"->"ထိုးသား၏ ယခင်ဒိုင်များ အပါအဝင် ဒိုင်အားလုံးမှ မှတ်တမ်းများ · လက်ရှိဒိုင်၏ ကန့်သတ်ချက်များ · "+a.optString("digit","00–99")
            "TOTALS"->"သွင်းထားသောဂဏန်းအလိုက် စုစုပေါင်း"
            CherryQuickReview.planView->"အမြန်သုံးသပ်ချက် အစီအစဉ် (ဖတ်ရန်သာ) · "+a.getString("planId")+
                if(a.has("lossBudget"))" · အရှုံးကန့်သတ် "+a.getString("lossBudget") else ""
            "QUICK_REVIEW_DETAIL"->"အမြန်သုံးသပ်ချက် ဂဏန်းအလိုက် အသေးစိတ် · "+a.optString("digit","00–99")
            CherryQuickReview.warningPage->"လက်ရှိထိုးသားများ ကန့်သတ်ချက်သတိပေးချက် · စာမျက်နှာ "+(a.optInt("offset",0)/5+1)
            "CUSTOMER_LIMIT_WARNINGS"->"လက်ရှိထိုးသားများ၏ မှတ်တမ်းအားလုံးအပေါ် ကန့်သတ်ချက်သတိပေးချက်"
            "QUICK_REVIEW"->"အမြန်သုံးသပ်ချက် (ခန့်မှန်းရလဒ်များ၊ စာရင်းမပြောင်းပါ)"+if(a.has("lossBudget"))" · အရှုံးကန့်သတ် "+a.getString("lossBudget") else ""
            else->"သတ်မှတ်နှုန်း၊ ကန့်သတ်ပမာဏနှင့် ပိတ်ဂဏန်း"
        }
        val session=if(a.getString("session")=="MORNING")"မနက်ပွဲ" else "ညနေပွဲ"
        return "$target\n${a.getString("date")} · $session\n$view"
    }
    suspend fun read(container:AppContainer,a:JSONObject,snapshotKey:String?=null):JSONObject=container.database.withTransaction {
        require(validAction(a))
        checkNotNull(describe(container,a))
        if(a.opt("view")==ImportTarget.VIEW){
            val snapshot=checkNotNull(ImportTarget.from(a)).snapshot(container)
            return@withTransaction JSONObject().put("scope",scope).put("status","ok").put("action",a)
                .put("observedAt",System.currentTimeMillis()).put("existingCount",snapshot.entries.size)
        }
        if(a.opt("view")==CherryHomeWeeklyGrid.view)return@withTransaction CherryHomeWeeklyGrid.read(container,a)
        if(a.opt("view")==CherryCustomerDigitView.view)return@withTransaction CherryCustomerDigitView.read(container,a)
        if(a.opt("view") in CherryCustomerWorkspaceReport.views)return@withTransaction CherryCustomerWorkspaceReport.read(container,a)
        if(a.opt("view")==CherryAgentDrawReport.view)return@withTransaction CherryAgentDrawReport.read(container,a,snapshotKey)
        if(a.opt("view")==CherryCommissionDetail.view)return@withTransaction CherryCommissionDetail.read(container,a,snapshotKey)
        if(a.opt("view")==CherryAgentEntryHistory.view)return@withTransaction CherryAgentEntryHistory.read(container,a,snapshotKey)
        if(a.opt("view")==CherryScreenHandoff.view)return@withTransaction CherryScreenHandoff.ready(a)
        if(a.opt("view") in CherryHistoryAnalytics.views)return@withTransaction CherryHistoryAnalytics.read(container,a,snapshotKey)
        if(a.opt("view") in CherryDrawOverview.views){
            val out=JSONObject().put("scope",scope).put("status","ok").put("action",a)
            CherryDrawOverview.read(container,a,out)
            return@withTransaction out.put("observedAt",System.currentTimeMillis())
        }
        if(a.opt("view")=="HOME_COMMISSION"){
            val date=LocalDate.parse(a.getString("date"))
            // Same two source flows and pure calculators used by HomeCommissionCard.
            val gross=CommissionLedgerCalculator.overview(container.database.betDao().observeCommissionLedger(date).first(),date)
            val lines=container.database.customerCommissionRebateDao().observeNetCommissionLedger(date).first().filter{!it.date.isAfter(date)}
            val net=NetCommissionLedger.overview(lines,date)
            fun totals(am:Long?,pm:Long?,day:Long?,through:Long?)=JSONObject()
                .put("morning",am?.toString()?:JSONObject.NULL).put("evening",pm?.toString()?:JSONObject.NULL)
                .put("dayTotal",day?.toString()?:JSONObject.NULL).put("throughTotal",through?.toString()?:JSONObject.NULL)
            val closed=date.dayOfWeek in setOf(DayOfWeek.SATURDAY,DayOfWeek.SUNDAY)||container.closedDays.isClosed(date)
            return@withTransaction JSONObject().put("scope",scope).put("status","ok").put("action",a)
                .put("gross",totals(gross.morning,gross.evening,gross.todayTotal,gross.toDateTotal))
                .put("net",totals(net.morning,net.evening,net.todayTotal,net.toDateTotal))
                .put("rows",lines.size).put("unconfirmed",lines.count{it.savedRebate==null})
                .put("conflicts",lines.count{it.requiresReconciliation}).put("orphans",lines.count{it.orphan})
                .put("closedDate",closed).put("observedAt",System.currentTimeMillis())
        }
        if(a.opt("view") in CherryDashboardInventory.views||a.opt("view") in CherryPeriodBreakdown.views){
            val result=JSONObject().put("scope",scope).put("status","ok").put("action",a)
            if(a.opt("view") in CherryPeriodBreakdown.views)CherryPeriodBreakdown.read(container,a,result)
            else CherryDashboardInventory.read(container,a,result)
            return@withTransaction result.put("observedAt",System.currentTimeMillis())
        }
        val aid=a.getString("agentId").toLong()
        val cid=if(a.has("customerId"))a.getString("customerId").toLong() else null
        val date=LocalDate.parse(a.getString("date"))
        val session=DrawSession.valueOf(a.getString("session"))
        val out=JSONObject().put("scope",scope).put("status","ok").put("action",a)
        if(a.getString("view") in setOf("AGENT_PROFILE","CUSTOMER_PROFILE")){
            val agent=checkNotNull(container.agents.get(aid))
            out.put("agentName",agent.name)
            if(cid==null){
                val rate=container.agents.rateForDraw(aid,date,session)
                out.put("profileRate",agent.rate.also{require(it>=0)}.toString())
                    .put("payoutRate",rate?.also{require(it>=0)}?.toString()?:JSONObject.NULL)
                    .put("customerCount",container.customers.getForAgent(aid).size)
            }else{
                val customer=checkNotNull(container.customers.get(cid))
                check(customer.agentId==aid)
                val rate=container.commissions.rateForDraw(cid,date,session)
                out.put("customerName",customer.name)
                    .put("profileBps",customer.commissionRateBasisPoints.also{require(it in 0..10000)})
                    .put("commissionBps",rate?.also{require(it in 0..10000)}?:JSONObject.NULL)
            }
        }else if(a.getString("view") in CherryQuickReview.detailViews){
            CherryQuickReview.detail(container,aid,cid,date,session,a,out,snapshotKey)
        }else if(a.getString("view")=="QUICK_REVIEW"){
            CherryQuickReview.read(container,aid,cid,date,session,a,out)
        }else if(a.getString("view")=="TOTALS"){
            val totals=if(cid==null)container.bets.getAgentTotals(aid,date,session) else {
                val amounts=mutableMapOf<String,Long>()
                container.database.betDao().statementRatedRows(aid,cid,date,date)
                    .filter{it.drawDate==date&&it.drawSession==session}.forEach{r->
                        check(r.customerId==cid&&r.amount>=0)
                        amounts[r.digit]=Math.addExact(amounts[r.digit]?:0L,r.amount)
                    }
                amounts
            }
            out.put("digits",rows(totals.filterValues{it!=0L}))
                .put("stake",totals.values.fold(0L){sum,v->Math.addExact(sum,v)}.toString())
        }else{
            val rate=container.agents.rateForDraw(aid,date,session)
            val closed=container.closedNumbers.getDigits(aid,date,session)
            require(closed.all{it.matches(Regex("[0-9]{2}"))})
            out.put("payoutRate",rate?.also{require(it>=0)}?.toString()?:JSONObject.NULL)
                .put("closed",JSONArray(closed.sorted())).put("agentLimits",limits(container.agentLimits.get(aid,date,session)))
            if(cid!=null){
                val commission=container.commissions.rateForDraw(cid,date,session)
                out.put("commissionBps",commission?.also{require(it in 0..10000)}?:JSONObject.NULL)
                    .put("customerLimits",limits(container.limits.get(cid,date,session)))
            }
        }
        out.put("observedAt",System.currentTimeMillis())
    }
}
