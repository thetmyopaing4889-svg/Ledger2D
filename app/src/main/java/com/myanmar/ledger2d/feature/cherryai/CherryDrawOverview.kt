package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.feature.main.projectHomeWeeklyResults
import com.myanmar.ledger2d.feature.main.readHomeWeeklyQuickSummary
import java.time.LocalDate
import java.time.ZoneId
import java.time.DayOfWeek
import java.security.MessageDigest
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** Full approved draw, bounded pages; all reads run inside the reviewed Room transaction. */
internal object CherryDrawOverview {
    val views=setOf("HOME_WEEKLY_SUMMARY","TODAY_LEDGER")
    private const val pageSize=10
    private const val maxRows=2000
    fun valid(a:JSONObject):Boolean {
        if(a.opt("view") !in views||a.opt("session") !in setOf("MORNING","EVENING"))return false
        val keys=setOf("view","date","session")+(if(a.has("offset"))setOf("offset","snapshot")else emptySet())
        if(a.keys().asSequence().toSet()!=keys)return false
        if(a.has("offset")){
            val offset=a.opt("offset")
            if(offset !is Int||offset !in pageSize..maxRows||offset%pageSize!=0||
                (a.opt("snapshot") as? String)?.matches(Regex("[a-f0-9]{64}"))!=true)return false
        }
        if(!CherryAgentReport.validAction(JSONObject().put("agentId","1").put("view","REPORT")
                .put("start",a.opt("date")).put("end",a.opt("date")).put("session",a.opt("session"))))return false
        return a.opt("view")!="HOME_WEEKLY_SUMMARY"||LocalDate.parse(a.getString("date")).dayOfWeek !in setOf(DayOfWeek.SATURDAY,DayOfWeek.SUNDAY)
    }
    fun describe(a:JSONObject):String? {
        if(!valid(a))return null
        val view=if(a.getString("view")=="HOME_WEEKLY_SUMMARY")"အပတ်စဉ် ရလဒ်အချက်အလက် · မှတ်တမ်းပါ ဒိုင်/ထိုးသားအားလုံး"
            else "ယနေ့စာရင်း · လက်ရှိ ဒိုင်/ထိုးသားအားလုံး (ထိုးသား ဒိုင်ပြောင်းထားပါက ယခင်ဒိုင်စာရင်းလည်း ပါဝင်နိုင်သည်)"
        val session=if(a.getString("session")=="MORNING")"မနက်ပွဲ" else "ညနေပွဲ"
        return "$view\n${a.getString("date")} · $session\nစာမျက်နှာ ${a.optInt("offset",0)/pageSize+1} ဖတ်ရန်"
    }
    private fun label(id:Long,name:String):String {
        require(id>0&&name.isNotBlank()&&name.toByteArray(Charsets.UTF_8).size<=180&&name.none{it.code<32||it.code==127})
        return name
    }
    private fun money(value:Long)=value.also{require(it>=0)}.toString()
    private fun optional(value:Long?):Any=value?.let(::money)?:JSONObject.NULL
    private fun total(values:Iterable<Long>)=values.fold(0L){acc,value->Math.addExact(acc,value.also{require(it>=0)})}
    private fun sha(value:String)=MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        .joinToString(""){"%02x".format(it)}
    suspend fun read(container:AppContainer,a:JSONObject,out:JSONObject){
        require(valid(a))
        val date=LocalDate.parse(a.getString("date"))
        val session=DrawSession.valueOf(a.getString("session"))
        val home=a.getString("view")=="HOME_WEEKLY_SUMMARY"
        val rows=mutableListOf<JSONObject>()
        val summary:JSONObject
        if(home){
            val saved=DrawSession.entries.mapNotNull{container.winners.get(date,it)}
            val locks=DrawSession.entries.mapNotNull{container.database.manualWinnerLockDao().get(date,it)}
            val projection=projectHomeWeeklyResults(listOfNotNull(container.history.get(date)),
                listOfNotNull(container.liveResults.get(date)),saved,locks,
                if(container.closedDays.isClosed(date))setOf(date)else emptySet(),
                LocalDate.now(ZoneId.of("Asia/Yangon")))
            val visible=projection.visibleWinner(date,session)
            val result=readHomeWeeklyQuickSummary(container,date,session,visible)
            val savedDigit=saved.firstOrNull{it.session==session}?.digit
            require(savedDigit==null||savedDigit.matches(Regex("[0-9]{2}")))
            for(group in result.groups.sortedBy{it.agentId}){
                for(c in group.customers.sortedBy{it.customerId}){
                    require(c.stake>0&&rows.size<maxRows)
                    rows.add(JSONObject().put("agentId",group.agentId.toString()).put("agentName",label(group.agentId,group.name))
                        .put("customerId",c.customerId.toString()).put("customerName",label(c.customerId,c.name))
                        .put("stake",money(c.stake)).put("grossCommission",money(c.grossCommission))
                        .put("winningStake",optional(c.winningStake)).put("payout",optional(c.payout)))
                }
            }
            check(total(rows.map{it.getString("stake").toLong()})==result.totalStake)
            summary=JSONObject().put("totalStake",money(result.totalStake)).put("resultKnown",result.resultKnown)
                .put("visibleWinner",visible?:JSONObject.NULL).put("savedWinner",savedDigit?:JSONObject.NULL)
                .put("closed",date in projection.closed).put("agentCount",result.groups.size)
                .put("customerRows",rows.size)
        }else{
            val agents=container.agents.observeAll().first().sortedBy{it.id}
            require(agents.size<=maxRows)
            var inspected=0
            var agentStake=0L
            var customerStake=0L
            var customerRows=0
            for(agent in agents){
                val customers=container.customers.getForAgent(agent.id).sortedBy{it.id}
                require(customers.size<=maxRows-inspected);inspected+=customers.size
                val stake=total(container.bets.getAgentTotals(agent.id,date,session).values)
                agentStake=Math.addExact(agentStake,stake)
                val name=label(agent.id,agent.name)
                require(rows.size<maxRows)
                rows.add(JSONObject().put("agentId",agent.id.toString()).put("agentName",name)
                    .put("customerId",JSONObject.NULL).put("customerName",JSONObject.NULL).put("stake",money(stake))
                    .put("entryCount",JSONObject.NULL).put("recordedHereStake",JSONObject.NULL))
                for(c in customers){
                    check(c.agentId==agent.id)
                    val entries=container.bets.observeCustomerEntries(c.id,date,session).first()
                    check(entries.all{it.entry.customerId==c.id&&it.entry.drawDate==date&&it.entry.drawSession==session})
                    val amount=total(entries.flatMap{it.lines}.map{it.amount})
                    if(amount==0L)continue // original UI omits these customers
                    val here=total(entries.filter{it.entry.agentId==agent.id}.flatMap{it.lines}.map{it.amount})
                    customerStake=Math.addExact(customerStake,amount);customerRows++
                    require(rows.size<maxRows)
                    rows.add(JSONObject().put("agentId",agent.id.toString()).put("agentName",name)
                        .put("customerId",c.id.toString()).put("customerName",label(c.id,c.name))
                        .put("stake",money(amount)).put("entryCount",entries.size).put("recordedHereStake",money(here)))
                }
            }
            summary=JSONObject().put("recordedAgentStake",money(agentStake)).put("displayedCustomerStake",money(customerStake))
                .put("agentCount",agents.size).put("customerRows",customerRows)
        }
        val scope=JSONObject().put("view",a.getString("view")).put("date",date.toString()).put("session",session.name)
        val snapshot=sha(JSONObject().put("scope",scope).put("summary",summary).put("rows",JSONArray(rows)).toString())
        val offset=a.optInt("offset",0)
        if(a.has("snapshot"))check(a.getString("snapshot")==snapshot&&offset<rows.size)
        out.put("summary",summary).put("rowCount",rows.size).put("snapshot",snapshot)
            .put("rows",JSONArray(rows.drop(offset).take(pageSize)))
            .put("nextOffset",if(offset+pageSize<rows.size)offset+pageSize else JSONObject.NULL)
    }
}
