package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.core.domain.*
import org.json.JSONArray
import org.json.JSONObject

/** Bounded retrospective evidence; entirely projected from the existing analysis report. */
internal object CherryHistoryDetail {
    val checks=(1..8).map{"A0$it"}.toSet()
    private fun match(m:TwoDMatch?)=m?.let{JSONObject().put("date",it.date.toString()).put("session",it.session.name).put("digit",it.digit)}?:JSONObject.NULL
    private fun rows(ms:List<TwoDMatch>)=JSONArray(ms.map{match(it)})
    private fun digits(cs:Collection<Char>)=JSONArray(cs.sorted().map{it.toString()})
    private fun freq(cs:List<TwoDCount>)=JSONArray(cs.filter{it.count>0}.sortedBy{it.digit}.map{JSONObject().put("digit",it.digit).put("count",it.count)})
    private fun conditional(c:TwoDConditional)=JSONObject().put("source",c.sourceDigit?:JSONObject.NULL)
        .put("matched",c.matches.size).put("missing",c.missingTargetCount).put("frequency",freq(c.frequencies))
    fun result(r:TwoDAnalysisReport,a:JSONObject):JSONObject {
        val data=when(a.getString("check")){
            "A01"->JSONObject().put("previousWeekComplete",r.a01.previousWeekComplete).put("missingDigits",digits(r.a01.missingDigits))
                .put("returns",JSONArray(r.a01.results.map{JSONObject().put("digit",it.digit.toString())
                    .put("firstSeen",match(it.thisWeekFirstSeen)).put("firstSeenVerified",it.firstSeenVerified)
                    .put("missingWeeks",it.historicalMissingWeeks).put("noReturnWeeks",it.historicalNoReturnWeeks)
                    .put("unknownNextWeeks",it.historicalUnknownNextWeeks).put("firstReturnEpisodes",it.historyFirstReturnEpisodes)}))
            "A02"->JSONObject().put("rows",rows(r.a02.recordedResults))
            "A03"->JSONObject().put("eligible",r.a03.eligible).put("preceding",rows(r.a03.currentPreceding))
                .put("matched",r.a03.matched.size).put("missing",r.a03.missingFollowingCount)
            "A04"->JSONObject().put("observed",r.a04.observedDraws).put("expected",r.a04.expectedOpenDraws)
                .put("complete",r.a04.complete).put("rows",rows(r.a04.recordedResults))
                .put("remainingDigits",digits(r.a04.remainingDigits)).put("repeated",freq(r.a04.repeatedNumbers))
            "A05"->JSONObject().put("complete",r.a05.completeThroughTarget).put("remainingDigits",digits(r.a05.remainingDigits))
                .put("transitions",JSONArray(r.a05.transitions.map{JSONObject().put("result",match(it.result))
                    .put("newTens",it.newTens).put("newOnes",it.newOnes)
                    .put("newlySeenDigits",digits(it.newlySeenDigits)).put("verified",it.classificationVerified)}))
            "A06"->{
                val s=checkNotNull(r.a06[a.getString("stream")])
                val value=a.getString("value")
                val record=(if(value.length==1)s.singleDigits else s.fullNumbers).single{it.value==value}
                JSONObject().put("observed",s.observedDraws).put("unknownSlots",s.hasUnknownOpenSlots)
                    .put("since",record.observedDrawsSince).put("lastSeen",match(record.lastSeen))
                    .put("truncated",record.historyStartTruncated)
            }
            "A07"->JSONObject().put("observed",r.a07.observedDraws).put("complete",r.a07.completeThroughTarget)
                .put("repeated",freq(r.a07.repeatedNumbers))
            "A08"->JSONObject().put("first",match(r.a08.firstReference)).put("second",match(r.a08.secondReference))
                .put("both",conditional(r.a08.both)).put("firstOnly",conditional(r.a08.firstOnly)).put("secondOnly",conditional(r.a08.secondOnly))
            else->error("unsupported check")
        }
        return JSONObject().put("cutoff",JSONObject().put("date",r.target.date.toString()).put("session",r.target.session.name)).put("detail",data)
    }
}
