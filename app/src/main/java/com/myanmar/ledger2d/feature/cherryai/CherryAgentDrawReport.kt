package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.*
import com.myanmar.ledger2d.feature.main.DrawFinancialReadSource
import java.security.MessageDigest
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/** Exact active Agent Report workspace, not the recorded-account period breakdown. */
internal object CherryAgentDrawReport {
    const val view="AGENT_DRAW_REPORT"
    private val keys=setOf("view","agentId","date","session","reportMode")
    fun valid(a:JSONObject):Boolean {
        if(a.opt("view")!=view||a.opt("reportMode") !in setOf("BEFORE","AFTER")||a.opt("session") !in setOf("MORNING","EVENING"))return false
        if(a.keys().asSequence().toSet()!=keys+(if(a.has("offset"))setOf("offset","snapshot")else emptySet()))return false
        if(a.has("offset")&&((a.opt("offset") as? Int)?.let{it in 5..1000&&it%5==0}!=true||
                (a.opt("snapshot") as? String)?.matches(Regex("[a-f0-9]{64}"))!=true))return false
        return CherryAgentReport.validAction(CherryDashboardRead.identityAction(a).put("view","REPORT"))
    }
    suspend fun describe(c:AppContainer,a:JSONObject):String? {
        if(!valid(a))return null
        val agent=c.agents.get(a.getString("agentId").toLong())?:return null
        val session=if(a.getString("session")=="MORNING")"မနက်ပွဲ" else "ညနေပွဲ"
        return "ဒိုင် ${agent.name} (#${agent.id}) · ${a.getString("date")} · $session\n"+
            "${a.getString("reportMode")} အစီရင်ခံစာ · စာမျက်နှာ ${a.optInt("offset",0)/5+1}\n"+
            "ဒိုင်မှတ်တမ်းစုစုပေါင်းနှင့် လက်ရှိထိုးသားများ၏ ဒိုင်အားလုံးစာရင်း"
    }
    private fun financial(c:DrawCalculation)=JSONObject().put("slots",c.distinctSlots)
        .put("stake",c.totalBet.toString()).put("winningStake",c.winningStake.toString())
        .put("payout",c.payout.toString()).put("commission",c.commission.toString()).put("profitLoss",c.profitLoss.toString())
    /** Caller owns a single Room read transaction. BEFORE uses native provisional display numbers. */
    suspend fun read(c:AppContainer,a:JSONObject,snapshotKey:String?):JSONObject {
        require(valid(a)&&!snapshotKey.isNullOrBlank())
        val aid=a.getString("agentId").toLong()
        val date=LocalDate.parse(a.getString("date"))
        val session=DrawSession.valueOf(a.getString("session"))
        val after=a.getString("reportMode")=="AFTER"
        val winner=if(after)c.winners.get(date,session)?.digit else null
        val pending=after&&winner==null
        val source=DrawFinancialReadSource(c)
        val heading=if(pending)JSONObject.NULL else financial(source.agentFinancials(aid,date,session,winner))
        val members=if(pending)emptyList() else c.customers.getForAgent(aid).sortedBy{it.id}
        require(members.size<=1000&&members.map{it.id}.distinct().size==members.size)
        val rows=members.map{r->
            check(r.id>0&&r.agentId==aid&&r.name.isNotBlank()&&r.name.toByteArray(Charsets.UTF_8).size<=180&&r.name.none{it.code<32||it.code==127})
            JSONObject().put("customerId",r.id.toString()).put("customerName",r.name)
                .put("financial",financial(source.customerFinancials(r.id,date,session,winner)))
        }
        val identity=JSONObject().apply{keys.sorted().forEach{put(it,a.get(it))}}
        val state=if(pending)"PENDING" else if(after)"CONFIRMED" else "PROVISIONAL"
        val snapshot=MessageDigest.getInstance("SHA-256").digest((snapshotKey+":"+identity+":"+state+":"+winner+":"+heading+":"+JSONArray(rows)).toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it)}
        val offset=a.optInt("offset",0)
        if(a.has("offset"))check(a.getString("snapshot")==snapshot&&offset<rows.size)
        return JSONObject().put("scope","dashboard_detail").put("status","ok").put("action",a).put("observedAt",System.currentTimeMillis())
            .put("reportState",state).put("winner",winner?:JSONObject.NULL).put("heading",heading).put("rowCount",rows.size)
            .put("rows",JSONArray(rows.drop(offset).take(5))).put("snapshot",snapshot)
            .put("nextOffset",if(offset+5<rows.size)offset+5 else JSONObject.NULL)
    }
}
