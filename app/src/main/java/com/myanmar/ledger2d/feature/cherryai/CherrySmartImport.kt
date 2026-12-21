package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.BuildConfig
import com.myanmar.ledger2d.core.domain.DrawSchedule
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.feature.main.DirectEntryJournal
import com.myanmar.ledger2d.feature.main.DirectForm
import com.myanmar.ledger2d.feature.main.directId
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/** The model can propose a target. Only a separate foreground gesture may start a session. */
internal data class ImportTarget(
    val agent:Long, val customer:Long, val date:LocalDate, val session:DrawSession,
    val source:String, val chat:String
) {
    val pkg get()=when(source){
        "VIBER"->"com.viber.voip"
        "MESSENGER"->"com.facebook.orca"
        else->error("Invalid import source")
    }
    val start get()=if(session==DrawSession.MORNING) LocalTime.MIDNIGHT else DrawSchedule.morningBetCutoff
    val end get()=if(session==DrawSession.MORNING) DrawSchedule.morningBetCutoff else DrawSchedule.eveningResultTime
    val label get()="$date · "+(if(session==DrawSession.MORNING)"မနက်" else "ညနေ")+" · $start မှ $end မတိုင်မီ\n$source · $chat"
    fun valid()=agent>0 && customer>0 && source in setOf("VIBER","MESSENGER") &&
        date.year in 1900..9998 && DrawSchedule.isWeekday(date) &&
        chat.length in 1..200 && chat.trim()==chat && chat.isNotEmpty() &&
        chat.none{it.isISOControl()||it in '\u202a'..'\u202e'||it in '\u2066'..'\u2069'}
    suspend fun names(c:AppContainer):String? {
        if(!valid()||c.closedDays.isClosed(date))return null
        val a=c.agents.get(agent)?:return null
        val h=c.customers.get(customer)?.takeIf{it.agentId==agent}?:return null
        return "ဒိုင် ${a.name} (#$agent) · ထိုးသား ${h.name} (#$customer)"
    }
    suspend fun snapshot(c:AppContainer):ImportSnapshot=c.database.withTransaction {
        val identity=checkNotNull(names(c))
        val entries=c.database.betDao().getEntriesForCustomerDraw(customer,date,session)
            .map{it.entry}.filter{it.agentId==agent}.sortedBy{it.id}
        require(entries.size<=2000 && entries.sumOf{it.sourceText.length.toLong()}<=500000)
        ImportSnapshot(this,identity,entries.map{ImportRecord(it.id,it.updatedAt,it.sourceText)})
    }
    companion object {
        const val VIEW="SMART_IMPORT"
        val fields=setOf("view","agentId","customerId","date","session","sourceApp","chatName")
        fun from(a:JSONObject):ImportTarget?=runCatching {
            require(a.keys().asSequence().toSet()==fields && a.opt("view")==VIEW && fields.all{a.opt(it) is String})
            val identity=CherryDashboardRead.identityAction(a).put("customerId",a.getString("customerId"))
            require(CherryCustomerStatement.validAction(identity))
            ImportTarget(a.getString("agentId").toLong(),a.getString("customerId").toLong(),
                LocalDate.parse(a.getString("date")),DrawSession.valueOf(a.getString("session")),
                a.getString("sourceApp"),a.getString("chatName")).takeIf{it.valid()}
        }.getOrNull()
    }
}

internal data class ImportRecord(val id:Long,val updated:Long,val body:String)
internal data class ImportSnapshot(val target:ImportTarget,val names:String,val entries:List<ImportRecord>)

/** Ephemeral comparison evidence. Never serialize ledger text into the journal or Gateway. */
internal object SmartSession {
    data class Active(val token:String,val snapshot:ImportSnapshot,val startedAt:Long=android.os.SystemClock.elapsedRealtime()){
        fun validAt(now:Long)=now-startedAt in 0L until 15*60*1000L
    }
    @Volatile private var active:Active?=null
    fun current(token:String)=active?.takeIf{it.token==token&&it.validAt(android.os.SystemClock.elapsedRealtime())}
    fun forget(token:String){if(active?.token==token)active=null}
    fun free(form:DirectForm?)=form==null || (form.captureToken==null && form.saveToken==null &&
        form.reviewed.isEmpty() && form.drafts.size==1 && form.drafts.single().body.isEmpty() &&
        form.drafts.single().origin=="manual")
    fun begin(context:Context,snapshot:ImportSnapshot):DirectForm=synchronized(DirectEntryJournal){
        check(BuildConfig.CHERRY_AI_PREVIEW && snapshot.target.valid() && free(DirectEntryJournal.load(context)))
        val key="si_"+directId()
        val t=snapshot.target
        val form=DirectForm(t.agent,t.customer,t.date.toString(),t.session,captureToken=key)
        DirectEntryJournal.save(context,form)
        active=Active(key,snapshot)
        form
    }
}
