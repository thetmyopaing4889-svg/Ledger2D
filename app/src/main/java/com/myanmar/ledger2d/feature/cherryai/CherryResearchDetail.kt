package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawIdentity
import java.time.LocalDate
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/** Native Research Lab evidence and reconciled-input audit, never a prediction. */
internal object CherryResearchDetail {
    const val evidenceView="HISTORY_RESEARCH_EVIDENCE"
    const val auditView="HISTORY_RESEARCH_AUDIT"
    val views=setOf(evidenceView,auditView)
    private val filters=setOf("ALL","MATCH","OTHER","UNAVAILABLE")
    private const val pageSize=25
    fun valid(a:JSONObject):Boolean {
        if(a.opt("view")==auditView){
            val keys=a.keys().asSequence().toSet()
            if(keys==setOf("view"))return true
            if(keys!=setOf("view","start","end"))return false
            return CherryAgentReport.validAction(JSONObject().put("agentId","1").put("view","REPORT")
                .put("start",a.opt("start")).put("end",a.opt("end")))&&
                LocalDate.parse(a.getString("start")).year>=1900&&LocalDate.parse(a.getString("end")).year<=9998
        }
        if(a.opt("view")!=evidenceView||a.opt("evidenceFilter") !in filters)return false
        if(a.opt("evidenceFilter") in setOf("MATCH","OTHER")&&!a.has("targetKind"))return false
        if(a.has("offset")!=a.has("snapshot"))return false
        if(a.has("offset")&&((a.opt("offset") as? Int)?.let{it in pageSize..732&&it%pageSize==0}!=true||
                (a.opt("snapshot") as? String)?.matches(Regex("[a-f0-9]{64}"))!=true))return false
        val query=JSONObject(a.toString()).apply{remove("offset");remove("snapshot");remove("evidenceFilter");put("view","HISTORY_RESEARCH")}
        return CherryHistoryAnalytics.valid(query)
    }
    fun describe(a:JSONObject):String? {
        if(!valid(a))return null
        if(a.getString("view")==auditView)return "Research · လက်ရှိသမိုင်းမှတ်တမ်း အရည်အသွေး ဖတ်ရန်"+
                if(a.has("start"))"\nမအတည်ပြုရသေးသော ပွဲများ · ${a.getString("start")} မှ ${a.getString("end")}" else ""
        val query=JSONObject(a.toString()).apply{remove("offset");remove("snapshot");remove("evidenceFilter");put("view","HISTORY_RESEARCH")}
        return CherryHistoryAnalytics.describe(query)+" · ${a.getString("evidenceFilter")} · စာမျက်နှာ ${a.optInt("offset",0)/pageSize+1}"
    }
    private fun slot(s:DrawIdentity?)=s?.let{JSONObject().put("date",it.date.toString()).put("session",it.session.name)}?:JSONObject.NULL
    private fun row(d:HistoricDraw?)=d?.let{JSONObject().put("date",it.date.toString()).put("session",it.session.name)
        .put("digit",it.digit).put("source",it.source.name)}?:JSONObject.NULL
    fun page(a:JSONObject,r:TwoDResearchReport,summary:JSONObject,snapshotKey:String?):JSONObject {
        require(valid(a)&&a.getString("view")==evidenceView&&!snapshotKey.isNullOrBlank())
        val filter=a.getString("evidenceFilter")
        val selected=r.evidence.asReversed().filter{e->when(filter){
            "MATCH"->e.status==TwoDResearchStatus.MATCH
            "OTHER"->e.status==TwoDResearchStatus.OTHER
            "UNAVAILABLE"->e.following==null
            else->true
        }}
        require(selected.size<=732)
        val rows=selected.map{e->JSONObject().put("source",row(e.source)).put("expected",slot(e.expected))
            .put("following",row(e.following)).put("status",e.status.name)}
        val identity=JSONObject().apply{a.keys().asSequence().filter{it!="offset"&&it!="snapshot"}.sorted().forEach{put(it,a.get(it))}}
        val snapshot=MessageDigest.getInstance("SHA-256").digest((snapshotKey+":"+identity+":"+summary+":"+JSONArray(rows)).toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it)}
        val offset=a.optInt("offset",0)
        if(a.has("offset"))check(a.getString("snapshot")==snapshot&&offset<rows.size)
        return JSONObject().put("scope",CherryDashboardRead.scope).put("status","ok").put("action",a)
            .put("observedAt",System.currentTimeMillis()).put("analytics",summary).put("rowCount",rows.size)
            .put("rows",JSONArray(rows.drop(offset).take(pageSize))).put("snapshot",snapshot)
            .put("nextOffset",if(offset+pageSize<rows.size)offset+pageSize else JSONObject.NULL)
    }
    fun audit(a:JSONObject,draws:List<HistoricDraw>,cutoff:DrawIdentity,closed:Set<LocalDate>):JSONObject {
        require(valid(a)&&a.getString("view")==auditView)
        val r=TwoDResearchHistoryAuditor.inspect(draws,cutoff,closed)
        require(r.expectedOpenSlots<=100000)
        val rows=if(a.has("start")){
            val start=LocalDate.parse(a.getString("start"));val end=LocalDate.parse(a.getString("end"))
            r.unverifiedOpenSlots.asReversed().filter{it.date in start..end}
        }else emptyList()
        require(rows.size<=62)
        return JSONObject().put("cutoff",slot(cutoff)).put("sourceRows",r.sourceRows).put("verifiedSlots",r.verifiedSlots)
            .put("earliestVerified",slot(r.earliestVerified)).put("latestVerified",slot(r.latestVerified))
            .put("invalidPairRows",r.invalidPairRows).put("nonWorkingDayRows",r.nonWorkingDayRows)
            .put("atOrAfterCutoffRows",r.atOrAfterCutoffRows).put("duplicateSlotRows",r.duplicateSlotRows)
            .put("conflictingSlots",r.conflictingSlots).put("expectedOpenSlots",r.expectedOpenSlots)
            .put("unverifiedCount",r.unverifiedCount).put("coverageComplete",r.coverageComplete)
            .put("slots",if(a.has("start"))JSONArray(rows.map(::slot))else JSONObject.NULL)
    }
}
