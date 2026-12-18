package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.DirectEntryBatchWriter
import com.myanmar.ledger2d.core.repository.DirectBatchReceipt
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

/** Gateway-facing reads are scoped and read-only. Local UI approval is a separate entry point. */
internal class CherryNativeRead(private val container: AppContainer) {
    companion object {
        val v5Scopes=setOf("draw_result","working_context")
        val typedScopes=v5Scopes+CherryScopedLedgerRead.scopes
        private val datePattern=Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
        private val digitPattern=Regex("[0-9]{2}")
        private fun strictDate(value:Any?):LocalDate? {
            val text=value as? String ?: return null
            if(!datePattern.matches(text)||text.startsWith("0000"))return null
            return runCatching{LocalDate.parse(text)}.getOrNull()
        }
        fun validTypedAction(scope:String,action:JSONObject):Boolean {
            val keys=action.keys().asSequence().toSet()
            return when(scope){
                CherryAgentReport.scope -> CherryAgentReport.validAction(action)
                CherryCustomerStatement.scope -> CherryCustomerStatement.validAction(action)
                "working_context"->keys.isEmpty()
                "draw_result"->keys==setOf("date","session")&&strictDate(action.opt("date"))!=null&&
                    action.opt("session") in setOf("MORNING","EVENING")
                else->CherryScopedLedgerRead.validAction(scope,action)
            }
        }
        fun typedReadEmpty(scope:String,result:JSONObject):Boolean? {
            if (scope == CherryAgentReport.scope) return CherryAgentReport.empty(result)
            if (scope == CherryCustomerStatement.scope) {
                return if (result.optString("status") == "ok") result.getInt("draws") == 0 else null
            }
            if(scope in CherryScopedLedgerRead.scopes)return CherryScopedLedgerRead.empty(scope,result)
            if(result.optString("status")!="ok"||scope!="draw_result")return null
            return result.isNull("savedDigit")&&!result.getBoolean("archiveRowPresent")&&
                !result.getBoolean("liveRowPresent")&&!result.getBoolean("manualLock")&&!result.getBoolean("closedDay")
        }
    }

    /** One scoped device read; never refreshes, resolves conflicts or changes operational records. */
    suspend fun typedRead(scope:String,action:JSONObject):JSONObject {
        require(when(scope){CherryDirectoryProfile.scope->CherryDirectoryProfile.validAction(action);CherryEntryDraft.scope->CherryEntryDraft.validAction(action);CherryEntryBatch.scope->CherryEntryBatch.validAction(action);CherryEntryMutation.scope->CherryEntryMutation.validAction(action);CherryEntryMutation.readScope->CherryEntryMutation.validRead(action);else->validTypedAction(scope,action)})
        fun unavailable()=JSONObject().put("scope",scope).put("status","unavailable")
        return try{
            withTimeout(5000){
                if (scope == CherryAgentReport.scope) withContext(Dispatchers.IO) {
                    CherryAgentReport.read(container,action)
                } else if (scope == CherryCustomerStatement.scope) withContext(Dispatchers.IO) {
                    CherryCustomerStatement.read(container, action)
                } else if(scope==CherryDirectoryProfile.scope)withContext(Dispatchers.IO){
                    CherryDirectoryProfile.prepare(container,action)
                }else if(scope==CherryEntryDraft.scope)withContext(Dispatchers.IO){
                    CherryEntryDraft.read(container,action)
                }else if(scope==CherryEntryBatch.scope)withContext(Dispatchers.IO){
                    CherryEntryBatch.prepare(container,action).response
                }else if(scope==CherryEntryMutation.scope)withContext(Dispatchers.IO){
                    CherryEntryMutation.prepare(container,action).response
                }else if(scope==CherryEntryMutation.readScope)withContext(Dispatchers.IO){
                    CherryEntryMutation.read(container,action)
                }else if(scope=="working_context")withContext(Dispatchers.Main.immediate){
                    if(!container.workingContext.isInitialized)return@withContext unavailable()
                    val current=container.workingContext.current
                    JSONObject().put("scope",scope).put("status","ok")
                        .put("date",current.date.toString()).put("session",current.session.name)
                        .put("observedAt",System.currentTimeMillis())
                }else if(scope in CherryScopedLedgerRead.scopes)withContext(Dispatchers.IO){
                    CherryScopedLedgerRead(container).read(scope,action)
                }else withContext(Dispatchers.IO){
                    val date=checkNotNull(strictDate(action.opt("date")))
                    val session=DrawSession.valueOf(action.getString("session"))
                    container.database.withTransaction {
                        val saved=container.winners.get(date,session)
                        val archive=container.history.get(date)
                        val live=container.liveResults.get(date)
                        val locked=container.database.manualWinnerLockDao().get(date,session)!=null
                        val closed=container.closedDays.isClosed(date)
                        val morning=session==DrawSession.MORNING
                        val winner=saved?.digit
                        // A corrupt operational digit must not appear as a missing winner.
                        check(winner==null||digitPattern.matches(winner))
                        // Archive and daily-flow fields can contain placeholders: present rows remain distinct.
                        val arc=(if(morning)archive?.morning2d else archive?.evening2d)?.takeIf{digitPattern.matches(it)}
                        val cached=(if(morning)live?.morning2d else live?.evening2d)?.takeIf{digitPattern.matches(it)}
                        val sourceAt=if(morning)live?.morningSourceAt else live?.eveningSourceAt
                        JSONObject().put("scope",scope).put("status","ok").put("date",date.toString())
                            .put("session",session.name).put("observedAt",System.currentTimeMillis())
                            .put("savedDigit",winner?:JSONObject.NULL).put("savedUpdatedAt",saved?.updatedAt?:JSONObject.NULL)
                            .put("archiveRowPresent",archive!=null).put("archiveDigit",arc?:JSONObject.NULL)
                            .put("liveRowPresent",live!=null).put("liveDigit",cached?:JSONObject.NULL)
                            .put("liveSourceAt",sourceAt?:JSONObject.NULL).put("manualLock",locked).put("closedDay",closed)
                            .put("conflict",listOfNotNull(winner,arc,cached).distinct().size>1)
                    }
                }
            }
        }catch(_:TimeoutCancellationException){unavailable()}
        catch(e:CancellationException){throw e}
        catch(_:Exception){unavailable()}
    }

