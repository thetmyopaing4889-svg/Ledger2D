package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import com.myanmar.ledger2d.feature.main.VoucherGalleryExporter
import com.myanmar.ledger2d.feature.main.VoucherRenderer
import com.myanmar.ledger2d.feature.main.voucherDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal data class CherryVoucherReceipt(val state:String,val pages:Int=0) {
    fun message()=when(state){
        "saved"->"Gallery › Cherry 2D Ledger တွင် JPEG $pages ပုံ သိမ်းပြီးပါပြီ။"
        "stale"->"ရွေးထားသောစာရင်း ပြောင်းသွားပါပြီ။ ယခု မသိမ်းပါ။ စာရင်းအသစ် ပြန်ရွေးပါ။"
        "blocked"->"ယခင် JPEG သိမ်းမှုကို Gallery ထဲတွင် စစ်ပြီးမှ အသစ်ပြုလုပ်ပါ။ ယခု မသိမ်းပါ။"
        else->"JPEG သိမ်းမှုရလဒ် မသေချာပါ။ Gallery ကို အရင်စစ်ပါ။ အလိုအလျောက် ထပ်မသိမ်းပါ။"
    }
}

/** Stores only an attempt UUID and outcome metadata; no raw ledger data or JPEG bytes. */
internal class CherryVoucherJournal(context:Context) {
    private val prefs=context.applicationContext.getSharedPreferences("cherry_voucher_review_receipt",Context.MODE_PRIVATE)
    companion object {
        private val lock=Any()
        private var active:String?=null
    }
    fun receipt():CherryVoucherReceipt?=synchronized(lock){
        when(prefs.getString("state",null)){
            "saved"->CherryVoucherReceipt("saved",prefs.getInt("pages",0))
            "started","uncertain"->CherryVoucherReceipt("uncertain")
            else->null
        }
    }
    fun begin(id:String,pages:Int):Boolean=synchronized(lock){
        if(active!=null||prefs.getString("id",null)==id||prefs.getString("state",null) in setOf("started","uncertain")||pages<=0)return@synchronized false
        if(!prefs.edit().putString("id",id).putString("state","started").putInt("pages",pages).commit())return@synchronized false
        active=id
        true
    }
    fun finish(id:String,result:CherryVoucherReceipt):CherryVoucherReceipt=synchronized(lock){
        if(active!=id||prefs.getString("id",null)!=id)return@synchronized CherryVoucherReceipt("uncertain")
        val saved=try{prefs.edit().putString("state",result.state).putInt("pages",result.pages).commit()}
        catch(_:Exception){false}finally{active=null}
        if(saved)result else CherryVoucherReceipt("uncertain")
    }
    /** Owner explicitly acknowledges an ambiguous prior result only after checking Gallery. */
    fun acknowledgeUncertain():Boolean=synchronized(lock){
        if(active!=null||prefs.getString("state",null) !in setOf("started","uncertain"))return@synchronized false
        // Keep last id so the same review cannot resume.
        prefs.edit().putString("state","acknowledged").commit()
    }
}

/** Called only from the original native export button after permission and preview. */
internal suspend fun exportReviewedVoucher(
    context:Context,nativeRead:CherryNativeRead,review:CherryVoucherReview,renderer:VoucherRenderer,
    save:(Context,VoucherRenderer)->Int=VoucherGalleryExporter::save,
):CherryVoucherReceipt=withContext(NonCancellable+Dispatchers.IO){
    val expected=voucherDocument(review.customerName,review.date,review.session,review.entries)
    if(renderer.document!=expected||renderer.pageCount<=0||
        !runCatching{nativeRead.voucherStillCurrent(review)}.getOrDefault(false))return@withContext CherryVoucherReceipt("stale")
    val journal=CherryVoucherJournal(context)
    if(!journal.begin(review.id,renderer.pageCount))return@withContext CherryVoucherReceipt("blocked")
    val result=try {
        val count=save(context.applicationContext,renderer)
        if(count==renderer.pageCount&&count>0)CherryVoucherReceipt("saved",count) else CherryVoucherReceipt("uncertain")
    }catch(_:Exception){CherryVoucherReceipt("uncertain")}
    journal.finish(review.id,result)
}
