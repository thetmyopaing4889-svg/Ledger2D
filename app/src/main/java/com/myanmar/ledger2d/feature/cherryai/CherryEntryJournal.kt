package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import android.util.AtomicFile
import com.myanmar.ledger2d.core.domain.QuickFormat
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.model.ExpandedBet
import com.myanmar.ledger2d.core.repository.DirectEntryDraft
import com.myanmar.ledger2d.core.repository.DirectEntryReview
import com.myanmar.ledger2d.core.repository.DirectEntryScope
import java.io.File
import java.io.FileNotFoundException
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** One phone-private, no-backup journal. Only an explicitly approved attempt is persisted.
 * A process death between the Room commit and recording the local receipt can retry
 * the same native request ID, never mint another ID for that attempt.
 */
internal data class CherryEntryAttempt(val review:CherryEntryReview,val savedId:Long?=null,val additionalSavedIds:List<Long> = emptyList()){
    val savedIds get()=if(savedId==null)emptyList() else listOf(savedId)+additionalSavedIds
}
internal class CherryEntryJournal(context:Context) {
    private val file=AtomicFile(File(context.noBackupFilesDir,"cherry-ai-entry-attempt.json"))
    companion object { private val lock=Any(); private const val MAX_BYTES=65536 }
    fun load():CherryEntryAttempt?=synchronized(lock){read()}
    private fun read():CherryEntryAttempt? {
        val bytes=try{file.openRead().use{it.readNBytesCompat(MAX_BYTES+1)}}catch(e:FileNotFoundException){
            if(file.baseFile.exists()||File(file.baseFile.path+".bak").exists())throw e
            return null
        }
        check(bytes.size in 1..MAX_BYTES)
        return decode(JSONObject(String(bytes,Charsets.UTF_8)))
    }
    private fun java.io.InputStream.readNBytesCompat(limit:Int):ByteArray {
        val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096)
        while(out.size()<limit){val count=read(buffer,0,minOf(buffer.size,limit-out.size()));if(count<0)break;out.write(buffer,0,count)}
        return out.toByteArray()
    }
    fun begin(review:CherryEntryReview):CherryEntryAttempt=synchronized(lock){
        val existing=read()
        if(existing!=null){check(existing.review==review);return@synchronized existing}
        CherryEntryAttempt(review).also{write(it);check(read()==it)}
    }
    fun saved(review:CherryEntryReview,id:Long)=saved(review,listOf(id))
    fun saved(review:CherryEntryReview,ids:List<Long>)=synchronized(lock){
        require(ids.size==review.drafts.size&&ids.all{it>0}&&ids.distinct().size==ids.size&&(review.mutation==null||ids.single()==review.mutation.entryId))
        val existing=checkNotNull(read());check(existing.review==review&&(existing.savedIds.isEmpty()||existing.savedIds==ids))
        val saved=CherryEntryAttempt(review,ids.first(),ids.drop(1))
        write(saved);check(read()==saved)
    }
    fun clear(review:CherryEntryReview)=synchronized(lock){
        val existing=read()?:return@synchronized
        check(existing.review==review)
        file.delete()
        check(read()==null)
    }
    private fun write(attempt:CherryEntryAttempt){
        val bytes=encode(attempt).toString().toByteArray(Charsets.UTF_8)
        require(bytes.size in 1..MAX_BYTES)
        val output=file.startWrite()
        try{output.write(bytes);file.finishWrite(output)}
        catch(e:Exception){file.failWrite(output);throw e}
    }
    private fun encodeRows(bets:List<ExpandedBet>)=JSONArray().also{rows->
        bets.forEach{rows.put(JSONObject().put("digit",it.digit).put("amount",it.amount.toString()))}
    }
    private fun encode(attempt:CherryEntryAttempt):JSONObject {
        val r=attempt.review;val t=r.terms;val s=r.target;val batch=r.additionalDrafts.isNotEmpty();val m=r.mutation
        val action=JSONObject().put("agentId",s.agentId.toString()).put("customerId",s.customerId.toString())
            .put("date",s.date.toString()).put("session",s.session.name)
        if(batch)action.put("drafts",JSONArray().also{arr->r.drafts.forEach{arr.put(JSONObject().put("format",it.format.name).put("raw",it.body))}})
        else action.put("format",r.draft.format.name).put("raw",r.draft.body)
        val out=JSONObject().put("version",if(m!=null)3 else if(batch)2 else 1).put("requestId",r.requestId).put("action",action)
            .put("agentName",t.agentName).put("customerName",t.customerName).put("rate",t.payoutRate.toString())
            .put("commission",t.commissionRateBasisPoints).put("total",t.total.toString()).put("bets",encodeRows(t.bets))
        if(batch)out.put("individualBets",JSONArray().also{arr->t.individualBets.forEach{arr.put(encodeRows(it))}})
            .put("savedIds",JSONArray().also{arr->attempt.savedIds.forEach{arr.put(it.toString())}})
        else out.put("savedId",attempt.savedId?.toString()?:JSONObject.NULL)
        if(m!=null)out.put("mutation",JSONObject().put("operation",m.operation).put("entryId",m.entryId.toString())
            .put("beforeHash",m.beforeHash).put("beforeRaw",m.beforeRaw).put("beforeFormat",m.beforeFormat)
            .put("beforeBets",encodeRows(m.beforeBets)).put("beforeCommission",m.beforeCommission.toString())
            .put("afterCommission",m.afterCommission.toString()))
        return out
    }
    private fun decodeRows(rows:JSONArray):List<ExpandedBet>{
        check(rows.length() in 1..100)
        var last=""
        return (0 until rows.length()).map{i->
            val row=rows.getJSONObject(i);check(row.keys().asSequence().toSet()==setOf("digit","amount"))
            val digit=row.getString("digit");val amount=row.getString("amount").toLong()
            check(digit.matches(Regex("[0-9]{2}"))&&digit>last&&amount>0);last=digit
            ExpandedBet(digit,amount)
        }
    }
    private fun decode(o:JSONObject):CherryEntryAttempt {
        val version=o.get("version");check(version==1||version==2||version==3);val batch=version==2;val mutated=version==3
        val keys=setOf("version","requestId","action","agentName","customerName","rate","commission","total","bets")
        check(o.keys().asSequence().toSet()==keys+(if(batch)setOf("individualBets","savedIds") else if(mutated)setOf("savedId","mutation") else setOf("savedId")))
        val id=o.getString("requestId");check(UUID.fromString(id).toString()==id)
        val a=o.getJSONObject("action");check(if(batch)CherryEntryBatch.validAction(a) else CherryEntryDraft.validAction(a))
        val target=DirectEntryScope(a.getString("agentId").toLong(),a.getString("customerId").toLong(),
            LocalDate.parse(a.getString("date")),DrawSession.valueOf(a.getString("session")),false)
        val drafts=if(batch){
            val inputs=a.getJSONArray("drafts")
            (0 until inputs.length()).map{i->val d=inputs.getJSONObject(i)
                DirectEntryDraft("cherry_ai_batch_${i+1}",d.getString("raw"),QuickFormat.valueOf(d.getString("format")),"cherry_ai")}
        }else listOf(DirectEntryDraft("cherry_ai_preview",a.getString("raw"),QuickFormat.valueOf(a.getString("format")),"cherry_ai"))
        val m=if(mutated){
            val obj=o.getJSONObject("mutation")
            check(obj.keys().asSequence().toSet()==setOf("operation","entryId","beforeHash","beforeRaw","beforeFormat","beforeBets","beforeCommission","afterCommission"))
            val op=obj.getString("operation");check(op in setOf("edit","delete"))
            val eid=obj.getString("entryId").toLong();check(eid>0)
            val hash=obj.getString("beforeHash");check(hash.matches(Regex("[a-f0-9]{64}")))
            val beforeRaw=obj.getString("beforeRaw");check(beforeRaw.toByteArray(Charsets.UTF_8).size<=3200)
            val before=decodeRows(obj.getJSONArray("beforeBets"))
            val bc=obj.getString("beforeCommission").toLong();val ac=obj.getString("afterCommission").toLong()
            check(bc>=0&&ac>=0&&(op!="delete"||ac==0L))
            CherryMutationReview(op,eid,hash,beforeRaw,obj.getString("beforeFormat"),before,bc,ac)
        }else null
        val bets=if(m?.operation=="delete"){check(o.getJSONArray("bets").length()==0);emptyList()}else decodeRows(o.getJSONArray("bets"))
        val sum=bets.fold(0L){acc,b->Math.addExact(acc,b.amount)}
        check(sum==o.getString("total").toLong())
        val individual=if(batch){
            val groups=o.getJSONArray("individualBets");check(groups.length()==drafts.size)
            (0 until groups.length()).map{decodeRows(groups.getJSONArray(it))}.also{all->
                val combined=sortedMapOf<String,Long>()
                all.flatten().forEach{b->combined[b.digit]=Math.addExact(combined[b.digit]?:0L,b.amount)}
                check(combined.map{ExpandedBet(it.key,it.value)}==bets)
            }
        }else emptyList()
        val terms=DirectEntryReview(o.getString("agentName"),o.getString("customerName"),o.getString("rate").toLong(),
            o.getInt("commission"),bets,sum,individual)
        if(m!=null){
            check(terms.payoutRate>0&&terms.commissionRateBasisPoints in 0..10000&&
                m.beforeBets.fold(0L){acc,b->Math.addExact(acc,b.amount)}>0)
            check(m.operation!="delete"||(drafts.single().body=="delete"&&drafts.single().format==QuickFormat.MANUAL))
        }
        val saved=if(batch){
            val ids=o.getJSONArray("savedIds");check(ids.length()==0||ids.length()==drafts.size)
            (0 until ids.length()).map{ids.getString(it).toLong()}
        }else if(o.isNull("savedId"))emptyList() else listOf(o.getString("savedId").toLong())
        check(saved.all{it>0}&&saved.distinct().size==saved.size&&(m==null||saved.isEmpty()||saved.single()==m.entryId))
        return CherryEntryAttempt(CherryEntryReview(id,target,drafts.first(),terms,drafts.drop(1),m),saved.firstOrNull(),saved.drop(1))
    }
}
