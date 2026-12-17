package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import org.json.JSONObject

internal data class CherryProfileAttempt(val review:CherryProfileReview,val savedId:Long?=null)
internal class CherryProfileJournal(context:Context){
    private val file=AtomicFile(File(context.noBackupFilesDir,"cherry-ai-profile-attempt.json"))
    companion object { private val lock=Any();private const val MAX_BYTES=8192 }
    fun load():CherryProfileAttempt?=synchronized(lock){read()}
    private fun read():CherryProfileAttempt?{
        val bytes=try{file.openRead().use{input->
            val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(1024)
            while(out.size()<=MAX_BYTES){val n=input.read(buffer,0,minOf(buffer.size,MAX_BYTES+1-out.size()));if(n<0)break;out.write(buffer,0,n)}
            out.toByteArray()
        }}catch(e:FileNotFoundException){
            if(file.baseFile.exists()||File(file.baseFile.path+".bak").exists())throw e
            return null
        }
        check(bytes.size in 1..MAX_BYTES)
        val o=JSONObject(String(bytes,Charsets.UTF_8))
        check(o.keys().asSequence().toSet()==setOf("version","id","action","previousName","parentName","rate","commission","snapshot","savedId")&&o.getInt("version")==1)
        fun optional(k:String)=if(o.isNull(k))null else o.getString(k)
        val r=CherryProfileReview(o.getString("id"),o.getString("action"),optional("previousName"),optional("parentName"),optional("rate")?.toLong(),
            if(o.isNull("commission"))null else o.getInt("commission"),o.getString("snapshot"))
        r.validate()
        val id=optional("savedId")?.toLong()
        check(id==null||(id>0&&(r.targetId==null||id==r.targetId)))
        return CherryProfileAttempt(r,id)
    }
    fun begin(review:CherryProfileReview):CherryProfileAttempt=synchronized(lock){
        review.validate()
        read()?.let{check(it.review==review);return@synchronized it}
        CherryProfileAttempt(review).also{write(it);check(read()==it)}
    }
    fun saved(review:CherryProfileReview,id:Long)=synchronized(lock){
        require(id>0&&(review.targetId==null||id==review.targetId))
        val old=checkNotNull(read());check(old.review==review&&(old.savedId==null||old.savedId==id))
        val attempt=CherryProfileAttempt(review,id);write(attempt);check(read()==attempt)
    }
    fun clear(review:CherryProfileReview)=synchronized(lock){
        val old=read()?:return@synchronized
        check(old.review==review);file.delete();check(read()==null)
    }
    private fun write(attempt:CherryProfileAttempt){
        val r=attempt.review;val bytes=JSONObject().put("version",1).put("id",r.requestId).put("action",r.actionJson)
            .put("previousName",r.previousName?:JSONObject.NULL).put("parentName",r.parentName?:JSONObject.NULL)
            .put("rate",r.rate?.toString()?:JSONObject.NULL).put("commission",r.commissionBasisPoints?:JSONObject.NULL)
            .put("snapshot",r.snapshot).put("savedId",attempt.savedId?.toString()?:JSONObject.NULL).toString().toByteArray(Charsets.UTF_8)
        require(bytes.size in 1..MAX_BYTES)
        val output=file.startWrite()
        try{output.write(bytes);file.finishWrite(output)}catch(e:Exception){file.failWrite(output);throw e}
    }
}
