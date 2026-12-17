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
internal data class CherryEntryAttempt(val review:CherryEntryReview,val savedId:Long?=null)
internal class CherryEntryJournal(context:Context) {
    private val file=AtomicFile(File(context.noBackupFilesDir,"cherry-ai-entry-attempt.json"))
    companion object { private val lock=Any(); private const val MAX_BYTES=32768 }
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
    fun saved(review:CherryEntryReview,id:Long)=synchronized(lock){
        require(id>0)
        val existing=checkNotNull(read());check(existing.review==review&&(existing.savedId==null||existing.savedId==id))
        val saved=CherryEntryAttempt(review,id)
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
    private fun encode(attempt:CherryEntryAttempt):JSONObject {
        val r=attempt.review;val t=r.terms;val s=r.target
        val action=JSONObject().put("agentId",s.agentId.toString()).put("customerId",s.customerId.toString())
            .put("date",s.date.toString()).put("session",s.session.name).put("format",r.draft.format.name).put("raw",r.draft.body)
        return JSONObject().put("version",1).put("requestId",r.requestId).put("action",action)
            .put("agentName",t.agentName).put("customerName",t.customerName).put("rate",t.payoutRate.toString())
            .put("commission",t.commissionRateBasisPoints).put("total",t.total.toString())
            .put("bets",JSONArray().also{rows->t.bets.forEach{rows.put(JSONObject().put("digit",it.digit).put("amount",it.amount.toString()))}})
            .put("savedId",attempt.savedId?.toString()?:JSONObject.NULL)
    }
    private fun decode(o:JSONObject):CherryEntryAttempt {
        check(o.keys().asSequence().toSet()==setOf("version","requestId","action","agentName","customerName","rate","commission","total","bets","savedId")&&o.get("version")==1)
        val id=o.getString("requestId")
        check(UUID.fromString(id).toString()==id)
        val a=o.getJSONObject("action");check(CherryEntryDraft.validAction(a))
        val target=DirectEntryScope(a.getString("agentId").toLong(),a.getString("customerId").toLong(),
            LocalDate.parse(a.getString("date")),DrawSession.valueOf(a.getString("session")),false)
        val draft=DirectEntryDraft("cherry_ai_preview",a.getString("raw"),QuickFormat.valueOf(a.getString("format")),"cherry_ai")
        val rows=o.getJSONArray("bets");check(rows.length() in 1..100)
        var sum=0L;var last=""
        val bets=(0 until rows.length()).map{i->
            val row=rows.getJSONObject(i);check(row.keys().asSequence().toSet()==setOf("digit","amount"))
            val digit=row.getString("digit");val amount=row.getString("amount").toLong()
            check(digit.matches(Regex("[0-9]{2}"))&&digit>last&&amount>0);last=digit;sum=Math.addExact(sum,amount)
            ExpandedBet(digit,amount)
        }
        check(sum==o.getString("total").toLong())
        val terms=DirectEntryReview(o.getString("agentName"),o.getString("customerName"),o.getString("rate").toLong(),
            o.getInt("commission"),bets,sum)
        val saved=if(o.isNull("savedId"))null else o.getString("savedId").toLong().also{check(it>0)}
        return CherryEntryAttempt(CherryEntryReview(id,target,draft,terms),saved)
    }
}
