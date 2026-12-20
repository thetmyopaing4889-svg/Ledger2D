package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import com.myanmar.ledger2d.core.repository.RebateCommitAfterExportException
import com.myanmar.ledger2d.feature.main.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal data class CherrySettlementReceipt(val kind:String,val state:String,val pages:Int=0){
    fun message()=when(state){
        "saved"->if(kind=="customer")"JPEG $pages ပုံ သိမ်းပြီး ကော်မရှင်မှတ်တမ်း အတည်ပြုပြီးပါပြီ။" else "ဒိုင်စာရင်းရှင်းတမ်း JPEG $pages ပုံ သိမ်းပြီးပါပြီ။"
        "rebate_pending"->"JPEG $pages ပုံ သိမ်းပြီးသော်လည်း ကော်မရှင်မှတ်တမ်း မသိမ်းနိုင်သေးပါ။ မူရင်းစာရင်းရှင်းတမ်းတွင် ပြန်စစ်ပါ။ ထပ်မထုတ်ပါနှင့်။"
        "stale"->"စာရင်း သို့မဟုတ် အတည်ပြုချက် ပြောင်းသွားပါပြီ။ မသိမ်းပါ။ Preview အသစ် ပြန်ယူပါ။"
        "blocked"->"ယခင်ထုတ်ထားသော JPEG သို့မဟုတ် ကော်မရှင်မှတ်တမ်းကို အရင်ပြန်စစ်ပါ။ ယခု မသိမ်းပါ။"
        else->"JPEG သိမ်းမှုရလဒ် မသေချာပါ။ Gallery နှင့် မူရင်းစာရင်းကို ပြန်စစ်ပါ။ အလိုအလျောက် ထပ်မထုတ်ပါ။"
    }
}

/** Local outcome metadata only. The existing CustomerRebateRepository remains authoritative for rebate recovery. */
internal class CherrySettlementJournal(context:Context,private val kind:String) {
    init{require(kind in setOf("agent","customer"))}
    private val prefs=context.applicationContext.getSharedPreferences("cherry_settlement_receipt_"+kind,Context.MODE_PRIVATE)
    companion object {private val lock=Any();private val active=mutableSetOf<String>()}
    private val unresolved=setOf("started","uncertain","rebate_pending")
    fun receipt():CherrySettlementReceipt?=synchronized(lock){
        when(val state=prefs.getString("state",null)){
            "saved","rebate_pending"->CherrySettlementReceipt(kind,state,prefs.getInt("pages",0))
            "started","uncertain"->CherrySettlementReceipt(kind,"uncertain")
            else->null
        }
    }
    fun begin(id:String,pages:Int):Boolean=synchronized(lock){
        if(kind in active||prefs.getString("id",null)==id||prefs.getString("state",null) in unresolved||pages<=0)return@synchronized false
        if(!prefs.edit().putString("id",id).putString("state","started").putInt("pages",pages).commit())return@synchronized false
        active.add(kind);true
    }
    fun finish(id:String,result:CherrySettlementReceipt):CherrySettlementReceipt=synchronized(lock){
        if(kind !in active||prefs.getString("id",null)!=id||result.kind!=kind)return@synchronized CherrySettlementReceipt(kind,"uncertain")
        val committed=try{prefs.edit().putString("state",result.state).putInt("pages",result.pages).commit()}catch(_:Exception){false}
        finally{active.remove(kind)}
        if(committed)result else CherrySettlementReceipt(kind,"uncertain")
    }
    // Customer acknowledgement is permitted only after the repository has no unresolved operations.
    fun acknowledgeUncertain(noPendingRebates:Boolean):Boolean=synchronized(lock){
        if(kind in active||prefs.getString("state",null) !in unresolved||kind=="customer"&&!noPendingRebates)return@synchronized false
        prefs.edit().putString("state","acknowledged").commit()
    }
}

internal suspend fun exportReviewedAgentSettlement(
    context:Context,vm:LedgerViewModel,review:CherrySettlementReview.Agent,renderer:AgentSettlementJpegRenderer,
    save:(Context,AgentSettlementJpegRenderer)->Int=AgentSettlementJpegExporter::save,
):CherrySettlementReceipt=withContext(NonCancellable+Dispatchers.IO){
    val kind="agent"
    val current=runCatching{
        val agent=vm.agent(review.agentId).first()
        agent?.name==review.agentName&&vm.agentSettlementJpeg(review.agentId,review.agentName,review.range,review.session)==review.document
    }.getOrDefault(false)
    if(!current||renderer.document!=review.document||renderer.pageCount<=0)return@withContext CherrySettlementReceipt(kind,"stale")
    val journal=CherrySettlementJournal(context,kind)
    if(!journal.begin(review.id,renderer.pageCount))return@withContext CherrySettlementReceipt(kind,"blocked")
    val result=try{
        val pages=save(context.applicationContext,renderer)
        if(pages==renderer.pageCount)CherrySettlementReceipt(kind,"saved",pages) else CherrySettlementReceipt(kind,"uncertain")
    }catch(_:Exception){CherrySettlementReceipt(kind,"uncertain")}
    journal.finish(review.id,result)
}

internal suspend fun exportReviewedCustomerSettlement(
    context:Context,vm:LedgerViewModel,review:CherrySettlementReview.Customer,renderer:CustomerSettlementJpegRenderer,
    rate:Int,basisPoints:Int?,
    save:(Context,CustomerSettlementJpegRenderer,String)->Int={c,r,base->CustomerSettlementJpegExporter.save(c,r,base)},
):CherrySettlementReceipt=withContext(NonCancellable+Dispatchers.IO){
    val kind="customer"
    val snapshot=review.source.rebateSnapshot?:return@withContext CherrySettlementReceipt(kind,"stale")
    val valid=runCatching{
        val customer=vm.customer(review.customerId).first()
        val agent=vm.agent(review.agentId).first()
        check(customer?.agentId==review.agentId&&customer?.name==snapshot.customerName&&agent?.name==review.agentName)
        check(snapshot.records.all{it.entry.agentId==review.agentId}&&snapshot.previous.all{it.agentId==review.agentId})
        review.proposedRebateBasisPoints?.let{check(rate==it&&basisPoints==it.takeIf{value->value>0})}
        check(rate==(basisPoints?:0)&&renderer.pageCount>0&&CustomerSettlementCalculator.build(review.source,basisPoints)==renderer.document)
        check(vm.prepareCustomerRebateStatement(review.customerId,review.range,review.session)==snapshot)
        vm.validateCustomerRebateAllocation(snapshot,rate,renderer.document.rebateAmount)
        true
    }.getOrDefault(false)
    if(!valid)return@withContext CherrySettlementReceipt(kind,"stale")
    if(runCatching{vm.pendingCustomerRebateExports(review.customerId)}.getOrDefault(true))return@withContext CherrySettlementReceipt(kind,"blocked")
    val journal=CherrySettlementJournal(context,kind)
    if(!journal.begin(review.id,renderer.pageCount))return@withContext CherrySettlementReceipt(kind,"blocked")
    val result=try{
        val pages=vm.exportReviewedCustomerRebateStatement(snapshot,rate,renderer.document.rebateAmount,renderer.pageCount){base->
            save(context.applicationContext,renderer,base)
        }
        if(pages==renderer.pageCount)CherrySettlementReceipt(kind,"saved",pages) else CherrySettlementReceipt(kind,"uncertain")
    }catch(error:RebateCommitAfterExportException){
        CherrySettlementReceipt(kind,"rebate_pending",error.pages)
    }catch(_:Exception){CherrySettlementReceipt(kind,"uncertain")}
    journal.finish(review.id,result)
}