    /** Both the review and gateway preview derive from the same native transaction. */
    suspend fun prepareEntryReview(action:JSONObject,scope:String=CherryEntryDraft.scope):CherryPreparedEntry {
        require(when(scope){CherryEntryDraft.scope->CherryEntryDraft.validAction(action);CherryEntryBatch.scope->CherryEntryBatch.validAction(action);CherryEntryMutation.scope->CherryEntryMutation.validAction(action);else->false})
        fun unavailable()=CherryPreparedEntry(JSONObject().put("scope",scope).put("status","unavailable"))
        return try{withTimeout(5000){withContext(Dispatchers.IO){when(scope){CherryEntryBatch.scope->CherryEntryBatch.prepare(container,action);CherryEntryMutation.scope->CherryEntryMutation.prepare(container,action);else->CherryEntryDraft.prepare(container,action)}}}}
        catch(_:TimeoutCancellationException){unavailable()}
        catch(e:CancellationException){throw e}
        catch(_:Exception){unavailable()}
    }

    /** Called only by the phone's explicit confirmation control, never by the tool dispatcher. */
    suspend fun confirmEntryReview(review:CherryEntryReview):DirectBatchReceipt=withContext(Dispatchers.IO){
        val writer=DirectEntryBatchWriter(container)
        if(review.mutation!=null)CherryEntryMutation.confirm(container,review)
        else if(review.additionalDrafts.isEmpty())writer.confirmReviewed(review.requestId,review.target,review.draft,review.terms)
        else writer.confirmReviewedBatch(review.requestId,review.target,review.drafts,review.terms)
    }

    suspend fun prepareProfileReview(action:JSONObject):CherryPreparedProfile {
        require(CherryDirectoryProfile.validAction(action))
        fun unavailable()=CherryPreparedProfile(JSONObject().put("scope",CherryDirectoryProfile.scope).put("status","unavailable"))
        return try{withTimeout(5000){withContext(Dispatchers.IO){CherryProfileConfirmation.prepare(container,action)}}}
        catch(_:TimeoutCancellationException){unavailable()}
        catch(e:CancellationException){throw e}
        catch(_:Exception){unavailable()}
    }
    suspend fun confirmProfileReview(review:CherryProfileReview):Long=withContext(Dispatchers.IO){
        CherryProfileConfirmation.confirm(container,review)
    }

    suspend fun directoryCount(scope: String): JSONObject = withContext(Dispatchers.IO) {
        require(scope in setOf("agents", "customers", "both"))
        fun unavailable() = JSONObject().put("scope", scope).put("status", "unavailable")
        try {
            withTimeout(5000) {
                // Snapshot the same registered agents/customers used by the app's directory.
                container.database.withTransaction {
                    val agents = container.agents.observeAll().first()
                    val result = JSONObject().put("scope", scope).put("status", "ok")
                    if (scope != "customers") result.put("agents", agents.size)
                    if (scope != "agents") {
                        var count = 0L
                        for (agent in agents) count += container.customers.getForAgent(agent.id).size
                        result.put("customers", count)
                    }
                    result
                }
            }
        } catch (_: TimeoutCancellationException) { unavailable() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { unavailable() }
    }
}
