package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** Exact directory identity and scoped, existing repository aggregates. Never writes or exposes raw entries. */
internal class CherryScopedLedgerRead(private val container:AppContainer) {
    companion object {
        val scopes=setOf("directory_identity","session_summary")
        private val idPattern=Regex("[1-9][0-9]{0,18}")
        private val datePattern=Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
        private fun validId(v:Any?)=v is String&&idPattern.matches(v)&&v.toLongOrNull()!=null
        private fun validName(v:Any?)=v is String&&v.isNotBlank()&&v.toByteArray(Charsets.UTF_8).size<=180&&v.none{it.code<32||it.code==127}
        private fun validDate(v:Any?)=v is String&&datePattern.matches(v)&&!v.startsWith("0000")&&runCatching{LocalDate.parse(v)}.isSuccess
        fun validAction(scope:String,a:JSONObject):Boolean {
            if(scope !in scopes||a.opt("kind") !in setOf("agent","customer"))return false
            val byName=a.has("name");val byId=a.has("id");val parent=a.has("agentId")
            if(byName==byId||!(if(byName)validName(a.opt("name")) else validId(a.opt("id"))))return false
            if(parent&&(a.opt("kind")!="customer"||!validId(a.opt("agentId"))))return false
            val keys=setOf("kind",if(byName)"name" else "id")+
                (if(parent)setOf("agentId") else emptySet())+
                (if(scope=="session_summary")setOf("date","session") else emptySet())
            return a.keys().asSequence().toSet()==keys&&
                (scope!="session_summary"||(validDate(a.opt("date"))&&a.opt("session") in setOf("MORNING","EVENING")))
        }
        fun resolution(result:JSONObject):String? {
            if(result.optString("status")!="ok"||result.optString("scope") !in scopes)return null
            return when(result.optInt("matchCount",-1)){0->"not_found";1->"matched";in 2..Int.MAX_VALUE->"ambiguous";else->null}
        }
        fun empty(scope:String,result:JSONObject):Boolean? {
            if(result.optString("status")!="ok")return null
            val count=result.optInt("matchCount",-1)
            return if(scope=="directory_identity")when(count){0->true;1->false;else->null}
                else if(count==1)result.getJSONObject("summary").getInt("entryCount")==0 else null
        }
    }
    private data class Match(val id:Long,val name:String,val agentId:Long?=null,val agentName:String?=null) {
        fun json():JSONObject {
            check(id>0&&validName(name))
            return JSONObject().put("id",id.toString()).put("name",name).also{
                if(agentId!=null){
                    check(agentId>0&&validName(agentName))
                    it.put("agentId",agentId.toString()).put("agentName",agentName)
                }
            }
        }
    }
    private suspend fun resolve(a:JSONObject):List<Match> {
        val id=a.optString("id").toLongOrNull()
        val name=a.optString("name")
        val parent=a.optString("agentId").toLongOrNull()
        if(a.getString("kind")=="agent"){
            val agents=if(id!=null)listOfNotNull(container.agents.get(id)) else container.agents.observeAll().first().filter{it.name==name}
            return agents.map{Match(it.id,it.name)}.sortedBy{it.id}
        }
        if(id!=null){
            val c=container.customers.get(id)?:return emptyList()
            if(parent!=null&&c.agentId!=parent)return emptyList()
            val agent=checkNotNull(container.agents.get(c.agentId))
            return listOf(Match(c.id,c.name,agent.id,agent.name))
        }
        val agents=if(parent!=null)listOfNotNull(container.agents.get(parent)) else container.agents.observeAll().first()
        return agents.flatMap{agent->
            container.customers.getForAgent(agent.id).filter{it.name==name}.map{Match(it.id,it.name,agent.id,agent.name)}
        }.sortedBy{it.id}
    }
    private suspend fun summary(kind:String,id:Long,date:LocalDate,session:DrawSession):JSONObject{
        val agent=kind=="agent"
        val bets=container.bets
        val entries=if(agent)bets.observeAgentEntries(id,date,session).first() else bets.observeCustomerEntries(id,date,session).first()
        val totals=if(agent)bets.getAgentTotals(id,date,session) else bets.getCustomerTotals(id,date,session)
        val stake=totals.values.fold(0L){sum,amount->check(amount>=0);Math.addExact(sum,amount)}
        val commission=if(agent)bets.getAgentCommission(id,date,session) else bets.getCustomerCommission(id,date,session)
        val saved=container.winners.get(date,session)?.digit
        check(saved==null||saved.matches(Regex("[0-9]{2}")))
        val payout=saved?.let{if(agent)bets.getAgentPayout(id,date,session,it) else bets.getCustomerPayout(id,date,session,it)}
        check(commission>=0&&(payout==null||payout>=0))
        check(entries.isNotEmpty()||(stake==0L&&commission==0L&&(payout==null||payout==0L)))
        return JSONObject().put("entryCount",entries.size).put("stake",stake.toString())
            .put("commission",commission.toString()).put("savedDigit",saved?:JSONObject.NULL)
            .put("payout",payout?.toString()?:JSONObject.NULL)
    }
    suspend fun read(scope:String,action:JSONObject):JSONObject {
        require(validAction(scope,action))
        return container.database.withTransaction {
            val matches=resolve(action)
            val candidates=JSONArray()
            matches.take(3).forEach{candidates.put(it.json())}
            val kind=action.getString("kind")
            val result=JSONObject().put("scope",scope).put("status","ok").put("kind",kind)
                .put("matchCount",matches.size).put("matches",candidates)
            if(scope=="session_summary"){
                val date=LocalDate.parse(action.getString("date"));val session=DrawSession.valueOf(action.getString("session"))
                result.put("date",date.toString()).put("session",session.name)
                    .put("summary",if(matches.size==1)summary(kind,matches.single().id,date,session) else JSONObject.NULL)
            }
            result.put("observedAt",System.currentTimeMillis())
            check(result.toString().toByteArray(Charsets.UTF_8).size<=2400)
            result
        }
    }
}
