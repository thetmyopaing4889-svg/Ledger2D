package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import com.myanmar.ledger2d.AppContainer
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONObject

/** Local-only approval marker. Contains no action JSON, names, amounts, or executable review. */
internal data class CherrySettingApproval(val kind:String,val auditKey:String,val fingerprint:String) {
    init {
        val prefix=auditKey.substringBefore(':')
        require(when(kind){
            "commission"->prefix in setOf("DRAW_OVERRIDE","FORWARD","BULK_DRAW","BULK_FORWARD")
            "payout"->prefix=="PAYOUT"
            "rule"->prefix=="RULE"
            else->false
        })
        val id=auditKey.substringAfter(':')
        require(UUID.fromString(id).toString()==id)
        require(fingerprint.matches(Regex("[a-f0-9]{64}")))
    }
    companion object {
        private fun receiptHash(entity:Long,detail:String)=MessageDigest.getInstance("SHA-256")
            .digest(("$entity:"+detail).toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
        fun commission(r:CherryCommissionReview):CherrySettingApproval {
            val a=JSONObject(r.action)
            val prefix=if(CherryCommissionChange.bulk(a))a.getString("mode") else if(CherryCommissionChange.forward(a))"FORWARD" else "DRAW_OVERRIDE"
            return CherrySettingApproval("commission","$prefix:${r.requestId}",receiptHash(a.getString(if(CherryCommissionChange.bulk(a))"agentId" else "customerId").toLong(),r.digest+":"+r.action))
        }
        fun payout(r:CherryPayoutReview)=CherrySettingApproval("payout","PAYOUT:${r.requestId}",receiptHash(JSONObject(r.action).getString("agentId").toLong(),r.digest+":"+r.action))
        fun rule(r:CherryRuleReview):CherrySettingApproval {
            val a=JSONObject(r.action)
            return CherrySettingApproval("rule","RULE:${r.requestId}",receiptHash(a.getString(if(a.has("customerId"))"customerId" else "agentId").toLong(),r.digest+":"+r.action))
        }
    }
    /** Receipt proves a historical transaction, not that current settings still equal that transaction. */
    suspend fun lookup(c:AppContainer):Long? {
        val dao=c.database.auditDao()
        val event=when(kind){
            "commission"->dao.cherryCommissionReceipt(auditKey)
            "payout"->dao.cherryPayoutReceipt(auditKey)
            else->dao.cherrySessionRuleReceipt(auditKey)
        }?:return null
        check(event.action==auditKey&&receiptHash(event.entityId,event.detail)==fingerprint&&event.id>0)
        return event.id
    }
}

/** Persist before native write; recovery can ONLY query/acknowledge, never execute. */
internal class CherrySettingJournal(context:Context) {
    private val prefs=context.applicationContext.getSharedPreferences("cherry_setting_approval",Context.MODE_PRIVATE)
    companion object {private val lock=Any();private var active:CherrySettingApproval?=null}
    fun load():CherrySettingApproval?=synchronized(lock){
        val value=prefs.getString("approval",null)?:return@synchronized null
        val a=JSONObject(value)
        require(a.keys().asSequence().toSet()==setOf("kind","key","fingerprint"))
        CherrySettingApproval(a.getString("kind"),a.getString("key"),a.getString("fingerprint"))
    }
    fun begin(a:CherrySettingApproval):Boolean=synchronized(lock){
        if(active!=null||load()!=null)return@synchronized false
        val saved=prefs.edit().putString("approval",JSONObject().put("kind",a.kind).put("key",a.auditKey).put("fingerprint",a.fingerprint).toString()).commit()
        if(saved)active=a
        saved
    }
    fun release(a:CherrySettingApproval):Unit=synchronized(lock){if(active==a)active=null}
    fun clear(a:CherrySettingApproval):Boolean=synchronized(lock){
        if(active!=null||load()!=a)return@synchronized false
        prefs.edit().remove("approval").commit()
    }
}
