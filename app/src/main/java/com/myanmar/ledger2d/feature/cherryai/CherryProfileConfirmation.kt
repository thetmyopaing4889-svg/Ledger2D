package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.database.AuditEventEntity
import com.myanmar.ledger2d.core.repository.DirectEntryReviewChangedException
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** Local-only immutable review; no confirmation token or snapshot hash leaves the phone. */
internal data class CherryProfileReview(
    val requestId:String,val actionJson:String,val previousName:String?,val parentName:String?,
    val rate:Long?,val commissionBasisPoints:Int?,val snapshot:String
){
    val action get()=JSONObject(actionJson)
    val kind get()=action.getString("kind")
    val operation get()=action.getString("operation")
    val name get()=action.getString("name")
    val targetId get()=action.optString("targetId").toLongOrNull()
    fun validate(){
        require(UUID.fromString(requestId).toString()==requestId&&snapshot.matches(Regex("[a-f0-9]{64}")))
        val a=action;require(CherryDirectoryProfile.validAction(a)&&profileCanonical(a)==actionJson)
        require((operation=="rename")== (previousName!=null))
        require(if(kind=="agent")parentName==null&&rate!=null&&rate>0&&commissionBasisPoints==null
            else !parentName.isNullOrBlank()&&rate==null&&commissionBasisPoints!=null&&commissionBasisPoints in 0..10000)
        if(operation=="create")require(if(kind=="agent")rate==a.getString("rate").toLong() else commissionBasisPoints==a.getInt("commissionBasisPoints"))
    }
}
internal data class CherryPreparedProfile(val response:JSONObject,val review:CherryProfileReview?=null)
private fun profileCanonical(a:JSONObject)=JSONObject().also{out->a.keys().asSequence().sorted().forEach{out.put(it,a.get(it))}}.toString()
private fun profileHash(value:String)=MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
private fun agentSnapshot(a:AgentEntity?)=a?.let{JSONArray(listOf(it.id,it.name,it.address,it.phone,it.rate,it.remark,it.createdAt,it.updatedAt))}
private fun customerSnapshot(c:CustomerEntity?)=c?.let{JSONArray(listOf(it.id,it.agentId,it.name,it.address,it.phone,it.remark,it.commissionRateBasisPoints,it.createdAt,it.updatedAt))}

internal object CherryProfileConfirmation {
    private const val receiptType="CHERRY_DIRECTORY_PROFILE"
    private suspend fun prepareInTransaction(container:AppContainer,a:JSONObject,id:String):CherryPreparedProfile{
        val response=CherryDirectoryProfile.prepare(container,a)
        if(response.optString("state")!="ready")return CherryPreparedProfile(response)
        val profile=response.getJSONObject("profile")
        fun optional(key:String)=if(profile.isNull(key))null else profile.getString(key)
        val target=a.optString("targetId").toLongOrNull()
        val parent=a.optString("agentId").toLongOrNull()
        val snapshot=JSONArray()
        snapshot.put(if(a.getString("kind")=="agent")agentSnapshot(target?.let{container.agents.get(it)}) else customerSnapshot(target?.let{container.customers.get(it)}))
        snapshot.put(agentSnapshot(parent?.let{container.agents.get(it)}))
        val review=CherryProfileReview(id,profileCanonical(a),optional("previousName"),optional("parentName"),
            optional("rate")?.toLong(),if(profile.isNull("commissionBasisPoints"))null else profile.getInt("commissionBasisPoints"),
            profileHash(snapshot.toString()))
        review.validate()
        return CherryPreparedProfile(response,review)
    }
    suspend fun prepare(container:AppContainer,a:JSONObject):CherryPreparedProfile=container.database.withTransaction{
        prepareInTransaction(container,a,UUID.randomUUID().toString())
    }
    private fun receiptDigest(review:CherryProfileReview)=profileHash(JSONArray(listOf(review.actionJson,review.previousName,review.parentName,review.rate,review.commissionBasisPoints,review.snapshot)).toString())
    suspend fun readReceipt(container:AppContainer,review:CherryProfileReview):Long? {
        review.validate()
        val prior=container.database.auditDao().cherryProfileReceipt(review.requestId)?:return null
        check(prior.action==review.requestId&&prior.entityId>0&&prior.detail==receiptDigest(review)&&(review.targetId==null||prior.entityId==review.targetId))
        return prior.entityId
    }
    suspend fun confirm(container:AppContainer,review:CherryProfileReview):Long=container.database.withTransaction{
        review.validate()
        val a=review.action
        val audit=container.database.auditDao()
        val digest=receiptDigest(review)
        readReceipt(container,review)?.let{return@withTransaction it}
        if(prepareInTransaction(container,a,review.requestId).review!=review)throw DirectEntryReviewChangedException()
        val now=System.currentTimeMillis()
        val id=if(review.kind=="agent"){
            if(review.operation=="create")container.agents.save(AgentEntity(name=review.name,rate=checkNotNull(review.rate),createdAt=now,updatedAt=now))
            else {
                val old=checkNotNull(container.agents.get(checkNotNull(review.targetId)))
                container.agents.save(old.copy(name=review.name,updatedAt=now));old.id
            }
        }else{
            if(review.operation=="create")container.customers.save(CustomerEntity(agentId=a.getString("agentId").toLong(),name=review.name,
                commissionRateBasisPoints=checkNotNull(review.commissionBasisPoints),createdAt=now,updatedAt=now))
            else {
                val old=checkNotNull(container.customers.get(checkNotNull(review.targetId)))
                container.customers.save(old.copy(name=review.name,updatedAt=now));old.id
            }
        }
        check(id>0)
        audit.insert(AuditEventEntity(entityType=receiptType,entityId=id,action=review.requestId,detail=digest,createdAt=now))
        id
    }
}
