package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawIdentity
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/** Completed native archive only. No discovery, choice, prediction or archive write. */
internal object CherrySuccessDetail {
    const val history="SUCCESS_DRAW_HISTORY"
    const val detail="SUCCESS_DRAW_DETAIL"
    const val ranking="SUCCESS_RANKING"
    val views=setOf(history,detail,ranking)
    private val tabs=listOf(CherryTab.CURRENT,CherryTab.BORN,CherryTab.MATH)
    private fun date(v:Any?)=(v as? String)?.takeIf{it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))}
        ?.let{runCatching{LocalDate.parse(it)}.getOrNull()}?.takeIf{it.year in 1900..9998&&DrawSchedule.isWeekday(it)}
    private fun text(v:Any?,max:Int)=v is String&&v.isNotBlank()&&v.length<=max&&v.none{it.isISOControl()}
    fun valid(a:JSONObject):Boolean {
        val keys=a.keys().asSequence().toSet()
        if(a.opt("view")==ranking)return keys==setOf("view") ||
            (keys==setOf("view","period")&&a.opt("period") is Int&&a.optInt("period") in setOf(10,20))
        if(a.opt("view")==history)return keys==setOf("view","period")&&a.opt("period") is Int&&a.optInt("period") in setOf(10,20)
        return a.opt("view")==detail&&(keys==setOf("view","date","session","successTab")||keys==setOf("view","date","session","successTab","ruleKey")&&text(a.opt("ruleKey"),200))&&
            date(a.opt("date"))!=null&&a.opt("session") in setOf("MORNING","EVENING")&&tabs.any{it.name==a.opt("successTab")}
    }
    fun describe(a:JSONObject):String? {
        if(!valid(a))return null
        if(a.opt("view")==ranking){
            val range=if(a.has("period"))"နောက်ဆုံး ${a.getInt("period")} ပွဲ" else "ရရှိနိုင်သော အတည်ပြုပွဲအားလုံး"
            return "Better Data · $range · အနည်းဆုံး ၃ ပွဲ စစ်ဆေးနိုင်သော အတိတ်အောင်ချက် အဆင့် ၅ ခုအထိ"
        }
        return if(a.opt("view")==history)"Better Data · အတည်ပြုပြီး နောက်ဆုံး ${a.getInt("period")} ပွဲ အောင်ချက်မှတ်တမ်း"
        else "Better Data · အတိတ်အောင်ချက် · ${a.getString("date")} ${a.getString("session")} · ${a.getString("successTab")}"+
            if(a.has("ruleKey"))" · ${a.getString("ruleKey")}" else ""
    }
    private fun counts(checks:List<CherrySuccessCheck>)=JSONObject().put("evaluated",checks.size).put("correct",checks.count{it.correct})
    private fun summary(d:HistoricDraw,archive:CherrySuccessDraw?):JSONObject {
        val tabCounts=JSONObject()
        for(tab in tabs)tabCounts.put(tab.name,counts(archive?.forTab(tab).orEmpty()))
        return JSONObject().put("date",d.date.toString()).put("session",d.session.name).put("result",d.digit)
            .put("hasArchive",archive!=null).put("tabs",tabCounts)
    }
    fun result(a:JSONObject,draws:List<HistoricDraw>,snapshots:List<CherrySuccessSnapshot>):JSONObject {
        require(valid(a)&&snapshots.size<=12000)
        val confirmed=CherryVerifiedHistory.normalize(draws).asReversed()
        if(a.opt("view")==ranking){
            val window=if(a.has("period"))confirmed.take(a.getInt("period")) else confirmed
            val scored=CherrySuccessEngine.completed(snapshots,window.associate{DrawIdentity(it.date,it.session) to it.digit})
            val leaders=CherrySuccessEngine.ranking(scored).map{rank->
                require(text(rank.id,240)&&text(rank.name,240))
                JSONObject().put("id",rank.id).put("name",rank.name).put("tab",rank.tab.name)
                    .put("criterion",rank.criterion.name).put("correct",rank.correct)
                    .put("evaluated",rank.evaluated).put("percent",rank.percent)
                    .put("streak",rank.currentStreak).put("pairCount",rank.pairCount)
            }
            return JSONObject().put("confirmedInWindow",window.size).put("scoredDraws",scored.size)
                .put("leaders",JSONArray(leaders))
        }
        val completed=CherrySuccessEngine.completed(snapshots,confirmed.associate{DrawIdentity(it.date,it.session) to it.digit}).associateBy{it.snapshot.target}
        if(a.opt("view")==history){
            val rows=confirmed.take(a.getInt("period")).map{summary(it,completed[DrawIdentity(it.date,it.session)])}
            return JSONObject().put("rows",JSONArray(rows))
        }
        val target=DrawIdentity(checkNotNull(date(a.opt("date"))),DrawSession.valueOf(a.getString("session")))
        val d=confirmed.single{it.date==target.date&&it.session==target.session}
        val archive=completed[target]
        val tab=CherryTab.valueOf(a.getString("successTab"))
        val checks=archive?.forTab(tab).orEmpty()
        require(checks.size<=100)
        val rows=checks.map{c->
            require(text(c.rule.id,200)&&text(c.rule.name,240))
            JSONObject().put("id",c.rule.id).put("name",c.rule.name).put("criterion",c.rule.criterion.name)
                .put("correct",c.correct).put("currentVersion",CherrySuccessEngine.isCurrentRuleEvidence(checkNotNull(archive),c))
        }
        val selected=if(a.has("ruleKey")) {
            val c=checks.single{it.rule.id==a.getString("ruleKey")}
            require(c.rule.predictions.size<=100)
            JSONObject().put("id",c.rule.id).put("recordedValues",JSONArray(c.rule.predictions))
                .put("capturedAt",checkNotNull(archive).snapshot.capturedAtMillis)
        }else JSONObject.NULL
        return JSONObject().put("draw",summary(d,archive)).put("checks",JSONArray(rows)).put("selected",selected)
    }
}
