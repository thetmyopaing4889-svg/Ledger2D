package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/** Scope-checked directory profile preview. This version never writes, edits rates or reveals contacts. */
internal object CherryDirectoryProfile {
    const val scope="directory_profile"
    private fun positive(v:Any?)=v is String&&v.matches(Regex("[1-9][0-9]{0,18}"))&&v.toLongOrNull()!=null
    private fun name(v:Any?)=v is String&&v.isNotBlank()&&v.trim()==v&&v.toByteArray(Charsets.UTF_8).size<=180&&v.none{it.code<32||it.code==127}
    private fun commission(v:Any?)=v is Int&&v in 0..10000
    private fun normalized(v:String)=Normalizer.normalize(v,Normalizer.Form.NFKC).trim().lowercase(Locale.ROOT)
    fun validAction(a:JSONObject):Boolean {
        val kind=a.opt("kind");val operation=a.opt("operation")
        if(kind !in setOf("agent","customer")||operation !in setOf("create","rename")||!name(a.opt("name")))return false
        val agent=kind=="agent";val create=operation=="create"
        val keys=setOf("kind","operation","name")+(if(agent)emptySet() else setOf("agentId"))+
            if(create)setOf(if(agent)"rate" else "commissionBasisPoints") else setOf("targetId")
        return a.keys().asSequence().toSet()==keys&&(agent||positive(a.opt("agentId")))&&
            if(create){if(agent)positive(a.opt("rate")) else commission(a.opt("commissionBasisPoints"))}else positive(a.opt("targetId"))
    }
    suspend fun prepare(container:AppContainer,a:JSONObject):JSONObject=container.database.withTransaction {
        require(validAction(a))
        val output=JSONObject().put("scope",scope).put("status","ok").put("action",JSONObject(a.toString()))
        fun reject(issue:String)=output.put("state","rejected").put("profile",JSONObject.NULL).put("issue",issue)
        val agent=a.getString("kind")=="agent";val create=a.getString("operation")=="create"
        val target=a.optString("targetId").toLongOrNull();val requested=a.getString("name")
        val duplicateKey=normalized(requested)
        if(duplicateKey.isBlank())return@withTransaction reject("invalid_existing")
        fun ready(old:String?,parent:String?,rate:Long?,bp:Int?):JSONObject {
            if((old!=null&&!name(old))||(parent!=null&&!name(parent))||(rate!=null&&rate<=0)||(bp!=null&&bp !in 0..10000))return reject("invalid_existing")
            return output.put("state","ready").put("issue",JSONObject.NULL).put("profile",JSONObject()
                .put("previousName",old?:JSONObject.NULL).put("parentName",parent?:JSONObject.NULL)
                .put("rate",rate?.toString()?:JSONObject.NULL).put("commissionBasisPoints",bp?:JSONObject.NULL))
        }
        if(agent){
            val old=target?.let{container.agents.get(it)}
            if(!create&&old==null)return@withTransaction reject("not_found")
            if(old?.name==requested)return@withTransaction reject("no_change")
            if(container.agents.observeAll().first().any{it.id!=target&&normalized(it.name)==duplicateKey})return@withTransaction reject("duplicate_name")
            ready(old?.name,null,if(create)a.getString("rate").toLong() else checkNotNull(old).rate,null)
        }else{
            val parentId=a.getString("agentId").toLong()
            val parent=container.agents.get(parentId)?:return@withTransaction reject("not_found")
            val old=target?.let{container.customers.get(it)}
            if(!create&&old==null)return@withTransaction reject("not_found")
            if(old!=null&&old.agentId!=parentId)return@withTransaction reject("wrong_parent")
            if(old?.name==requested)return@withTransaction reject("no_change")
            if(container.customers.getForAgent(parentId).any{it.id!=target&&normalized(it.name)==duplicateKey})return@withTransaction reject("duplicate_name")
            ready(old?.name,parent.name,null,if(create)a.getInt("commissionBasisPoints") else checkNotNull(old).commissionRateBasisPoints)
        }
    }
}
