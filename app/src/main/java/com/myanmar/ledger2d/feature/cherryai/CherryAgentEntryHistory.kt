package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.model.DrawSession
import java.security.MessageDigest
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/** The original recorded-agent draw query, never a current-customer join or a mutation target. */
internal object CherryAgentEntryHistory {
    const val view="AGENT_ENTRY_HISTORY"
    private const val pageSize=5
    private const val maxRows=1000
    private val fields=setOf("view","agentId","date","session")
    fun valid(a:JSONObject):Boolean {
        if(a.opt("view")!=view||a.opt("session") !in setOf("MORNING","EVENING"))return false
        val keys=a.keys().asSequence().toSet()
        if(keys!=fields&&keys!=fields+setOf("offset","snapshot"))return false
        if(a.has("offset")&&((a.opt("offset") as? Int)?.let{it in pageSize..maxRows&&it%pageSize==0}!=true||
                (a.opt("snapshot") as? String)?.matches(Regex("[a-f0-9]{64}"))!=true))return false
        return CherryAgentReport.validAction(JSONObject().put("agentId",a.opt("agentId")).put("start",a.opt("date"))
            .put("end",a.opt("date")).put("session",a.opt("session")).put("view","REPORT"))
    }
    suspend fun describe(container:AppContainer,a:JSONObject):String? {
        if(!valid(a))return null
        val agent=container.agents.get(a.getString("agentId").toLong())?:return null
        val session=if(a.getString("session")=="MORNING")"မနက်ပွဲ" else "ညနေပွဲ"
        return "မှတ်တမ်းပါ ဒိုင် ${agent.name} (#${agent.id}) · ထိုးသားအားလုံး (ဒိုင်ပြောင်းထားသူပါဝင်နိုင်သည်)\n${a.getString("date")} · $session\nသွင်းထားသောစာရင်း စာမျက်နှာ ${a.optInt("offset",0)/pageSize+1} ဖတ်ရန်သာ"
    }
    suspend fun read(container:AppContainer,a:JSONObject,snapshotKey:String?):JSONObject {
        require(valid(a)&&!snapshotKey.isNullOrBlank())
        val aid=a.getString("agentId").toLong()
        val date=LocalDate.parse(a.getString("date"));val session=DrawSession.valueOf(a.getString("session"))
        val entries=container.database.betDao().getEntriesForAgentDraw(aid,date,session).sortedBy{it.entry.id}
        require(entries.size<=maxRows&&entries.map{it.entry.id}.distinct().size==entries.size)
        val customers=entries.map{it.entry.customerId}.distinct().associateWith{container.customers.get(it)}
        var stake=0L
        val rows=entries.map{record->
            val e=record.entry
            check(e.id>0&&e.agentId==aid&&e.customerId>0&&e.drawDate==date&&e.drawSession==session)
            val customer=customers[e.customerId]
            val name=customer?.name?:"#"+e.customerId
            require(name.isNotBlank()&&name.toByteArray(Charsets.UTF_8).size<=180&&name.none{it.code<32||it.code==127})
            check(customer==null||customer.agentId>0)
            val lines=record.lines.sortedBy{it.digit}
            check(lines.size in 1..100&&lines.map{it.digit}.distinct().size==lines.size&&lines.all{it.digit.matches(Regex("[0-9]{2}"))&&it.amount>0})
            val sum=lines.fold(0L){acc,line->Math.addExact(acc,line.amount)}
            stake=Math.addExact(stake,sum)
            JSONObject().put("entryId",e.id.toString()).put("customerId",e.customerId.toString()).put("customerName",name)
                .put("currentAgentId",customer?.agentId?.toString()?:JSONObject.NULL).put("stake",sum.toString())
                .put("rowCount",lines.size).put("digits",JSONArray(lines.take(12).map{
                    JSONObject().put("digit",it.digit).put("amount",it.amount.toString())
                }))
        }
        val privateDigest=CherryEntryMutation.scopeSnapshot("agent-entry-history:"+checkNotNull(snapshotKey),aid,0L,date,session,entries)
        val fingerprint=MessageDigest.getInstance("SHA-256").digest((privateDigest+JSONArray(rows).toString()).toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it)}
        val offset=a.optInt("offset",0)
        if(a.has("offset"))check(a.getString("snapshot")==fingerprint&&offset<rows.size)
        return JSONObject().put("scope","dashboard_detail").put("status","ok").put("action",a)
            .put("observedAt",System.currentTimeMillis()).put("entryCount",entries.size).put("customerCount",customers.size)
            .put("totalStake",stake.toString()).put("rows",JSONArray(rows.drop(offset).take(pageSize)))
            .put("snapshot",fingerprint).put("nextOffset",if(offset+pageSize<rows.size)offset+pageSize else JSONObject.NULL)
    }
}
