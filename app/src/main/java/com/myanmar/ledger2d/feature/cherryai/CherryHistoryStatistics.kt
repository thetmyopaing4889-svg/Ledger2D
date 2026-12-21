package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.core.domain.HistoricDraw
import com.myanmar.ledger2d.core.domain.HistoricMerge
import com.myanmar.ledger2d.core.domain.HistoricNumberStat
import com.myanmar.ledger2d.core.domain.HistoricSource
import com.myanmar.ledger2d.core.domain.HistoricStatisticsCalculator
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/** Native History Analysis screen (not the A01–A08 timeline engine or strict Better Data). */
internal object CherryHistoryStatistics {
    const val statistics="HISTORY_STATISTICS"
    const val results="HISTORY_RESULT_ROWS"
    val views=setOf(statistics,results,"HISTORY_LONG_STATISTICS")
    fun valid(a:JSONObject):Boolean {
        val view=a.opt("view")
        val keys=setOf("view","start","end","sourceScope")+(if(view==results&&a.has("digit"))setOf("digit")else emptySet())
        if(view !in views||a.keys().asSequence().toSet()!=keys||a.opt("sourceScope") !in setOf("AM","PM","ALL"))return false
        if(a.has("digit")&&(a.opt("digit") as? String)?.matches(Regex("[0-9]{2}"))!=true)return false
        val range=JSONObject().put("agentId","1").put("view","REPORT").put("start",a.opt("start")).put("end",a.opt("end"))
        if(!CherryAgentReport.validAction(range,maxDays=when(view){results->31L; "HISTORY_LONG_STATISTICS"->3653L; else->366L}))return false
        return LocalDate.parse(a.getString("start")).year>=1900&&LocalDate.parse(a.getString("end")).year<=9998
    }
    fun describe(a:JSONObject):String? {
        if(!valid(a))return null
        return "အတိတ်ရလဒ် သုံးသပ်ချက် · ${a.getString("start")} မှ ${a.getString("end")} · ${a.getString("sourceScope")}"+
            if(a.getString("view")==results)"\nအတိတ်ရလဒ်စာရင်း"+(if(a.has("digit"))" · ${a.getString("digit")}" else "") else "\nဂဏန်းအကြိမ်ရေ၊ နောက်ဆုံးတွေ့ရက်နှင့် အတိတ်မှတ်တမ်းအနှစ်ချုပ်"
    }
    private fun row(d:HistoricDraw?)=d?.let{JSONObject().put("date",it.date.toString())
        .put("session",it.session.name).put("digit",it.digit).put("source",it.source.name)}?:JSONObject.NULL
    fun result(a:JSONObject,merge:HistoricMerge,manualClosed:Set<LocalDate>,today:LocalDate):JSONObject {
        require(valid(a))
        val start=LocalDate.parse(a.getString("start"))
        val end=LocalDate.parse(a.getString("end"))
        require(end<=today)
        val session=when(a.getString("sourceScope")){"AM"->DrawSession.MORNING;"PM"->DrawSession.EVENING;else->null}
        val draws=merge.draws.filterNot{it.date in manualClosed}
        val through=draws.filter{it.date<=end&&(session==null||it.session==session)}
        val window=through.filter{it.date>=start}
        val counts=JSONObject().apply{HistoricSource.values().forEach{s->put(s.name,window.count{it.source==s})}}
        val conflicts=merge.conflicts.count{it.date in start..end&&it.date !in manualClosed&&(session==null||it.session==session)}
        val out=JSONObject().put("scopeKind","NATIVE_HISTORY_ANALYSIS")
            .put("totalDraws",window.size).put("observedThroughEnd",through.size)
            .put("sourceCounts",counts).put("conflicts",conflicts)
        if(a.getString("view")==results){
            val selected=window.filter{!a.has("digit")||it.digit==a.getString("digit")}
                .sortedWith(compareByDescending<HistoricDraw>{it.date}.thenByDescending{it.session.ordinal})
            require(selected.size<=62)
            return out.put("rows",JSONArray(selected.map(::row))).put("matched",selected.size)
        }
        val stats=HistoricStatisticsCalculator.calculate(draws,start,end,session)
        check(stats.totalDraws==window.size&&stats.counts.size==100)
        return out.put("distinct",stats.distinctCount).put("doubleCount",stats.doubleCount)
            .put("lastResult",row(stats.lastResult))
            .put("tens",JSONArray(stats.tens)).put("ones",JSONArray(stats.ones))
            .put("counts",JSONArray(stats.counts.map{JSONObject().put("digit",it.digit).put("count",it.count)
                .put("lastSeen",row(it.lastSeen)).put("observedDrawsSince",it.observedDrawsSince?:JSONObject.NULL)}))
            .put("topDigits",JSONArray(stats.topNumbers.map{it.digit}))
            .put("missingDigits",JSONArray(stats.missing.sortedWith(
                compareByDescending<HistoricNumberStat>{it.observedDrawsSince?:-1}.thenBy{it.digit}).map{it.digit}))
            .put("reversePairs",JSONArray(stats.reversePairs.map{JSONObject().put("first",it.first).put("reverse",it.reverse)
                .put("firstCount",it.firstCount).put("reverseCount",it.reverseCount)}))
    }
}
