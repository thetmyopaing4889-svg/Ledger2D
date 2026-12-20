package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.DeviceCalendar
import com.myanmar.ledger2d.core.domain.NetCommissionLedger
import com.myanmar.ledger2d.core.domain.StatementRange
import com.myanmar.ledger2d.core.model.DrawSession
import java.security.MessageDigest
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/** Native commission review rows. No new financial calculator or rebate authority. */
internal object CherryCommissionDetail {
    const val view="COMMISSION_DETAIL"
    fun identity(a:JSONObject)=JSONObject().put("agentId",a.opt("agentId")).put("start",a.opt("start")).put("end",a.opt("end")).apply{
        if(a.has("customerId"))put("customerId",a.opt("customerId"))
        if(a.has("session"))put("session",a.opt("session"))
    }
    fun valid(a:JSONObject):Boolean {
        if(a.opt("view")!=view)return false
        val expected=setOf("view","agentId","start","end")+(if(a.has("customerId"))setOf("customerId")else emptySet())+
            (if(a.has("session"))setOf("session")else emptySet())+(if(a.has("offset"))setOf("offset","snapshot")else emptySet())
        if(a.keys().asSequence().toSet()!=expected)return false
        if(a.has("offset")&&((a.opt("offset") as? Int)?.let{it in 5..1000&&it%5==0}!=true||
                (a.opt("snapshot") as? String)?.matches(Regex("[a-f0-9]{64}"))!=true))return false
        val i=identity(a)
        return if(a.has("customerId"))CherryCustomerStatement.validAction(i)else CherryAgentReport.validAction(i.put("view","COMMISSION"))
    }
    suspend fun describe(c:AppContainer,a:JSONObject):String? {
        if(!valid(a))return null
        val agent=c.agents.get(a.getString("agentId").toLong())?:return null
        val customer=if(a.has("customerId"))c.customers.get(a.getString("customerId").toLong())?:return null else null
        val session=when(a.optString("session")){"MORNING"->"မနက်ပွဲ";"EVENING"->"ညနေပွဲ";else->"နှစ်ပွဲလုံး"}
        return "မှတ်တမ်းပါ ဒိုင် ${agent.name} (#${agent.id}) · "+(customer?.let{"ထိုးသား ${it.name} (#${it.id})"}?:"ထိုးသားအားလုံး")+
            "\n${a.getString("start")} — ${a.getString("end")} · $session\nကော်မရှင် အသေးစိတ်ဖတ်ရန် · စာမျက်နှာ ${a.optInt("offset",0)/5+1}"
    }
    suspend fun read(c:AppContainer,a:JSONObject,snapshotKey:String?):JSONObject {
        require(valid(a)&&!snapshotKey.isNullOrBlank())
        val aid=a.getString("agentId").toLong()
        val cid=a.optString("customerId","0").toLong()
        val range=StatementRange(LocalDate.parse(a.getString("start")),LocalDate.parse(a.getString("end")))
        check(!range.end.isAfter(DeviceCalendar.today()))
        val session=(a.opt("session") as? String)?.let{DrawSession.valueOf(it)}
        val lines=NetCommissionLedger.select(c.database.customerCommissionRebateDao().agentCommissionRows(aid,range.start,range.end),range,aid,session)
            .filter{cid==0L||it.customerId==cid}.sortedWith(compareBy<com.myanmar.ledger2d.core.domain.NetCommissionLine>{it.date}.thenBy{it.session.name}.thenBy{it.customerId})
        require(lines.size<=1000&&lines.map{Triple(it.date,it.session,it.customerId)}.distinct().size==lines.size)
        val rows=lines.map{r->
            check(r.agentId==aid&&r.customerId>0&&r.grossAmount>=0&&(r.savedRebate==null||r.savedRebate>=0))
            require(r.customerName.isNotBlank()&&r.customerName.toByteArray(Charsets.UTF_8).size<=180&&r.customerName.none{it.code<32||it.code==127})
            JSONObject().put("customerId",r.customerId.toString()).put("customerName",r.customerName)
                .put("date",r.date.toString()).put("session",r.session.name).put("gross",r.grossAmount.toString())
                .put("savedRebate",r.savedRebate?.toString()?:JSONObject.NULL).put("net",r.net?.toString()?:JSONObject.NULL)
                .put("orphan",r.orphan).put("conflict",r.requiresReconciliation)
        }
        val totals=NetCommissionLedger.totals(lines)
        val confirmed=lines.count{it.savedRebate!=null}
        val snapshot=MessageDigest.getInstance("SHA-256").digest((snapshotKey+":"+identity(a).toString()+":"+JSONArray(rows).toString()).toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it)}
        val offset=a.optInt("offset",0)
        if(a.has("offset"))check(a.getString("snapshot")==snapshot&&offset<rows.size)
        return JSONObject().put("scope","dashboard_detail").put("status","ok").put("action",a).put("observedAt",System.currentTimeMillis())
            .put("rowCount",rows.size).put("confirmed",confirmed).put("conflicts",totals.conflicts).put("orphans",lines.count{it.orphan})
            .put("gross",totals.gross.toString()).put("rebate",if(confirmed==0)JSONObject.NULL else totals.rebate.toString())
            .put("net",if(rows.isEmpty())JSONObject.NULL else totals.net?.toString()?:JSONObject.NULL)
            .put("rows",JSONArray(rows.drop(offset).take(5))).put("snapshot",snapshot)
            .put("nextOffset",if(offset+5<rows.size)offset+5 else JSONObject.NULL)
    }
}
