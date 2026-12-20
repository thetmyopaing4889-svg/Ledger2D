package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.core.domain.StatementRange
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.feature.main.AgentSettlementDocument
import com.myanmar.ledger2d.feature.main.CustomerSettlementCalculator
import com.myanmar.ledger2d.feature.main.CustomerSettlementSource
import com.myanmar.ledger2d.feature.main.LedgerViewModel
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

internal sealed class CherrySettlementReview {
    abstract val id:String
    abstract val agentId:Long
    abstract val agentName:String
    abstract val range:StatementRange
    abstract val session:DrawSession?
    data class Agent(override val id:String,override val agentId:Long,override val agentName:String,
        override val range:StatementRange,override val session:DrawSession?,val document:AgentSettlementDocument):CherrySettlementReview()
    data class Customer(override val id:String,override val agentId:Long,override val agentName:String,
        override val range:StatementRange,override val session:DrawSession?,val customerId:Long,val source:CustomerSettlementSource,val proposedRebateBasisPoints:Int?=null):CherrySettlementReview()
    fun label()="ဒိုင် $agentName (#$agentId) • ${range.start} — ${range.end} • ${session?.name?:"နှစ်ပွဲလုံး"}"
}

internal data class CherryPreparedSettlement(val response:JSONObject,val review:CherrySettlementReview?=null)

internal object CherrySettlementPreview {
    const val agentScope="agent_settlement_preview"
    const val customerScope="customer_settlement_preview"
    val scopes=setOf(agentScope,customerScope)
    fun identityAction(scope:String,a:JSONObject)=JSONObject(a.toString()).also{if(scope==agentScope)it.put("view","REPORT") else if(scope==customerScope)it.remove("rebateBasisPoints")}
    fun validAction(scope:String,a:JSONObject,proposal:Boolean=false,optionalRate:Boolean=false)=when(scope){
        agentScope->!a.has("view")&&CherryAgentReport.validAction(identityAction(scope,a))
        customerScope->if(proposal&&!(optionalRate&&!a.has("rebateBasisPoints"))) a.opt("rebateBasisPoints") is Int && a.getInt("rebateBasisPoints") in 0..10000 && CherryCustomerStatement.validAction(identityAction(scope,a)) else CherryCustomerStatement.validAction(a)
        else->false
    }
    private fun unavailable(scope:String)=CherryPreparedSettlement(JSONObject().put("scope",scope).put("status","unavailable"))

    suspend fun prepare(vm:LedgerViewModel,scope:String,a:JSONObject,proposal:Boolean=false,optionalRate:Boolean=false):CherryPreparedSettlement {
        require(validAction(scope,a,proposal,optionalRate))
        return try{withTimeout(8000){withContext(Dispatchers.IO){
            val aid=a.getString("agentId").toLong()
            val agent=vm.agent(aid).first()?:return@withContext unavailable(scope)
            val range=StatementRange(LocalDate.parse(a.getString("start")),LocalDate.parse(a.getString("end")))
            val session=if(a.has("session"))DrawSession.valueOf(a.getString("session")) else null
            val id=UUID.randomUUID().toString()
            val review=if(scope==agentScope){
                val document=vm.agentSettlementJpeg(aid,agent.name,range,session)
                CherrySettlementReview.Agent(id,aid,agent.name,range,session,document)
            }else{
                val cid=a.getString("customerId").toLong()
                val customer=vm.customer(cid).first()?:return@withContext unavailable(scope)
                // The existing customer JPEG is customer-wide, not agent-filtered.
                // Never silently include another recorded agent or clear their rebate.
                if(customer.agentId!=aid||vm.pendingCustomerRebateExports(cid))return@withContext unavailable(scope)
                val snapshot=vm.prepareCustomerRebateStatement(cid,range,session)
                if(snapshot.customerName!=customer.name||snapshot.agentNames[aid]!=agent.name||
                    snapshot.records.any{it.entry.agentId!=aid}||snapshot.previous.any{it.agentId!=aid})return@withContext unavailable(scope)
                val source=CustomerSettlementSource(snapshot.customerName,range,snapshot.records,
                    snapshot.winners.mapValues{it.value.digit},session,snapshot)
                val rate=if(proposal&&a.has("rebateBasisPoints"))a.getInt("rebateBasisPoints") else null
                val document=CustomerSettlementCalculator.build(source,rate?.takeIf{it>0})
                if(rate!=null)vm.validateCustomerRebateAllocation(snapshot,rate,document.rebateAmount)
                CherrySettlementReview.Customer(id,aid,agent.name,range,session,cid,source,rate)
            }
            CherryPreparedSettlement(JSONObject().put("scope",scope).put("status","ok").put("action",a).put("state","ready"),review)
        }}}catch(_:TimeoutCancellationException){unavailable(scope)}
        catch(e:CancellationException){throw e}
        catch(_:Exception){unavailable(scope)}
    }
}
