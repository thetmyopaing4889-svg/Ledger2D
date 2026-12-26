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
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Gateway-facing reads are scoped and read-only. Local UI approval is a separate entry point. */
internal class CherryNativeRead(private val container: AppContainer, private val settingsSource:(()->CherrySettingsSnapshot)?=null) {
    // Recheck IDs and current ownership locally before sending an explicitly selected page.
    suspend fun matchesPage(page:CherryPage):Boolean=withContext(Dispatchers.IO){
        if(!page.valid())return@withContext false
        container.database.withTransaction{
            val agent=page.agent?.takeIf{it>0L}?.let{container.agents.get(it)}
            val customer=page.customer?.takeIf{it>0L}?.let{container.customers.get(it)}
            page.matches(agent?.id,customer?.id,customer?.agentId)
        }
    }

    companion object {
        val v5Scopes=setOf("draw_result","working_context")
        val typedScopes=v5Scopes+CherryScopedLedgerRead.scopes
        const val calendarScope="draw_calendar"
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
                calendarScope->{
                    val start=strictDate(action.opt("start"))
                    val end=strictDate(action.opt("end"))
                    (keys==setOf("start","end")||keys==setOf("start","end","session"))&&
                        start!=null&&end!=null&&end.toEpochDay()-start.toEpochDay() in 0L..6L&&
                        (!action.has("session")||action.opt("session") in setOf("MORNING","EVENING"))
                }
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
            if(scope==calendarScope){
                if(result.optString("status")!="ok")return null
                val rows=result.getJSONArray("rows")
                return (0 until rows.length()).all{typedReadEmpty("draw_result",rows.getJSONObject(it))==true}
            }
            if(result.optString("status")!="ok"||scope!="draw_result")return null
            return result.isNull("savedDigit")&&!result.getBoolean("archiveRowPresent")&&
                !result.getBoolean("liveRowPresent")&&!result.getBoolean("manualLock")&&!result.getBoolean("closedDay")
        }
    }

    /** Resolve the proposed scope using live local identity names. No record totals yet. */
    suspend fun describeReview(scope:String,action:JSONObject,recorded:Boolean=false,latestExtended:Boolean=false):String? {
        return withContext(Dispatchers.IO){
            if(scope==CherryDashboardRead.scope&&action.opt("view") in CherrySettingsRead.views)return@withContext CherrySettingsRead.describe(container,action,settingsSource)
            if(scope==CherryDashboardRead.scope)return@withContext CherryDashboardRead.describe(container,action)
            if(scope==CherryEntryMutation.readScope){
                if(!CherryEntryMutation.validRead(action,recorded,latestExtended))return@withContext null
                val a=container.agents.get(action.getString("agentId").toLong()) ?: return@withContext null
                val c=container.customers.get(action.getString("customerId").toLong()) ?: return@withContext null
                if(!recorded&&c.agentId!=a.id)return@withContext null
                val session=if(action.getString("session")=="MORNING")"မနက်ပွဲ" else "ညနေပွဲ"
                val selector=when{
                    action.has("latestCount")->"နောက်ဆုံးစာရင်း ${action.getInt("latestCount")} စောင်"+if(action.has("afterId"))" · #${action.getString("afterId")} နောက်ပိုင်း" else ""
                    action.has("entryId")->"စာရင်း #${action.getString("entryId")}"
                    action.has("afterId")->"စာရင်း #${action.getString("afterId")} နောက်ပိုင်း (၅ စောင်အထိ)"
                    else->"ပထမစာရင်း ၅ စောင်အထိ"
                }
                return@withContext (if(recorded)"မှတ်တမ်းပါ ဒိုင် ${a.name} (#${a.id})\nထိုးသား ${c.name} (#${c.id}) · လက်ရှိဒိုင် #${c.agentId}" else "ဒိုင် ${a.name} (#${a.id})\nထိုးသား ${c.name} (#${c.id})")+"\n${action.getString("date")} · $session\n$selector ဖတ်ရန်"
            }
            if(scope==CherryCustomerStatement.scope){
                if(!CherryCustomerStatement.validAction(action))return@withContext null
                val a=container.agents.get(action.getString("agentId").toLong())?:return@withContext null
                val c=container.customers.get(action.getString("customerId").toLong())?:return@withContext null
                val session=when(action.optString("session")){"MORNING"->"မနက်ပွဲ";"EVENING"->"ညနေပွဲ";else->"နှစ်ပွဲလုံး"}
                return@withContext "မှတ်တမ်းပါ ဒိုင် ${a.name} (#${a.id})\nထိုးသား ${c.name} (#${c.id}) · လက်ရှိဒိုင် #${c.agentId}\n${action.getString("start")} / ${action.getString("end")}\n$session · ထိုးသားအစီရင်ခံစာ"
            }
            if(scope=="session_summary"){
                if(!CherryScopedLedgerRead.validAction(scope,action))return@withContext null
                val identity=JSONObject(action.toString()).apply{remove("date");remove("session")}
                val found=CherryScopedLedgerRead(container).read("directory_identity",identity)
                val count=found.getInt("matchCount")
                val matches=found.getJSONArray("matches")
                val labels=(0 until matches.length()).joinToString("\n"){i->
                    val m=matches.getJSONObject(i)
                    "${m.getString("name")} (#${m.getString("id")})"+if(m.has("agentId"))" · လက်ရှိဒိုင် ${m.getString("agentName")} (#${m.getString("agentId")})" else ""
                }
                val kind=if(action.getString("kind")=="agent")"ဒိုင်" else "ထိုးသား"
                val selector=if(action.has("id"))"#${action.getString("id")}" else action.getString("name")
                val parent=if(action.has("agentId"))" · လက်ရှိဒိုင် #${action.getString("agentId")}" else ""
                val session=if(action.getString("session")=="MORNING")"မနက်ပွဲ" else "ညနေပွဲ"
                val scopeNote=if(count!=1)"တစ်ဦးတည်း မတွေ့ပါ · ငွေစာရင်း မဖတ်ပါ" else if(action.getString("kind")=="customer")"ထိုးသား၏ ဒိုင်အားလုံးမှ စာရင်းအနှစ်ချုပ်" else "ဒိုင်စာရင်းအနှစ်ချုပ်"
                return@withContext "$kind $selector$parent · $count ဦး\n$labels\n${action.getString("date")} · $session\n$scopeNote"
            }
            if(scope!=CherryAgentReport.scope||!CherryAgentReport.validAction(action))return@withContext null
            val agent=container.agents.get(action.getString("agentId").toLong()) ?: return@withContext null
            val session=when(action.optString("session")){"MORNING"->"မနက်ပွဲ";"EVENING"->"ညနေပွဲ";else->"နှစ်ပွဲလုံး"}
            val view=if(action.getString("view")=="COMMISSION")"အသားတင်ကော်မရှင်" else "ဒိုင်အစီရင်ခံစာ"
            "ဒိုင် ${agent.name} (#${agent.id})\n${action.getString("start")} / ${action.getString("end")}\n$session · $view"
        }
    }
    /** Recheck the resolved scope inside the read transaction, including after any handoff prompt. */
    suspend fun readReviewed(scope:String,action:JSONObject,description:String,evidence:MutableMap<Long,String>?=null,recorded:Boolean=false,snapshotKey:String?=null,latestExtended:Boolean=false):JSONObject {
        val unavailable=JSONObject().put("scope",scope).put("status","unavailable")
        if(scope !in setOf(CherryAgentReport.scope,CherryCustomerStatement.scope,"session_summary",CherryEntryMutation.readScope,CherryDashboardRead.scope))return unavailable
        return try{
            withTimeout(5000){withContext(Dispatchers.IO){
                container.database.withTransaction {
                    if(scope==CherryDashboardRead.scope&&action.opt("view") in CherrySettingsRead.views)CherrySettingsRead.read(container,action,description,settingsSource)
                    else if(describeReview(scope,action,recorded,latestExtended)!=description)unavailable
                    else if(scope==CherryEntryMutation.readScope)CherryEntryMutation.read(container,action,evidence,recorded,snapshotKey,latestExtended)
                    else if(scope==CherryDashboardRead.scope)CherryDashboardRead.read(container,action,snapshotKey)
                    else if(scope==CherryCustomerStatement.scope)CherryCustomerStatement.read(container,action)
                    else if(scope=="session_summary")CherryScopedLedgerRead(container).read(scope,action)
                    else CherryAgentReport.read(container,action)
                }
            }}
        }catch(_:TimeoutCancellationException){unavailable}
        catch(e:CancellationException){throw e}
        catch(_:Exception){unavailable}
    }

    /** One scoped device read; never refreshes, resolves conflicts or changes operational records. */
    suspend fun typedRead(scope:String,action:JSONObject,evidence:MutableMap<Long,String>?=null):JSONObject {
        require(when(scope){CherryDirectoryProfile.scope->CherryDirectoryProfile.validAction(action);CherryEntryDraft.scope->CherryEntryDraft.validAction(action);CherryEntryBatch.scope->CherryEntryBatch.validAction(action);CherryEntryMutation.scope->CherryEntryMutation.validAction(action);CherryEntryMutation.readScope->CherryEntryMutation.validRead(action)&&!action.has("latestCount");else->validTypedAction(scope,action)})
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
                    CherryEntryMutation.read(container,action,evidence)
                }else if(scope=="working_context")withContext(Dispatchers.Main.immediate){
                    if(!container.workingContext.isInitialized)return@withContext unavailable()
                    val current=container.workingContext.current
                    JSONObject().put("scope",scope).put("status","ok")
                        .put("date",current.date.toString()).put("session",current.session.name)
                        .put("observedAt",System.currentTimeMillis())
                }else if(scope in CherryScopedLedgerRead.scopes)withContext(Dispatchers.IO){
                    CherryScopedLedgerRead(container).read(scope,action)
                }else if(scope==calendarScope)withContext(Dispatchers.IO){
                    container.database.withTransaction {
                        val start=checkNotNull(strictDate(action.opt("start")))
                        val end=checkNotNull(strictDate(action.opt("end")))
                        val sessions=if(action.has("session"))listOf(DrawSession.valueOf(action.getString("session"))) else listOf(DrawSession.MORNING,DrawSession.EVENING)
                        val observedAt=System.currentTimeMillis()
                        val rows=org.json.JSONArray()
                        for(offset in 0L..(end.toEpochDay()-start.toEpochDay())){
                            val day=start.plusDays(offset)
                            for(session in sessions)rows.put(drawSnapshot(day,session,observedAt,includeOffMarkers=true))
                        }
                        JSONObject().put("scope",calendarScope).put("status","ok").put("action",action)
                            .put("observedAt",observedAt).put("rows",rows)
                    }
                }else withContext(Dispatchers.IO){
                    val date=checkNotNull(strictDate(action.opt("date")))
                    val session=DrawSession.valueOf(action.getString("session"))
                    container.database.withTransaction { drawSnapshot(date,session,System.currentTimeMillis()) }
                }
            }
        }catch(_:TimeoutCancellationException){unavailable()}
        catch(e:CancellationException){throw e}
        catch(_:Exception){unavailable()}
    }

    // Caller holds one Room transaction for the entire requested scope.
    private suspend fun drawSnapshot(date:LocalDate,session:DrawSession,observedAt:Long,includeOffMarkers:Boolean=false):JSONObject {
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
        val result=JSONObject().put("scope","draw_result").put("status","ok").put("date",date.toString())
            .put("session",session.name).put("observedAt",observedAt)
            .put("savedDigit",winner?:JSONObject.NULL).put("savedUpdatedAt",saved?.updatedAt?:JSONObject.NULL)
            .put("archiveRowPresent",archive!=null).put("archiveDigit",arc?:JSONObject.NULL)
            .put("liveRowPresent",live!=null).put("liveDigit",cached?:JSONObject.NULL)
            .put("liveSourceAt",sourceAt?:JSONObject.NULL).put("manualLock",locked).put("closedDay",closed)
            .put("conflict",listOfNotNull(winner,arc,cached).distinct().size>1)
        if(includeOffMarkers){
            result.put("archiveOffMarker",(if(morning)archive?.morning2d else archive?.evening2d)?.trim()?.equals("off",ignoreCase=true)==true)
            result.put("liveOffMarker",(if(morning)live?.morning2d else live?.evening2d)?.trim()?.equals("off",ignoreCase=true)==true)
        }
        return result
    }

    // Local continuation only. A profile preview, archived reply or unverified journal ID
    // cannot start this path. The normal entry confirmation still owns the only write.
    suspend fun previewForCreatedCustomer(
        attempt: CherryProfileAttempt, day: LocalDate, session: DrawSession, raw: String,
    ): CherryPreparedEntry = withContext(Dispatchers.IO) {
        val review = attempt.review
        val id = checkNotNull(attempt.savedId)
        require(review.kind == "customer" && review.operation == "create")
        val parent = review.action.getString("agentId")
        val action = JSONObject().put("agentId", parent).put("customerId", id.toString())
            .put("date", day.toString()).put("session", session.name).put("format", "MANUAL").put("raw", raw)
        require(CherryEntryDraft.validAction(action))
        container.database.withTransaction {
            check(CherryProfileConfirmation.readReceipt(container, review) == id)
            val customer = checkNotNull(container.customers.get(id))
            check(customer.agentId == parent.toLong() && customer.name == review.name)
            check(container.agents.get(customer.agentId)?.name == review.parentName)
            CherryEntryDraft.prepare(container, action)
        }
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

    suspend fun readEntryReceipt(review:CherryEntryReview):DirectBatchReceipt?=withContext(Dispatchers.IO){
        withTimeout(5000){
            if(review.mutation!=null)CherryEntryMutation.readReceipt(container,review)
            else DirectEntryBatchWriter(container).readReviewedReceipt(review.requestId,review.target,review.drafts,review.terms)
        }
    }
    suspend fun readProfileReceipt(review:CherryProfileReview):Long?=withContext(Dispatchers.IO){
        withTimeout(5000){CherryProfileConfirmation.readReceipt(container,review)}
    }

    suspend fun prepareVoucher(action:JSONObject,evidence:Map<Long,String>,bound:Boolean=false,snapshotKey:String?=null):CherryPreparedVoucher {
        require(CherryVoucherPreview.validAction(action,bound))
        val unavailable=CherryPreparedVoucher(JSONObject().put("scope",CherryVoucherPreview.scope).put("status","unavailable"))
        return try{withTimeout(5000){withContext(Dispatchers.IO){CherryVoucherPreview.prepare(container,action,evidence,bound,snapshotKey)}}}
        catch(_:TimeoutCancellationException){unavailable}
        catch(e:CancellationException){throw e}
        catch(_:Exception){unavailable}
    }

    suspend fun voucherStillCurrent(review:CherryVoucherReview):Boolean=withContext(Dispatchers.IO){
        CherryVoucherPreview.stillCurrent(container,review)
    }

    suspend fun readSettingReceipt(approval:CherrySettingApproval):Long?=withContext(Dispatchers.IO){
        withTimeout(5000){approval.lookup(container)}
    }

    suspend fun prepareSessionRuleReview(action:JSONObject)=withContext(Dispatchers.IO){
        withTimeoutOrNull(5000){CherrySessionRule.prepare(container,action)}?:CherryPreparedRule(JSONObject().put("scope",CherrySessionRule.scope).put("status","unavailable"))
    }
    suspend fun confirmSessionRuleReview(review:CherryRuleReview):Long=withContext(Dispatchers.IO){CherrySessionRule.confirm(container,review)}

    suspend fun preparePayoutReview(action:JSONObject)=withContext(Dispatchers.IO){
        withTimeoutOrNull(5000){CherryPayoutChange.prepare(container,action)}?:CherryPreparedPayout(JSONObject().put("scope",CherryPayoutChange.scope).put("status","unavailable"))
    }
    suspend fun confirmPayoutReview(review:CherryPayoutReview):Long=withContext(Dispatchers.IO){CherryPayoutChange.confirm(container,review)}

    suspend fun prepareCommissionReview(action:JSONObject)=withContext(Dispatchers.IO){
        withTimeoutOrNull(5000){CherryCommissionChange.prepare(container,action)}?:CherryPreparedCommission(JSONObject().put("scope",CherryCommissionChange.scope).put("status","unavailable"))
    }
    suspend fun confirmCommissionReview(review:CherryCommissionReview):Long=withContext(Dispatchers.IO){CherryCommissionChange.confirm(container,review)}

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

// Called only after describeReview has validated this native action. Unknown
// operations cannot inherit read access. Previews and commits are separate paths.
internal suspend fun cherryPermitScopedRead(
    scope:String, view:String, confirmHandoff:suspend ()->Boolean
):Boolean=when(scope){
    CherryDashboardRead.scope -> when(view){
        CherryScreenHandoff.view, ImportTarget.VIEW -> confirmHandoff()
        "" -> false
        else -> true
    }
    CherryAgentReport.scope, CherryCustomerStatement.scope,
    "session_summary", CherryEntryMutation.readScope -> true
    else -> false
}

internal fun cherryReadStatus(scope:String?):String=when(scope){
    "history" -> "စကားဝိုင်းအဟောင်းတွေ ရှာနေပါတယ်…"
    "directory_identity", "agents", "customers", "both" -> "ဒိုင်နဲ့ ထိုးသားစာရင်း စစ်နေပါတယ်…"
    "session_summary", CherryDashboardRead.scope -> "ရွေးထားတဲ့ စာရင်းကို စစ်နေပါတယ်…"
    CherryAgentReport.scope -> "ဒိုင်အစီရင်ခံစာ ဖတ်နေပါတယ်…"
    CherryCustomerStatement.scope -> "ထိုးသားစာရင်း ဖတ်နေပါတယ်…"
    "draw_result", "draw_calendar" -> "ဖုန်းထဲက ပေါက်ဂဏန်း မှတ်တမ်းကို စစ်နေပါတယ်…"
    CherryCompoundRead.scope -> "အချက်အလက်တွေ ပေါင်းစပ်စစ်ဆေးနေပါတယ်…"
    CherryDirectoryProfile.scope -> "ဒိုင်၊ ထိုးသား အချက်အလက် အကြိုစစ်ဆေးနေပါတယ်…"
    CherryEntryDraft.scope, CherryEntryBatch.scope, CherryEntryMutation.scope -> "စာရင်း အကြိုစစ်ဆေးနေပါတယ်…"
    else -> "App ထဲက အချက်အလက်တွေ စစ်နေပါတယ်…"
}
