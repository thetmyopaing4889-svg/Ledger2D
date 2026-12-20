package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/** Native period statements, with account/draw pages and separate directional dues. */
internal object CherryPeriodBreakdown {
    val views=setOf("AGENT_PERIOD","CUSTOMER_PERIOD")
    private const val pageSize=10
    private const val maxDrawRows=2000
    fun valid(a:JSONObject,extended:Boolean=true):Boolean {
        val agent=a.opt("view")=="AGENT_PERIOD"
        if(!agent&&a.opt("view")!="CUSTOMER_PERIOD")return false
        if(!agent&&!a.has("agentId")||agent&&a.has("customerId"))return false
        if(a.opt("breakdown") !in setOf("ACCOUNT","DRAW"))return false
        val keys=setOf("view","start","end","breakdown")+
            (if(a.has("agentId"))setOf("agentId")else emptySet())+
            (if(a.has("customerId"))setOf("customerId")else emptySet())+
            (if(a.has("session"))setOf("session")else emptySet())+
            (if(a.has("offset"))setOf("offset","snapshot")else emptySet())
        if(a.keys().asSequence().toSet()!=keys)return false
        if(a.has("offset")){
            val offset=a.opt("offset")
            if(offset !is Int||offset !in pageSize..maxDrawRows||offset%pageSize!=0||
                (a.opt("snapshot") as? String)?.matches(Regex("[a-f0-9]{64}"))!=true)return false
        }
        val action=JSONObject().put("agentId",if(a.has("agentId"))a.opt("agentId")else "1")
            .put("start",a.opt("start")).put("end",a.opt("end"))
        if(a.has("session"))action.put("session",a.opt("session"))
        val maxDays=if(extended)366L else 31L
        return if(a.has("customerId"))CherryCustomerStatement.validAction(action.put("customerId",a.opt("customerId")),maxDays)
            else CherryAgentReport.validAction(action.put("view","REPORT"),maxDays)
    }
    suspend fun describe(container:AppContainer,a:JSONObject):String? {
        if(!valid(a))return null
        val agent=if(a.has("agentId")){
            val value=container.agents.get(a.getString("agentId").toLong())?:return null
            "ဒိုင် ${value.name} (#${value.id})"
        }else "မှတ်တမ်းတင်ထားသော ဒိုင်အားလုံး (ဒိုင်တစ်ဦးစီ၏ ပေးရန်/ရရန် သီးခြား)"
        val customer=if(a.has("customerId")){
            val c=container.customers.get(a.getString("customerId").toLong())?:return null
            "\nထိုးသား ${c.name} (#${c.id}) · မှတ်တမ်းတင်ထားသော ဒိုင်အလိုက်"
        }else if(a.getString("view")=="CUSTOMER_PERIOD")"\nဤဒိုင်အောက် မှတ်တမ်းတင်ထားသော ထိုးသားအားလုံး" else ""
        val session=when(a.optString("session")){"MORNING"->"မနက်ပွဲ";"EVENING"->"ညနေပွဲ";else->"နှစ်ပွဲလုံး"}
        val grouping=if(a.getString("breakdown")=="DRAW")"ပွဲအလိုက်" else "လူတစ်ဦးစီ စုစုပေါင်း"
        return "$agent$customer\n${a.getString("start")} — ${a.getString("end")} · $session\nစာရင်းအစီရင်ခံစာ $grouping · စာမျက်နှာ ${a.optInt("offset",0)/pageSize+1}"
    }
    private fun known(value:Long,completed:Int):Any=if(completed>0)value.toString()else JSONObject.NULL
    private fun agentTotals(rows:List<AgentStatementDraw>):JSONObject {
        val t=AgentStatementCalculator.summarize(rows)
        val (pay,receive)=AgentStatementCalculator.settlementByAgent(rows)
        return JSONObject().put("drawRows",t.draws).put("completed",t.completedDraws).put("pending",t.pendingDraws)
            .put("slots",t.digitSlots.toString()).put("stake",t.totalStake.toString()).put("completedStake",t.completedStake.toString())
            .put("commission",t.savedNetCommission.toString()).put("completedCommission",t.completedNetCommission.toString())
            .put("winningStake",known(t.winningStake,t.completedDraws)).put("payout",known(t.payout,t.completedDraws))
            .put("userPays",known(pay,t.completedDraws)).put("userReceives",known(receive,t.completedDraws))
    }
    private fun customerTotals(rows:List<StatementDraw>):JSONObject {
        val t=CustomerStatementCalculator.totals(rows)
        val (receive,pay)=CustomerStatementCalculator.settlementByCustomer(rows)
        return JSONObject().put("drawRows",t.drawsWithBets).put("completed",t.completedDraws).put("pending",t.awaitingDraws)
            .put("slots",t.slots.toString()).put("stake",t.totalBet.toString()).put("completedStake",t.completedBet.toString())
            .put("winningStake",known(t.winningStake,t.completedDraws)).put("payout",known(t.payout,t.completedDraws))
            .put("customerWinLoss",known(t.customerWinLoss,t.completedDraws))
            .put("userPays",known(pay,t.completedDraws)).put("userReceives",known(receive,t.completedDraws))
    }
    private fun label(id:Long,n:String?):String {
        val v=n?:"#"+id
        require(v.isNotBlank()&&v.toByteArray(Charsets.UTF_8).size<=180&&v.none{it.code<32||it.code==127})
        return v
    }
    private fun row(id:Long,name:String,totals:JSONObject,date:LocalDate?=null,session:DrawSession?=null,winner:String?=null)=
        JSONObject().put("id",id.toString()).put("name",name).put("totals",totals).also{
            if(date!=null)it.put("date",date.toString()).put("session",checkNotNull(session).name).put("winner",winner?:JSONObject.NULL)
        }
    suspend fun read(container:AppContainer,a:JSONObject,out:JSONObject){
        require(valid(a))
        val start=LocalDate.parse(a.getString("start"));val end=LocalDate.parse(a.getString("end"))
        val session=(a.opt("session") as? String)?.let{DrawSession.valueOf(it)}
        val aid=a.optString("agentId","-1").toLong()
        val cid=a.optString("customerId","-1").toLong()
        val db=container.database;val dao=db.betDao()
        val byDraw=a.getString("breakdown")=="DRAW"
        val winners=db.winningNumberDao().getAll().filter{it.date in start..end}.associate{
            check(it.digit.matches(Regex("[0-9]{2}")));(it.date to it.session) to it.digit
        }
        val summary:JSONObject
        val rows:List<JSONObject>
        val jobs:Int
        val completedJobs:Int
        val accountCount:Int
        if(a.getString("view")=="AGENT_PERIOD"){
            val stakes=dao.agentStatementRatedRows(aid,start,end).filter{session==null||it.drawSession==session}.map{
                check((aid==-1L||it.agentId==aid)&&it.agentId>0&&it.customerId>0&&it.amount>=0&&it.payoutRate>0&&it.slotCount>0&&it.digit.matches(Regex("[0-9]{2}")))
                AgentRatedStake(it.agentId,it.customerId,it.drawDate,it.drawSession,it.digit,it.amount,it.payoutRate,it.slotCount)
            }
            val commission=dao.agentStatementCommissionRows(aid,start,end).filter{session==null||it.drawSession==session}.map{
                check((aid==-1L||it.agentId==aid)&&it.agentId>0&&it.customerId>0&&it.commission>=0)
                AgentSavedCommission(it.agentId,it.customerId,it.drawDate,it.drawSession,it.commission)
            }
            val statement=AgentStatementCalculator.build(stakes,commission,winners,session)
            val draws=statement.draws
            require(draws.size<=maxDrawRows)
            val groups=draws.groupBy{it.agentId}.toSortedMap()
            val names=groups.keys.associateWith{label(it,container.agents.get(it)?.name)}
            summary=agentTotals(draws);accountCount=groups.size
            val jobGroups=draws.groupBy{it.date to it.session}
            jobs=jobGroups.size;completedJobs=jobGroups.values.count{g->g.all{it.resultKnown}}
            rows=if(byDraw)draws.sortedWith(compareBy<AgentStatementDraw>{it.date}.thenBy{it.session.ordinal}.thenBy{it.agentId}).map{
                row(it.agentId,names.getValue(it.agentId),agentTotals(listOf(it)),it.date,it.session,it.winner)
            }else groups.map{(id,group)->row(id,names.getValue(id),agentTotals(group))}
        }else{
            val stakes=dao.statementRatedRows(aid,cid,start,end).filter{session==null||it.drawSession==session}.map{
                check((cid==-1L||it.customerId==cid)&&it.customerId>0&&it.amount>=0&&it.payoutRate>0&&it.slotCount>0&&it.digit.matches(Regex("[0-9]{2}")))
                StatementStake(it.customerId,it.drawDate,it.drawSession,it.digit,it.payoutRate,it.amount,it.slotCount)
            }
            val statement=CustomerStatementCalculator.build(stakes,winners,session)
            val draws=statement.draws
            require(draws.size<=maxDrawRows)
            val groups=draws.groupBy{it.customerId}.toSortedMap()
            val names=groups.keys.associateWith{label(it,container.customers.get(it)?.name)}
            summary=customerTotals(draws);accountCount=groups.size
            val counts=statementDrawCounts(draws);jobs=counts.jobs;completedJobs=counts.completed
            rows=if(byDraw)draws.sortedWith(compareBy<StatementDraw>{it.date}.thenBy{it.session.ordinal}.thenBy{it.customerId}).map{
                row(it.customerId,names.getValue(it.customerId),customerTotals(listOf(it)),it.date,it.session,it.winner)
            }else groups.map{(id,group)->row(id,names.getValue(id),customerTotals(group))}
        }
        // Full native summary is authoritative even when only one page of detail is returned.
        val fingerprint=MessageDigest.getInstance("SHA-256").digest(
            JSONObject().put("summary",summary).put("rows",JSONArray(rows)).put("jobs",jobs)
                .put("completedJobs",completedJobs).toString().toByteArray(Charsets.UTF_8)
        ).joinToString(""){(it.toInt() and 255).toString(16).padStart(2,'0')}
        val offset=a.optInt("offset",0)
        if(a.has("snapshot"))check(a.getString("snapshot")==fingerprint&&offset<rows.size)
        out.put("summary",summary).put("jobs",jobs).put("completedJobs",completedJobs).put("accountCount",accountCount)
            .put("rowCount",rows.size).put("rows",JSONArray(rows.drop(offset).take(pageSize)))
            .put("snapshot",fingerprint).put("nextOffset",if(offset+pageSize<rows.size)offset+pageSize else JSONObject.NULL)
    }
}
