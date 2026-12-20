package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.feature.main.HistoryUpdateState
import com.myanmar.ledger2d.core.repository.HistoryRecoverySummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Only the same in-memory Settings selection and update state as the native screen.
 * No preferences dump, error text, backup contents, filesystem paths or mutation. */
internal data class CherrySettingsSnapshot(
    val language: String, val agentId: Long, val customerId: Long,
    val history: HistoryUpdateState, val recovery: HistoryRecoverySummary?,
)

internal object CherrySettingsRead {
    val views=setOf("APP_SETTINGS","HISTORY_RECOVERY")
    fun valid(a:JSONObject)=a.opt("view") in views && a.keys().asSequence().toSet()==setOf("view")
    private fun name(value:String):String {
        require(value.isNotBlank()&&value.toByteArray(Charsets.UTF_8).size<=180&&value.none{it.code<32||it.code==127})
        return value
    }
    private fun profile(id:Long,label:String)=JSONObject().put("id",id.toString()).put("name",name(label))
    private suspend fun snapshot(source:()->CherrySettingsSnapshot)=withContext(Dispatchers.Main.immediate){source()}
    private suspend fun selection(container:AppContainer,s:CherrySettingsSnapshot):JSONObject {
        require(s.language in setOf("my","en"))
        val agent=if(s.agentId>0)container.agents.get(s.agentId)else null
        val customer=if(agent!=null&&s.customerId>0)container.customers.get(s.customerId)?.takeIf{it.agentId==agent.id}else null
        return JSONObject().put("language",s.language)
            .put("agent",agent?.let{profile(it.id,it.name)}?:JSONObject.NULL)
            .put("customer",customer?.let{profile(it.id,it.name)}?:JSONObject.NULL)
            .put("agentSelection",if(s.agentId<=0)"UNSET" else if(agent==null)"STALE" else "SELECTED")
            .put("customerSelection",if(s.customerId<=0)"UNSET" else if(customer==null)"STALE" else "SELECTED")
    }
    suspend fun describe(container:AppContainer,a:JSONObject,source:(()->CherrySettingsSnapshot)?):String? {
        if(!valid(a)||source==null)return null
        if(a.getString("view")=="HISTORY_RECOVERY")return "ဆက်တင်များ · အတိတ်ရလဒ် အပ်ဒိတ်အခြေအနေ (လက်ရှိ App session) ဖတ်ရန်"
        val s=snapshot(source)
        val selected=selection(container,s)
        fun label(key:String):String=selected.optJSONObject(key)?.let{it.getString("name")+" (#"+it.getString("id")+")"}?:selected.getString(key+"Selection")
        return "ဆက်တင်များ · အမြဲပြမည့် ရွေးချယ်မှု\nဒိုင် ${label("agent")}\nထိုးသား ${label("customer")}\nဘာသာစကား ${s.language}\nဖတ်ရန်သာ"
    }
    private fun recovery(s:CherrySettingsSnapshot):JSONObject {
        val state=when(s.history){
            HistoryUpdateState.Idle->"IDLE"
            HistoryUpdateState.Working->"WORKING"
            is HistoryUpdateState.Success->"FINISHED"
            is HistoryUpdateState.Error->"ERROR"
        }
        val r=if(state=="FINISHED")checkNotNull(s.recovery)else null
        val details=r?.let{
            JSONObject().put("initial",it.initial).put("from",it.from.toString()).put("through",it.through.toString())
                .put("history",it.history).put("daily",it.daily).put("winners",it.winners)
                .put("pending",it.pending).put("conflicts",it.conflicts).put("sourceUnavailable",it.sourceUnavailable)
        }
        return JSONObject().put("state",state).put("result",details?:JSONObject.NULL)
    }
    suspend fun read(container:AppContainer,a:JSONObject,approved:String,source:(()->CherrySettingsSnapshot)?):JSONObject {
        require(valid(a)&&source!=null)
        val before=snapshot(source)
        val result=if(a.getString("view")=="APP_SETTINGS")selection(container,before)else recovery(before)
        check(describe(container,a,source)==approved)
        check(snapshot(source)==before)
        return JSONObject().put("scope","dashboard_detail").put("status","ok").put("action",a)
            .put("observedAt",System.currentTimeMillis()).put("settings",result)
    }
}
