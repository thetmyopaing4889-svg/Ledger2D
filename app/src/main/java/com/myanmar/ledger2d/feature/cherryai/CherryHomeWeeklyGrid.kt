package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.feature.main.projectHomeWeeklyResults
import com.myanmar.ledger2d.feature.main.readHomeWeeklyQuickSummary
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import org.json.JSONArray
import org.json.JSONObject

/** The ten actual Home grid cells; optional financial aggregation of the original cell dialog. */
internal object CherryHomeWeeklyGrid {
    const val view="HOME_WEEKLY_GRID"
    private val keys=setOf("view","date","includeFinancials")
    private fun monday(a:JSONObject)=LocalDate.parse(a.getString("date")).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    fun valid(a:JSONObject):Boolean {
        if(a.keys().asSequence().toSet()!=keys||a.opt("view")!=view||a.opt("includeFinancials") !is Boolean)return false
        val d=a.opt("date")
        if(!CherryAgentReport.validAction(JSONObject().put("agentId","1").put("view","REPORT").put("start",d).put("end",d)))return false
        val start=monday(a)
        return start.year in 1..9999&&start.plusDays(4).year in 1..9999
    }
    fun describe(a:JSONObject):String? {
        if(!valid(a))return null
        val start=monday(a)
        return "ပင်မစာမျက်နှာ အပတ်စဉ် ရလဒ်အချက်အလက်\n$start – ${start.plusDays(4)} · မနက်/ညနေ ၁၀ ပွဲ"+
            if(a.getBoolean("includeFinancials"))"\nဒိုင်/ထိုးသား မှတ်တမ်းအားလုံး၏ ငွေစာရင်းအနှစ်ချုပ် ဖတ်ရန်" else "\nရလဒ်ဇယားသာ ဖတ်ရန်"
    }
    private fun sum(values:Iterable<Long>)=values.fold(0L){n,v->Math.addExact(n,v.also{require(it>=0)})}
    /** Caller owns the existing Room read transaction, including all optional financial cells. */
    suspend fun read(c:AppContainer,a:JSONObject):JSONObject {
        require(valid(a))
        val start=monday(a)
        val days=(0L..4L).map(start::plusDays)
        val sessions=listOf(DrawSession.MORNING,DrawSession.EVENING)
        val saved=days.flatMap{d->sessions.mapNotNull{c.winners.get(d,it)}}
        val locks=days.flatMap{d->sessions.mapNotNull{c.database.manualWinnerLockDao().get(d,it)}}
        val projection=projectHomeWeeklyResults(days.mapNotNull{c.history.get(it)},days.mapNotNull{c.liveResults.get(it)},
            saved,locks,days.filter{c.closedDays.isClosed(it)}.toSet(),LocalDate.now(ZoneId.of("Asia/Yangon")))
        val include=a.getBoolean("includeFinancials")
        var customerRows=0
        val rows=days.flatMap{date->sessions.map{session->
            val savedWinner=saved.firstOrNull{it.date==date&&it.session==session}?.digit
            val visible=projection.visibleWinner(date,session)
            val known=visible!=null&&visible==savedWinner
            val closed=date in projection.closed
            require(savedWinner==null||savedWinner.matches(Regex("[0-9]{2}")))
            val row=JSONObject().put("date",date.toString()).put("session",session.name)
                .put("closed",closed).put("visibleWinner",visible?:JSONObject.NULL)
                .put("savedWinner",savedWinner?:JSONObject.NULL).put("resultKnown",known)
            if(!include)row.put("financials",JSONObject.NULL)
            else{
                val summary=readHomeWeeklyQuickSummary(c,date,session,visible)
                check(summary.resultKnown==known)
                val members=summary.groups.flatMap{it.customers}
                customerRows=Math.addExact(customerRows,members.size)
                // Bound weekly detail calculation; no individual rows are exported here.
                require(customerRows<=2000)
                check(sum(members.map{it.stake})==summary.totalStake)
                val financials=JSONObject().put("totalStake",summary.totalStake.toString())
                    .put("grossCommission",sum(members.map{it.grossCommission}).toString())
                    .put("winningStake",if(known)sum(members.map{checkNotNull(it.winningStake)}).toString()else JSONObject.NULL)
                    .put("payout",if(known)sum(members.map{checkNotNull(it.payout)}).toString()else JSONObject.NULL)
                    .put("agentCount",summary.groups.size).put("customerRows",members.size)
                row.put("financials",financials)
            }
            row
        }}
        val knownRows=rows.filter{it.getBoolean("resultKnown")}
        val totals=if(!include)JSONObject.NULL else {
            fun aggregate(rs:List<JSONObject>,key:String)=sum(rs.map{it.getJSONObject("financials").getString(key).toLong()}).toString()
            JSONObject().put("totalStake",aggregate(rows,"totalStake")).put("grossCommission",aggregate(rows,"grossCommission"))
                .put("confirmedStake",aggregate(knownRows,"totalStake")).put("confirmedGrossCommission",aggregate(knownRows,"grossCommission"))
                .put("confirmedWinningStake",if(knownRows.isEmpty())JSONObject.NULL else aggregate(knownRows,"winningStake"))
                .put("confirmedPayout",if(knownRows.isEmpty())JSONObject.NULL else aggregate(knownRows,"payout"))
                .put("customerRows",customerRows)
        }
        return JSONObject().put("scope",CherryDashboardRead.scope).put("status","ok").put("action",a)
            .put("observedAt",System.currentTimeMillis()).put("weekStart",start.toString()).put("weekEnd",start.plusDays(4).toString())
            .put("scopeKind","ALL_RECORDED_ACCOUNTS").put("confirmedCells",knownRows.size)
            .put("rows",JSONArray(rows)).put("totals",totals)
    }
}
