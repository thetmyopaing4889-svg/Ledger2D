package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.LedgerApplicationContextHolder
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawIdentity
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.CherrySuccessSnapshotStore
import com.myanmar.ledger2d.core.repository.historicalClosureHints
import com.myanmar.ledger2d.feature.main.Historic2DDataSource
import com.myanmar.ledger2d.feature.main.CherryWorkClock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.json.JSONArray

/** Native historical evidence only, with distinct source policies for the two screens. */
internal object CherryHistoryAnalytics {
    val detailViews=setOf("HISTORY_DETAIL")+CherryRulesRead.views
    val views=setOf("HISTORY_ANALYSIS","HISTORY_RESEARCH","HISTORY_RESEARCH_ALL","SUCCESS_ARCHIVE")+detailViews+CherryHistoryStatistics.views+CherryResearchDetail.views+CherrySuccessDetail.views
    private val rangeKeys=setOf("view","start","end")
    private val analysisKeys=rangeKeys+setOf("date","session")
    private val researchKeys=rangeKeys+setOf("sourceKind","sourceValue","sourceScope","relation")
    private val targetKeys=setOf("targetKind","targetValue")
    private val zone=ZoneId.of("Asia/Yangon")
    private fun date(raw:Any?):LocalDate? {
        if(raw !is String||!raw.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")))return null
        return runCatching{LocalDate.parse(raw)}.getOrNull()?.takeIf{it.year in 1900..9998}
    }
    private fun criterion(a:JSONObject,prefix:String):TwoDResearchCriterion? {
        val k=a.opt(prefix+"Kind") as? String ?:return null
        val v=a.opt(prefix+"Value") as? String ?:return null
        return runCatching{TwoDResearchCriterion(TwoDResearchCriterionKind.valueOf(k),v)}.getOrNull()?.takeIf{it.valid()}
    }
    fun valid(a:JSONObject):Boolean {
        if(a.opt("view") in CherrySuccessDetail.views)return CherrySuccessDetail.valid(a)
        if(a.opt("view") in CherryResearchDetail.views)return CherryResearchDetail.valid(a)
        if(a.opt("view") in CherryHistoryStatistics.views)return CherryHistoryStatistics.valid(a)
        val keys=a.keys().asSequence().toSet()
        val view=a.opt("view")
        if(view in CherryRulesRead.views)return CherryRulesRead.valid(a)
        if(view=="SUCCESS_ARCHIVE")return keys==setOf("view","period")&&a.opt("period") is Int&&a.optInt("period") in setOf(10,20)
        if(view=="HISTORY_RESEARCH_ALL"){
            val allKeys=researchKeys-setOf("start","end")
            if(keys!=allKeys && keys!=allKeys+targetKeys)return false
            return validResearch(a)
        }
        val start=date(a.opt("start"))?:return false
        val end=date(a.opt("end"))?:return false
        if(end.toEpochDay()-start.toEpochDay() !in 0L..365L)return false
        if(view=="HISTORY_ANALYSIS"||view=="HISTORY_DETAIL"){
            val target=date(a.opt("date"))?:return false
            val expected=if(view=="HISTORY_DETAIL"){
                val check=a.opt("check")
                if(check !in CherryHistoryDetail.checks)return false
                if(check=="A06"){
                    if(a.opt("stream") !in setOf("morning","evening","combined")||!(a.opt("value") as? String).orEmpty().matches(Regex("[0-9]{1,2}")))return false
                    analysisKeys+setOf("check","stream","value")
                }else analysisKeys+setOf("check")
            }else analysisKeys
            return keys==expected&&a.opt("session") in setOf("MORNING","EVENING")&&end<=target&&DrawSchedule.isWeekday(target)
        }
        if(view!="HISTORY_RESEARCH"||keys!=researchKeys&&keys!=researchKeys+targetKeys)return false
        return validResearch(a)
    }
    private fun validResearch(a:JSONObject):Boolean {
        return criterion(a,"source")!=null&&(!a.has("targetKind")||criterion(a,"target")!=null)&&
            a.opt("sourceScope") in setOf("AM","PM","ALL")&&a.opt("relation") in setOf("SAME_DAY_PM","NEXT_DRAW")&&
            (a.opt("relation")!="SAME_DAY_PM"||a.opt("sourceScope")=="AM")
    }
    fun describe(a:JSONObject):String? {
        if(!valid(a))return null
        if(a.opt("view") in CherrySuccessDetail.views)return CherrySuccessDetail.describe(a)
        if(a.opt("view") in CherryResearchDetail.views)return CherryResearchDetail.describe(a)
        if(a.opt("view") in CherryHistoryStatistics.views)return CherryHistoryStatistics.describe(a)
        return when(a.getString("view")){
            "SUCCESS_ARCHIVE"->"Better Data · အောင်ချက်မှတ်တမ်း နောက်ဆုံး အတည်ပြုပွဲ ${a.getInt("period")} ပွဲ · ဖတ်ရန်သာ"
            "RULE_INDEX"->"Rules Library · "+a.optString("bookId","All books")+" · offset "+a.getInt("offset")+" · ဖတ်ရန်သာ"
            "RULE_EVIDENCE"->"Rules Library · "+a.getString("bookId")+" / "+a.getString("ruleKey")+" · "+a.getInt("period")+" ပွဲ · ဖတ်ရန်သာ"
            "HISTORY_DETAIL","HISTORY_ANALYSIS"->"2D Analysis · ${a.getString("date")} ${a.getString("session")} မတိုင်မီ · ${a.getString("start")} မှ ${a.getString("end")} · အတိတ်စာရင်းသာ"+(if(a.has("check"))" · "+a.getString("check")+(if(a.has("stream"))" · "+a.getString("stream")+" / "+a.getString("value") else "") else "")
            else->"2D Research · "+(if(a.has("start"))"${a.getString("start")} မှ ${a.getString("end")}" else "ရရှိနိုင်သော မှတ်တမ်းအားလုံး")+" · ${a.getString("sourceScope")} · ${a.getString("sourceKind")} ${a.getString("sourceValue")} · ${a.getString("relation")}"+
                (if(a.has("targetKind"))" · ${a.getString("targetKind")} ${a.getString("targetValue")}" else "")+" · အတိတ်စာရင်းသာ"
        }
    }
    private fun slot(s:DrawIdentity)=JSONObject().put("date",s.date.toString()).put("session",s.session.name)
    private fun frequencies(values:List<TwoDCount>)=JSONArray(values.filter{it.count>0}.sortedBy{it.digit}.map{
        JSONObject().put("digit",it.digit).put("count",it.count)
    })
    private fun before(a:DrawIdentity,b:DrawIdentity)=a.date<b.date||a.date==b.date&&a.session.ordinal<b.session.ordinal
    private fun cutoff(now:LocalDateTime,closed:Set<LocalDate>):DrawIdentity {
        var next=DrawSchedule.nextDraw(now)
        while(!DrawSchedule.isWorkingDate(next.date,closed))next=DrawIdentity(next.date.plusDays(1),DrawSession.MORNING)
        return next
    }
    /** Same selected confirmed-window and current-version rate as Success content. */
    internal fun successSummary(draws:List<HistoricDraw>,snapshots:List<CherrySuccessSnapshot>,period:Int):JSONObject {
        require(period in setOf(10,20))
        val confirmed=CherryVerifiedHistory.normalize(draws).asReversed()
        val recent=confirmed.take(period)
        require(snapshots.size<=12000)
        val completed=CherrySuccessEngine.completed(snapshots,recent.associate{DrawIdentity(it.date,it.session) to it.digit})
        val tabs=listOf(CherryTab.CURRENT,CherryTab.BORN,CherryTab.MATH)
        val rates=JSONObject()
        for(tab in tabs){
            val rate=CherrySuccessEngine.tabRate(completed,tab,currentVersionOnly=true)
            rates.put(tab.name,JSONObject().put("eligible",rate.evaluated).put("correct",rate.correct)
                .put("percent",if(rate.evaluated>0)rate.percent else JSONObject.NULL))
        }
        return JSONObject().put("confirmedInWindow",recent.size).put("scoredDraws",completed.size).put("tabs",rates)
            .put("newest",recent.firstOrNull()?.let{slot(DrawIdentity(it.date,it.session))}?:JSONObject.NULL)
            .put("oldest",recent.lastOrNull()?.let{slot(DrawIdentity(it.date,it.session))}?:JSONObject.NULL)
    }
    suspend fun read(container:AppContainer,a:JSONObject,snapshotKey:String?=null):JSONObject {
        require(valid(a))
        if(a.getString("view")=="RULE_INDEX")return envelope(a,CherryRulesRead.index(a))
        val now=LocalDateTime.now(zone)
        val history=container.history.observeAll().first()
        val daily=container.liveResults.observeAll().first()
        val winners=container.winners.observeAll().first()
        val locks=container.database.manualWinnerLockDao().observeAll().first()
        val manualClosed=container.closedDays.observeAll().first().map{it.date}.toSet()
        require(history.size<=12000&&daily.size<=12000&&winners.size<=24000&&locks.size<=24000&&manualClosed.size<=12000)
        val strict=a.getString("view") in setOf("SUCCESS_ARCHIVE","RULE_EVIDENCE")+CherrySuccessDetail.views
        val closed=if(strict)manualClosed+historicalClosureHints(history,daily,winners,locks,now.toLocalDate())else manualClosed
        val merge=Historic2DDataSource.resolve(daily,history,now.toLocalDate(),
            if(a.getString("view")=="SUCCESS_ARCHIVE"||a.opt("view") in CherrySuccessDetail.views)CherryWorkClock.resultBoundary(now)else now.toLocalTime(),winners,locks,
            cherryClosedDates=if(strict)closed else null)
        val draws=merge.draws.filterNot{it.date in closed}
        require(draws.size<=24000&&draws.all{it.date.year in 1900..9998})
        if(a.opt("view") in CherryHistoryStatistics.views)return envelope(a,CherryHistoryStatistics.result(a,merge,manualClosed,now.toLocalDate()))
        if(a.opt("view") in CherrySuccessDetail.views)return envelope(a,CherrySuccessDetail.result(a,draws,CherrySuccessSnapshotStore(LedgerApplicationContextHolder.context).load()))
        val liveCutoff=cutoff(now,manualClosed)
        if(a.opt("view")==CherryResearchDetail.auditView)return envelope(a,CherryResearchDetail.audit(a,draws,liveCutoff,manualClosed))
        val result=when(a.getString("view")){
            "SUCCESS_ARCHIVE"->{
                val snapshots=CherrySuccessSnapshotStore(LedgerApplicationContextHolder.context).load()
                successSummary(draws,snapshots,a.getInt("period"))
            }
            "RULE_EVIDENCE"->CherryRulesRead.evidence(draws,CherrySuccessSnapshotStore(LedgerApplicationContextHolder.context).load(),a)
            "HISTORY_DETAIL","HISTORY_ANALYSIS"->{
                val target=DrawIdentity(LocalDate.parse(a.getString("date")),DrawSession.valueOf(a.getString("session")))
                require(DrawSchedule.isWorkingDate(target.date,closed)&&!before(liveCutoff,target))
                val range=TwoDHistoryRange(LocalDate.parse(a.getString("start")),LocalDate.parse(a.getString("end")))
                val report=TwoDAnalysisEngine.calculate(draws,target,closed,range)
                if(a.getString("view")=="HISTORY_DETAIL")CherryHistoryDetail.result(report,a) else JSONObject().put("cutoff",slot(target))
                    .put("sameSlot",JSONObject().put("samples",report.a02.samples).put("pairs",frequencies(report.a02.numbers))
                        .put("singles",frequencies(report.a02.singles)).put("tens",frequencies(report.a02.tens)).put("ones",frequencies(report.a02.ones)))
                    .put("currentWeek",JSONObject().put("observed",report.a07.observedDraws).put("completeThroughTarget",report.a07.completeThroughTarget))
                    .put("previousWeek",JSONObject().put("start",report.a04.weekStart.toString()).put("observed",report.a04.observedDraws)
                        .put("expected",report.a04.expectedOpenDraws).put("complete",report.a04.complete))
                    .put("pattern",JSONObject().put("eligible",report.a03.eligible).put("matched",report.a03.matched.size).put("missingFollowing",report.a03.missingFollowingCount))
            }
            else->{
                val source=checkNotNull(criterion(a,"source"))
                val target=criterion(a,"target")
                val q=TwoDResearchQuery(sourcePair="",scope=TwoDResearchScope.valueOf(a.getString("sourceScope")),
                    relationship=TwoDResearchRelationship.valueOf(a.getString("relation")),
                    range=if(a.opt("view")=="HISTORY_RESEARCH_ALL")TwoDHistoryRange()
                        else TwoDHistoryRange(LocalDate.parse(a.getString("start")),LocalDate.parse(a.getString("end"))),
                    sourceCriterion=source,targetCriterion=target)
                val r=TwoDResearchEngine.search(draws,q,liveCutoff,closed)
                val summary=JSONObject().put("cutoff",slot(liveCutoff)).put("sources",r.sourceCount).put("observed",r.observedCount)
                    .put("matches",r.matchCount).put("other",r.otherCount).put("missing",r.missingCount)
                    .put("pending",r.pendingCount).put("outside",r.outsideCount)
                    .put("frequency",frequencies(r.followingFrequency)).put("matchedFrequency",frequencies(r.matchedFollowingFrequency))
                if(a.opt("view")==CherryResearchDetail.evidenceView)return CherryResearchDetail.page(a,r,summary,snapshotKey)
                summary
            }
        }
        return envelope(a,result)
    }
    private fun envelope(a:JSONObject,result:JSONObject)=JSONObject().put("scope","dashboard_detail").put("status","ok").put("action",a)
            .put("observedAt",System.currentTimeMillis()).put("analytics",result)
}
