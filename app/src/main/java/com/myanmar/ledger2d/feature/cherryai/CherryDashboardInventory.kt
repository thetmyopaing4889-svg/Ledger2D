package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.AgentDigitGroup
import com.myanmar.ledger2d.core.domain.AgentDigitLine
import com.myanmar.ledger2d.core.domain.AgentDigitTotalsAggregator
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** Bounded directory page and original AgentDigitTotalsWorkspace source. No contacts. */
internal object CherryDashboardInventory {
    val views=setOf("AGENT_LIST","CUSTOMER_LIST","AGENT_DIGIT_LEDGER","AGENT_DIGIT_GROUPS")
    private const val pageSize=10
    private const val maxAgents=20
    private fun id(v:Any?)=(v as? String)?.let{it.matches(Regex("[1-9][0-9]{0,18}"))&&it.toLongOrNull()!=null}==true
    private fun name(v:String):String {
        require(v.isNotBlank()&&v.toByteArray(Charsets.UTF_8).size<=180&&v.none{it.code<32||it.code==127})
        return v
    }
    fun valid(a:JSONObject):Boolean {
        val keys=a.keys().asSequence().toSet()
        if(a.has("afterId")&&!id(a.opt("afterId")))return false
        if(a.has("agentId")&&!id(a.opt("agentId")))return false
        return when(a.opt("view")){
            "AGENT_LIST"->keys==setOf("view")+(if(a.has("afterId"))setOf("afterId")else emptySet())
            "CUSTOMER_LIST"->a.has("agentId")&&keys==setOf("view","agentId")+(if(a.has("afterId"))setOf("afterId")else emptySet())
            "AGENT_DIGIT_GROUPS" -> keys==setOf("view","date","session","digit") &&
                (a.opt("digit") as? String)?.matches(Regex("[0-9]{2}"))==true &&
                valid(JSONObject(a.toString()).apply { remove("digit"); put("view","AGENT_DIGIT_LEDGER") })
            "AGENT_DIGIT_LEDGER"->keys==setOf("view","date","session")+(if(a.has("agentId"))setOf("agentId")else emptySet())&&
                CherryAgentReport.validAction(JSONObject().put("agentId",a.optString("agentId","1"))
                    .put("start",a.opt("date")).put("end",a.opt("date")).put("session",a.opt("session")).put("view","REPORT"))&&
                a.opt("session") in setOf("MORNING","EVENING")
            else->false
        }
    }
    private suspend fun agents(container:AppContainer,a:JSONObject)=if(a.has("agentId"))
        listOfNotNull(container.agents.get(a.getString("agentId").toLong()))
        else container.agents.observeAll().first().sortedBy{it.id}
    suspend fun describe(container:AppContainer,a:JSONObject):String? {
        if(!valid(a))return null
        val after=if(a.has("afterId"))" · ID #${a.getString("afterId")} နောက်မှ" else ""
        return when(a.getString("view")){
            "AGENT_LIST"->"ဒိုင်စာရင်း · အမည်၊ ID၊ လက်ရှိနှုန်း၊ ထိုးသားအရေအတွက် · အများဆုံး 10$after"
            "CUSTOMER_LIST"->{
                val agent=container.agents.get(a.getString("agentId").toLong())?:return null
                "ဒိုင် ${agent.name} (#${agent.id}) · လက်ရှိထိုးသားအမည်နှင့် ID · အများဆုံး 10$after"
            }
            else->{
                val selected=agents(container,a)
                if(selected.size>maxAgents||a.has("agentId")&&selected.isEmpty())return null
                val label=if(a.has("agentId"))"ဒိုင်" else "လက်ရှိဒိုင်အားလုံး (သီးခြားသွင်းထားသောစာရင်းများ ပေါင်းမည်)"
                val identities=selected.joinToString("\n"){"${it.name} (#${it.id})"}
                val session=if(a.getString("session")=="MORNING")"မနက်ပွဲ" else "ညနေပွဲ"
                val focus=if(a.has("digit"))"ဂဏန်း ${a.getString("digit")} · ဒိုင်အလိုက်\n" else ""
                "$focus$label\n$identities\n${a.getString("date")} · $session · အကွက်စုစုပေါင်းနှင့် သိမ်းထားသည့်ကော်မရှင်"
            }
        }
    }
    private fun identity(id:Long,n:String)=JSONObject().put("id",id.also{require(it>0)}.toString()).put("name",name(n))
    suspend fun read(container:AppContainer,a:JSONObject,out:JSONObject) {
        require(valid(a))
        val after=a.optString("afterId","0").toLong()
        when(a.getString("view")){
            "AGENT_LIST"->{
                val all=container.agents.observeAll().first().sortedBy{it.id}
                val following=all.filter{it.id>after}.take(pageSize+1)
                val page=following.take(pageSize)
                val rows=JSONArray()
                for(agent in page)rows.put(identity(agent.id,agent.name)
                    .put("profileRate",agent.rate.also{require(it>=0)}.toString())
                    .put("customerCount",container.customers.getForAgent(agent.id).size))
                out.put("totalCount",all.size).put("items",rows)
                    .put("nextAfterId",if(following.size>pageSize)page.last().id.toString() else JSONObject.NULL)
            }
            "CUSTOMER_LIST"->{
                val aid=a.getString("agentId").toLong()
                checkNotNull(container.agents.get(aid))
                val all=container.customers.getForAgent(aid).sortedBy{it.id}
                check(all.all{it.agentId==aid})
                val following=all.filter{it.id>after}.take(pageSize+1)
                val page=following.take(pageSize)
                out.put("totalCount",all.size).put("items",JSONArray(page.map{identity(it.id,it.name)}))
                    .put("nextAfterId",if(following.size>pageSize)page.last().id.toString() else JSONObject.NULL)
            }
            else->{
                val selected=agents(container,a)
                require(selected.size<=maxAgents&&(!a.has("agentId")||selected.size==1))
                val date=LocalDate.parse(a.getString("date"))
                val session=DrawSession.valueOf(a.getString("session"))
                val groups=selected.map{agent->
                    val lines=container.bets.observeAgentTotalsWithCommission(agent.id,date,session).first()
                        .filter{!a.has("digit")||it.digit==a.getString("digit")}
                    AgentDigitGroup(agent.id,agent.name,lines
                        .map{AgentDigitLine(it.digit,it.amount,it.commission)})
                }
                val combined=AgentDigitTotalsAggregator.combine(groups)
                val summaries=JSONArray(groups.map{
                    identity(it.agentId,it.agentName).put("stake",it.totalStake.toString())
                        .put("allocatedCommission",it.totalNetCommission.toString())
                })
                val rows=JSONArray(combined.map{
                    JSONObject().put("digit",it.digit).put("amount",it.stake.toString())
                        .put("allocatedCommission",it.netCommission.toString())
                })
                out.put("agents",summaries).put("digits",rows)
                    .put("stake",combined.fold(0L){sum,row->Math.addExact(sum,row.stake)}.toString())
                    .put("allocatedCommission",combined.fold(0L){sum,row->Math.addExact(sum,row.netCommission)}.toString())
            }
        }
    }
}
