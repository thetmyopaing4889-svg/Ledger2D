package com.myanmar.ledger2d.feature.main

import android.content.Context
import com.myanmar.ledger2d.feature.cherryai.SmartSession
import android.util.AtomicFile
import com.myanmar.ledger2d.core.domain.QuickFormat
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.DirectEntryDraft
import com.myanmar.ledger2d.core.repository.DirectEntryScope
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.time.LocalDate
import java.util.UUID

internal fun directId()=UUID.randomUUID().toString()
internal data class DirectForm(
    val agent:Long,val customer:Long,val date:String,val session:DrawSession,val backdated:Boolean=false,
    val drafts:List<DirectEntryDraft> = listOf(DirectEntryDraft(directId(),"")),
    val active:String=drafts.first().id,
    val captureToken:String?=null,val reviewed:List<DirectEntryDraft> = emptyList(),
    val reviewedChat:String="",val saveToken:String?=null,
) {
    fun scope()=DirectEntryScope(agent,customer,LocalDate.parse(date),session,backdated)
}

/** Private, non-backed-up handoff. Both capture and Quick Entry use the main
 * process. Only explicit review confirmation publishes text to the journal.
 */
object DirectEntryJournal {
    private fun file(c:Context)=AtomicFile(File(c.noBackupFilesDir,"direct_import_form.json"))
    private fun encodeRows(rows:List<DirectEntryDraft>)=JSONArray().also{arr->
        rows.forEach{d->arr.put(JSONObject().put("id",d.id).put("body",d.body).put("format",d.format.name).put("origin",d.origin))}
    }
    private fun decodeRows(arr:JSONArray)=List(arr.length()){i->
        val d=arr.getJSONObject(i)
        DirectEntryDraft(d.getString("id"),d.getString("body"),QuickFormat.valueOf(d.getString("format")),d.getString("origin"))
    }
    private fun requireBounds(f:DirectForm){
        require(f.drafts.isNotEmpty()&&f.drafts.size+f.reviewed.size<=200)
        require((f.drafts+f.reviewed).sumOf{it.body.length.toLong()}<=250000L)
        require((f.drafts+f.reviewed).map{it.id}.distinct().size==f.drafts.size+f.reviewed.size)
        require(f.drafts.any{it.id==f.active})
        require(f.reviewed.isEmpty()||f.captureToken!=null)
        require(f.saveToken==null||f.captureToken==null)
        require(f.captureToken==null||f.captureToken.matches(Regex("[A-Za-z0-9_-]{1,80}")))
    }
    @Synchronized internal fun load(c:Context):DirectForm? {
        val raw=try{file(c).readFully()}catch(e:FileNotFoundException){return null}
        require(raw.size<=2_000_000)
        val j=JSONObject(raw.toString(Charsets.UTF_8))
        return DirectForm(j.getLong("agent"),j.getLong("customer"),j.getString("date"),
            DrawSession.valueOf(j.getString("session")),j.getBoolean("backdated"),
            decodeRows(j.getJSONArray("drafts")),j.getString("active"),
            j.optString("captureToken").ifEmpty{null},decodeRows(j.getJSONArray("reviewed")),
            j.optString("reviewedChat"),j.optString("saveToken").ifEmpty{null}).also(::requireBounds)
    }
    @Synchronized internal fun save(c:Context,f:DirectForm){
        requireBounds(f)
        val j=JSONObject().put("agent",f.agent).put("customer",f.customer).put("date",f.date)
            .put("session",f.session.name).put("backdated",f.backdated)
            .put("drafts",encodeRows(f.drafts)).put("active",f.active)
            .put("captureToken",f.captureToken?:"").put("reviewed",encodeRows(f.reviewed))
            .put("reviewedChat",f.reviewedChat).put("saveToken",f.saveToken?:"")
        val out=file(c);val stream=out.startWrite()
        try{stream.write(j.toString().toByteArray(Charsets.UTF_8));out.finishWrite(stream)}
        catch(e:Exception){out.failWrite(stream);throw e}
    }
    @JvmStatic @Synchronized fun captureToken(c:Context):String =
        runCatching{load(c)?.takeIf{it.reviewed.isEmpty()&&it.saveToken==null}?.captureToken.orEmpty()}.getOrDefault("")
    /** Discard only the uncommitted Quick Entry journal after a successful restore. */
    @JvmStatic @Synchronized internal fun clear(c:Context) {
        runCatching{load(c)?.captureToken?.let(SmartSession::forget)}
        file(c).delete()
    }
    @JvmStatic fun hasPendingCapture(c:Context):Boolean=captureToken(c).isNotEmpty()
    @JvmStatic @Synchronized fun cancelCapture(c:Context){
        val f=load(c)?:return
        if(f.captureToken!=null){
            save(c,f.copy(captureToken=null,reviewed=emptyList(),reviewedChat=""))
            SmartSession.forget(f.captureToken)
        }
    }
    @JvmStatic fun acceptReview(c:Context,batch:String,chat:String,rows:JSONArray):Boolean = acceptSourceReview(c,batch,chat,rows,"com.viber.voip")
    @JvmStatic fun requiresViberReview(row:JSONObject):Boolean =
        row.optBoolean("include") && (row.optBoolean("unlinked_capture") ||
            row.optString("kind")=="UNRECOGNIZED_NODE" || row.optBoolean("repeat") ||
            row.optBoolean("overlap_hint") || row.optBoolean("alias_hint"))
    @JvmStatic fun hasUncertainViberSelection(rows:JSONArray):Boolean =
        (0 until rows.length()).any{requiresViberReview(rows.getJSONObject(it))}
    @JvmStatic fun acceptSourceReview(c:Context,batch:String,chat:String,rows:JSONArray,pkg:String):Boolean =
        acceptSourceReview(c,batch,chat,rows,pkg,false)
    @JvmStatic @Synchronized fun acceptSourceReview(c:Context,batch:String,chat:String,rows:JSONArray,pkg:String,explicitUncertainReview:Boolean):Boolean {
        if(pkg=="com.viber.voip" && hasUncertainViberSelection(rows) && !explicitUncertainReview)return false
        if(pkg=="com.facebook.orca" && (0 until rows.length()).any{i->
            val row=rows.getJSONObject(i)
            row.optBoolean("unlinked_capture")||row.optBoolean("repeat")
        } && !explicitUncertainReview)return false
        val f=load(c)?:return false
        val token=f.captureToken?:return false
        if(token.startsWith("si_")){
            val t=SmartSession.current(token)?.snapshot?.target?:return false
            if(!explicitUncertainReview||t.chat!=chat||t.pkg!=pkg||t.agent!=f.agent||t.customer!=f.customer||
                t.date.toString()!=f.date||t.session!=f.session)return false
        }
        if(f.reviewed.isNotEmpty()||f.saveToken!=null||!batch.matches(Regex("[A-Za-z0-9_-]{1,100}"))||
            chat.isBlank()||chat.length>200||!pkg.matches(Regex("[a-zA-Z0-9_.]{1,100}")))return false
        val accepted=(0 until rows.length()).mapNotNull{i->
            val row=rows.getJSONObject(i)
            if(!row.optBoolean("include"))null
            else {
                val body=row.getString("body")
                // Final handoff guard: enforce both the review lock and structural media evidence.
                val structuralMedia=row.optBoolean("media_node")||DirectEntryTextPolicy.isMediaNode(
                    row.optString("view_id",""),row.optString("class",""),body,
                    row.optString("description",""),row.optString("parent_id",""),row.optString("parent_class",""))
                if(row.optBoolean("locked_excluded")||row.optString("kind")=="MEDIA_EXCLUDED"||
                    structuralMedia||DirectEntryTextPolicy.exclude("",body))return false
                DirectEntryDraft(token+"_"+i,body,origin="${if(pkg=="com.viber.voip") "viber" else pkg}/$batch/$i")
            }
        }
        if(accepted.isEmpty()||accepted.any{it.body.isBlank()})return false
        save(c,f.copy(reviewed=accepted,reviewedChat=chat))
        SmartSession.forget(token)
        return true
    }
}
