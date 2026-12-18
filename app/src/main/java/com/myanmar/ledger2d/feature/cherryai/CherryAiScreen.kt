package com.myanmar.ledger2d.feature.cherryai

import android.os.SystemClock
import com.myanmar.ledger2d.BuildConfig
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import com.myanmar.ledger2d.core.repository.DirectEntryReviewChangedException
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val LocalCherryAiAction = compositionLocalOf<(() -> Unit)?> { null }

@Composable internal fun CherryAiHomeEntry(modifier: Modifier = Modifier) {
    val open=LocalCherryAiAction.current ?: return
    IconButton(open,modifier.size(48.dp).semantics { contentDescription="Cherry AI" }) {
        Image(painterResource(com.myanmar.ledger2d.R.drawable.btn_cherry_orb),contentDescription=null,modifier=Modifier.size(38.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun CherryAiScreen(nativeRead: CherryNativeRead, onBack:()->Unit) {
    val context=LocalContext.current
    val access=remember(context){CherryAccess(context)}
    val scope=rememberCoroutineScope()
    val archive=remember(context){CherryChatArchive.get(context)}
    var archiveState by remember { mutableStateOf<CherryChatState?>(null) }
    var archiveError by remember { mutableStateOf(false) }
    var archiveWorking by remember { mutableStateOf(false) }
    var historyDialog by remember { mutableStateOf(false) }
    var checkpointsOpen by remember { mutableStateOf(false) }
    var memoryDialog by remember { mutableStateOf(false) }
    var newChatDialog by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(false) }
    val journal=remember(context){CherryEntryJournal(context)}
    var pendingReview by remember { mutableStateOf<CherryEntryReview?>(null) }
    var actionAttempt by remember { mutableStateOf<CherryEntryAttempt?>(null) }
    val profileJournal=remember(context){CherryProfileJournal(context)}
    var pendingProfile by remember { mutableStateOf<CherryProfileReview?>(null) }
    var profileAttempt by remember { mutableStateOf<CherryProfileAttempt?>(null) }
    var profileReviewOpen by remember { mutableStateOf(false) }
    var journalError by remember { mutableStateOf(false) }
    var reviewOpen by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var reviewError by remember { mutableStateOf("") }
    BackHandler(enabled=confirming){}

    LaunchedEffect(access){
        token=withContext(Dispatchers.IO){access.load()}
        try{archiveState=withContext(Dispatchers.IO){archive.load()}}
        catch(e:CancellationException){throw e}
        catch(_:Exception){archiveError=true}
        try{withContext(Dispatchers.IO){journal.load() to profileJournal.load()}.let{(entry,profile)->actionAttempt=entry;profileAttempt=profile;check(entry==null||profile==null)}}
        catch(e:CancellationException){throw e}
        catch(_:Exception){journalError=true}
        loaded=true
    }
    var prompt by remember { mutableStateOf("") }
    val history=archiveState?.active?.messages.orEmpty()
    var runningQuestion by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var client by remember { mutableStateOf<CherryAiClient?>(null) }
    var preference by remember { mutableStateOf("auto") }
    var deep by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var diagnostics by remember { mutableStateOf(false) }
    var lastReceipt by remember { mutableStateOf("") }
    val clipboard=LocalClipboardManager.current
    val list=rememberLazyListState()
    val diagnosticBuild="${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) / ${BuildConfig.SOURCE_REVISION}"
    fun diagnosticNow()=SystemClock.elapsedRealtime()
    val activationPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri==null||token!=null){connecting=false}
        else scope.launch {
            val trace=CherryDiagnostic(diagnosticNow(),"connection",false,build=diagnosticBuild)
            var connectionTerminal="failed"
            var connectionError=""
            trace.observe(CherryEvent("activation_file"),diagnosticNow())
            try {
                val grant=withContext(Dispatchers.IO){
                    val input=context.contentResolver.openInputStream(uri)?:throw CherryFailure("invalid_activation_file")
                    input.use{CherryActivationFile.parse(CherryActivationFile.read(it,CherryActivationFile.MAX_FILE_BYTES,"invalid_activation_file"))}
                }
                val entered=CherryAiClient.activate(grant){http->
                    withContext(Dispatchers.Main.immediate){trace.observe(CherryEvent("activation_http",httpStatus=http),diagnosticNow())}
                }
                trace.observe(CherryEvent("activation_ready"),diagnosticNow())
                // Persist immediately after a valid one-use exchange. A temporary
                // status-check failure must not consume another invitation.
                withContext(Dispatchers.IO){access.save(entered)}
                trace.observe(CherryEvent("access_saved"),diagnosticNow())
                trace.observe(CherryEvent("status_check"),diagnosticNow())
                val protocol=CherryAiClient.verify(entered,onRetry={
                    withContext(Dispatchers.Main.immediate){trace.observe(CherryEvent("status_retry"),diagnosticNow())}
                }){http->
                    withContext(Dispatchers.Main.immediate){trace.observe(CherryEvent("status_http",httpStatus=http),diagnosticNow())}
                }
                trace.observe(CherryEvent("status_ready",protocol=protocol),diagnosticNow())
                connectionTerminal="connection_ready"
                token=entered;status=""
            }catch(e:CancellationException){connectionTerminal="canceled";connectionError="client_canceled";throw e}
            catch(e:Exception){
                connectionError=(e as? CherryFailure)?.code?:"transport_or_client_error"
                // If exchange succeeded and storage completed, the app can retry
                // normal authenticated status later without reusing the grant.
                token=withContext(Dispatchers.IO){access.load()}
                status=when(connectionError){
                    "invalid_activation_file"->"ချိတ်ဆက်ဖိုင် မမှန်ပါ။ မှန်တဲ့ဖိုင်ကို ရွေးပေးပါ။"
                    "activation_used","activation_expired"->"ချိတ်ဆက်ဖိုင်ကို အသုံးပြုပြီးပါပြီ၊ သို့မဟုတ် သက်တမ်းကုန်ပါပြီ။ ဖိုင်အသစ် ရယူပါ။"
                    "activation_unavailable","disabled"->"Server မှာ ချိတ်ဆက်ခွင့် မဖွင့်ရသေးပါ။"
                    else->"ချိတ်ဆက်မှု အဆင်မပြေသေးပါ။ စမ်းသပ်ချက်ကို ကြည့်ပေးပါ။"
                }
            }finally{
                lastReceipt=trace.receipt(connectionTerminal,diagnosticNow(),connectionError)
                connecting=false
            }
        }
    }
    fun actionDiagnostic(value:String){
        val base=lastReceipt.substringBefore("\n\nLOCAL ENTRY ACTION")
        lastReceipt=base+"\n\nLOCAL ENTRY ACTION\n"+value
    }
    fun confirmReview(review:CherryEntryReview){
        if(confirming||journalError||busy||archiveWorking||profileAttempt!=null||actionAttempt?.savedId!=null)return
        if((actionAttempt?.review?:pendingReview)!=review)return
        confirming=true;reviewError=""
        scope.launch {
            // Explicit phone button only. Keep the same request token across retries
            // and record it before Room is allowed to write.
            withContext(NonCancellable){
                try{
                    val attempt=withContext(Dispatchers.IO){journal.begin(review)}
                    actionAttempt=attempt;pendingReview=null
                    val savedIds=attempt.savedIds.ifEmpty{nativeRead.confirmEntryReview(review).ids}
                    check(savedIds.size==review.drafts.size&&savedIds.distinct().size==savedIds.size&&savedIds.all{it>0}&&(review.mutation==null||savedIds.single()==review.mutation.entryId))
                    actionAttempt=CherryEntryAttempt(review,savedIds.first(),savedIds.drop(1))
                    try{withContext(Dispatchers.IO){journal.saved(review,savedIds)}}
                    catch(_:Exception){reviewError="လုပ်ဆောင်ချက် ပြီးပါပြီ။ အတည်ပြုမှုမှတ်တမ်းကို ပြန်စစ်ရန် လိုနိုင်ပါသည်။"}
                    reviewOpen=false
                    actionDiagnostic("Owner confirmed; native receipt verified; "+(review.mutation?.operation?:"saved"))
                }catch(_:DirectEntryReviewChangedException){
                    try{
                        withContext(Dispatchers.IO){journal.clear(review)}
                        actionAttempt=null;pendingReview=null;reviewOpen=false;pendingProfile=null;profileReviewOpen=false
                        status="အကြိုစစ်ဆေးထားတဲ့ အချက်အလက် ပြောင်းလဲသွားပါပြီ။ စာရင်း မပြောင်းလဲခဲ့ပါ။ အသစ်ပြန်စစ်ပေးပါ။"
                    }catch(_:Exception){reviewError="အချက်အလက် ပြောင်းလဲသွားပါပြီ။ မှတ်တမ်း ရှင်း၍မရသေးပါ။ ပြန်စစ်ပေးပါ။"}
                    actionDiagnostic("Native revalidation rejected; no ledger change")
                }catch(_:Exception){
                    // A journal write may have completed just before an error;
                    // re-open the durable attempt rather than creating a new token.
                    try{withContext(Dispatchers.IO){journal.load()}?.let{actionAttempt=it;pendingReview=null}}
                    catch(_:Exception){journalError=true}
                    reviewError="သိမ်းဆည်းမှုရလဒ်ကို အတည်မပြုနိုင်သေးပါ။ ဒီအတည်ပြုချက်အတိုင်း ပြန်စစ်ပေးပါ။"
                    actionDiagnostic("Local confirmation outcome unverified; same request retry only")
                }finally{confirming=false}
            }
        }
    }
    fun acknowledgeSaved(){
        val attempt=actionAttempt?:return
        if(attempt.savedId==null||confirming)return
        confirming=true
        scope.launch{
            try{withContext(Dispatchers.IO){journal.clear(attempt.review)};actionAttempt=null;reviewError=""}
            catch(e:CancellationException){throw e}
            catch(_:Exception){reviewError="အတည်ပြုမှုမှတ်တမ်း ပိတ်၍မရသေးပါ။ ပြန်ကြိုးစားပါ။"}
            finally{confirming=false}
        }
    }
    fun profileDiagnostic(value:String){
        lastReceipt=lastReceipt.substringBefore("\n\nLOCAL DIRECTORY ACTION")+"\n\nLOCAL DIRECTORY ACTION\n"+value
    }
    fun confirmProfile(review:CherryProfileReview){
        if(confirming||journalError||busy||archiveWorking||actionAttempt!=null||profileAttempt?.savedId!=null)return
        if((profileAttempt?.review?:pendingProfile)!=review)return
        confirming=true;reviewError=""
        scope.launch{
            withContext(NonCancellable){
                try{
                    val attempt=withContext(Dispatchers.IO){profileJournal.begin(review)}
                    profileAttempt=attempt;pendingProfile=null
                    val id=attempt.savedId?:nativeRead.confirmProfileReview(review)
                    check(id>0&&(review.targetId==null||id==review.targetId))
                    profileAttempt=CherryProfileAttempt(review,id)
                    try{withContext(Dispatchers.IO){profileJournal.saved(review,id)}}
                    catch(_:Exception){reviewError="သိမ်းပြီးပါပြီ။ အတည်ပြုမှုမှတ်တမ်းကို ပြန်စစ်ရန် လိုနိုင်ပါသည်။"}
                    profileReviewOpen=false
                    profileDiagnostic("Owner confirmed; native directory receipt verified; "+review.operation)
                }catch(_:DirectEntryReviewChangedException){
                    try{
                        withContext(Dispatchers.IO){profileJournal.clear(review)}
                        profileAttempt=null;pendingProfile=null;profileReviewOpen=false
                        status="အကြိုစစ်ဆေးထားတဲ့ အချက်အလက် ပြောင်းလဲသွားပါပြီ။ မသိမ်းခဲ့ပါ။ အသစ်ပြန်စစ်ပေးပါ။"
                    }catch(_:Exception){reviewError="အတည်ပြုမှုမှတ်တမ်း ရှင်း၍မရသေးပါ။"}
                    profileDiagnostic("Native revalidation rejected; no directory change")
                }catch(_:Exception){
                    try{withContext(Dispatchers.IO){profileJournal.load()}?.let{profileAttempt=it;pendingProfile=null}}
                    catch(_:Exception){journalError=true}
                    reviewError="သိမ်းဆည်းမှုရလဒ် မသေချာသေးပါ။ ဒီအတည်ပြုချက်အတိုင်း ပြန်စစ်ပေးပါ။"
                    profileDiagnostic("Local directory outcome unverified; same request retry only")
                }finally{confirming=false}
            }
        }
    }
    fun acknowledgeProfile(){
        val attempt=profileAttempt?:return
        if(attempt.savedId==null||confirming||journalError)return
        confirming=true
        scope.launch{
            try{withContext(Dispatchers.IO){profileJournal.clear(attempt.review)};profileAttempt=null;reviewError=""}
            catch(e:CancellationException){throw e}
            catch(_:Exception){reviewError="အတည်ပြုမှုမှတ်တမ်း ပိတ်၍မရသေးပါ။ ပြန်ကြိုးစားပါ။"}
            finally{confirming=false}
        }
    }
    fun stop(){client?.cancel();job?.cancel()}
    DisposableEffect(Unit){onDispose {client?.cancel();job?.cancel()}}
    fun changeArchive(action:()->CherryChatState, failed:()->Unit={}, done:()->Unit={}){
        if(archiveWorking||busy||archiveError||confirming||actionAttempt!=null||profileAttempt!=null){failed();return}
        pendingReview=null;reviewOpen=false;pendingProfile=null;profileReviewOpen=false
        archiveWorking=true
        scope.launch {
            try{archiveState=withContext(Dispatchers.IO){action()};done()}
            catch(e:CancellationException){throw e}
            catch(_:Exception){status="စကားဝိုင်း သိမ်းဆည်းမှု မအောင်မြင်ပါ။ ထပ်စမ်းကြည့်ပါ။";failed()}
            finally{archiveWorking=false}
        }
    }
    fun start(){
        val key=token ?: return
        val q=prompt.trim()
        val state=archiveState?:return
        if(busy||archiveWorking||archiveError||confirming||actionAttempt!=null||profileAttempt!=null||q.isBlank())return
        pendingReview=null;reviewOpen=false;pendingProfile=null;profileReviewOpen=false;reviewError=""
        val memories=state.enabledNotes
        val assessment=CherryContextBudget.assess(history,q,memories,state.budget)
        val trace=CherryDiagnostic(diagnosticNow(),preference,deep,assessment.estimated,assessment.limit,
            CherryDiagnostic.ContextInfo(history.size,CherryContextBudget.estimateHistory(history),
                state.memoryEnabled,memories.size,CherryContextBudget.estimateMemory(memories),
                q.toByteArray().size,assessment.transportLimit),diagnosticBuild)
        if(q.toByteArray().size>8000||assessment.blocked){
            val reason=when{
                q.toByteArray().size>8000->"question_size_limit"
                assessment.estimated>=assessment.limit->"history_context_limit"
                else->"transport_limit"
            }
            trace.observe(CherryEvent("preflight_blocked"),diagnosticNow())
            lastReceipt=trace.receipt("blocked",diagnosticNow(),reason)
            if(q.toByteArray().size>8000||history.isEmpty())status="မေးခွန်းကို အပိုင်းခွဲပြီး မေးပေးပါနော်။"
            else newChatDialog=true
            return
        }
        val questionDay = CherryConversation.calendarDay(q)
        val session=CherryAiClient();client=session;busy=true;prompt="";runningQuestion=q;answer="";status="Cherry စဉ်းစားနေပါတယ်…"
        var terminal="failed"
        var diagnosticError=""
        var draftCalls=0
        var negotiated=0
        var localReview:CherryEntryReview?=null
        var localProfile:CherryProfileReview?=null
        job=scope.launch {
            try {
                session.ask(key,history.toList(),q,preference,deep,nativeRead::directoryCount,{type,args->
                    if(type in setOf(CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope)){
                        draftCalls++
                        val prepared=nativeRead.prepareEntryReview(args,type)
                        localReview=prepared.review
                        prepared.response
                    }else if(type==CherryDirectoryProfile.scope){
                        draftCalls++
                        if(negotiated>=14){
                            val prepared=nativeRead.prepareProfileReview(args)
                            localProfile=prepared.review
                            prepared.response
                        }else nativeRead.typedRead(type,args)
                    }else nativeRead.typedRead(type,args)
                },state,
                    {action,bytes,maxHits->CherryHistoryRead.read(archive,state.active.id,action,bytes,maxHits)}, questionDay){ event ->
                    withContext(Dispatchers.Main.immediate){
                        trace.observe(event,SystemClock.elapsedRealtime())
                        when(event.type){
                            "status_ready"->negotiated=event.protocol?:0
                            "search"->status="လိုအပ်တဲ့ အချက်အလက်တွေ ရှာနေပါတယ်…"
                            "tool_discovery"->status="လိုအပ်တဲ့ လုပ်ဆောင်ချက်တွေ စစ်နေပါတယ်…"
                            "native_read"->status=if(event.nativeScope=="history")"စကားဝိုင်းအဟောင်းတွေ ရှာနေပါတယ်…" else if(event.nativeScope==CherryCompoundRead.scope)"အချက်အလက်တွေ ပေါင်းစပ်စစ်ဆေးနေပါတယ်…" else if(event.nativeScope==CherryDirectoryProfile.scope)"ဒိုင်၊ ထိုးသား အချက်အလက် အကြိုစစ်ဆေးနေပါတယ်…" else if(event.nativeScope in setOf(CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope))"စာရင်း အကြိုစစ်ဆေးနေပါတယ်…" else "App ထဲက အချက်အလက်တွေ စစ်နေပါတယ်…"
                            "route"->status="Cherry စဉ်းစားနေပါတယ်…"
                            "text"->{answer+=event.text;status=""}
                        }
                    }
                }
                if(answer.isBlank())throw CherryFailure("incomplete")
                trace.observe(CherryEvent("answer_received"),diagnosticNow())
                trace.observe(CherryEvent("archive_start"),diagnosticNow())
                // A completed response is persisted even if navigation cancels the screen.
                try {
                    val completedAnswer=answer
                    withContext(NonCancellable){
                        archiveState=withContext(Dispatchers.IO){archive.append(state.active.id,q,completedAnswer,questionDay)}
                    }
                    trace.observe(CherryEvent("archive_saved"),diagnosticNow())
                }catch(e:Exception){
                    trace.observe(CherryEvent("archive_failed"),diagnosticNow())
                    archiveError=true
                    throw CherryFailure("archive_save_failed")
                }
                runningQuestion="";answer="";status="";terminal="complete"
                // ask() has verified the native-result receipt and terminal answer.
                // A partial/canceled/failed or multi-draft turn cannot expose Save.
                if(negotiated>=10&&draftCalls==1&&!journalError){
                    pendingReview=localReview
                    if(negotiated>=14)pendingProfile=localProfile
                }
                else if(negotiated>=10&&draftCalls>1)status=if(negotiated>=13)"လုပ်ဆောင်ချက် အကြိုစစ်ဆေးမှု တစ်ခုထက်ပိုနေပါတယ်။ တစ်ခုချင်း ပြန်မေးပေးပါ။" else "စာရင်းအကြိုစစ်ဆေးချက် တစ်ခုထက်ပိုနေပါတယ်။ ဒိုင်၊ ထိုးသား၊ ရက်နှင့် အချိန်တူသော စာရင်းများကို တစ်စုတည်း ပြန်မေးပေးပါ။"
            }catch(e:CancellationException){
                terminal="canceled";diagnosticError="client_canceled"
                status="ရပ်ထားပါတယ်။ ထပ်မေးနိုင်ပါတယ်။";prompt=q
            }catch(e:Exception){
                diagnosticError=(e as? CherryFailure)?.code ?: "transport_or_client_error"
                if(diagnosticError=="canceled")terminal="canceled"
                status=when((e as? CherryFailure)?.code){
                    "unauthorized"->"ချိတ်ဆက်မှု မမှန်တော့ပါ။ ဆက်တင်ထဲ ချိတ်ဆက်မှုဖြုတ်ပြီး ပြန်ချိတ်ပါ။"
                    "disabled"->"Cherry AI ကို Server မှာ ဖွင့်ပေးဖို့ လိုသေးပါတယ်။"
                    "status_timeout","status_transport_error"->"AI ဆီ မေးခွန်း မပို့ရသေးပါ။ ချိတ်ဆက်မှု စစ်ဆေးလို့ မရသေးပါဘူး။"
                    "rate_limited","quota_exhausted"->"AI အသုံးပြုခွင့် ခဏပြည့်နေပါတယ်။ နောက်မှ ထပ်မေးပါနော်။"
                    "agent_report_unclear"->"ဒိုင်တစ်ယောက်ရဲ့ နာမည် ဒါမှမဟုတ် နံပါတ်၊ ကြည့်ချင်တဲ့ ရက်နဲ့ အစီရင်ခံစာလား၊ အသားတင်ကော်မရှင်လား ပြောပေးပါနော်။ တစ်ခါမှာ ၃၁ ရက်အထိ ကြည့်လို့ရပါတယ်ရှင့်။"
                    "statement_identity_required"->"စာရင်းရှင်းတမ်းအတွက် ဒိုင်နဲ့ ထိုးသားကို အတိအကျ မခွဲနိုင်သေးဘူးရှင့်။ အဲဒီတုန်းက စာရင်းတင်ခဲ့တဲ့ ဒိုင်နဲ့ ထိုးသားကို ပြောပေးပါနော်။"
                    "read_draw_unclear"->"ကြည့်ချင်တဲ့ ရက်နဲ့ အကြိမ် မသေချာသေးပါဘူးရှင့်။ ဘယ်ရက်အတွက် မနက်ပွဲ၊ ညနေပွဲ ဒါမှမဟုတ် နှစ်ပွဲလုံး ကြည့်ချင်တာလဲ ပြောပေးပါနော်။"
                    "read_identity_unclear"->"ဘယ်သူ့စာရင်းကို ကြည့်မလဲ မသေချာသေးပါဘူးရှင့်။ စာရင်းတင်ခဲ့တဲ့ ဒိုင်နဲ့ ထိုးသားနာမည်ကို ပြောပေးပါနော်။ နာမည်တူရင် ဒိုင် #၃၊ ထိုးသား #၁၂ လိုမျိုး သက်ဆိုင်ရာ နံပါတ်နဲ့ ပြောပေးပါရှင့်။"
                    "read_context_only"->"အရင်စာရင်းကို ဆက်ကြည့်ဖို့ပဲ နားလည်ထားပါတယ်ရှင့်။ စာရင်းပြင်ချင်ရင် ပြင်မယ့်အချက်ကို သီးသန့်ပြောပေးပါနော်။"
                    "statement_scope_invalid"->"ဒိုင်နဲ့ ထိုးသားတစ်ဦးစီအတွက် စမယ့်ရက်နဲ့ ဆုံးမယ့်ရက်ကို ၃၁ ရက်အတွင်း သတ်မှတ်ပေးပါနော်။"
                    "repeat_tool"->"လုပ်ဆောင်ချက် ထပ်နေတဲ့အတွက် ရပ်ထားပါတယ်။ မေးခွန်းကို ပြန်မေးနိုင်ပါတယ်နော်။"
                    "agent_transport_limit"->"လုပ်ဆောင်ချက်ရဲ့ သတ်မှတ်ချက် ပြည့်သွားပါတယ်။ မပြီးသေးတဲ့အပိုင်းကို သီးသန့်မေးနိုင်ပါတယ်နော်။"
                    "canceled"->"ရပ်ထားပါတယ်။"
                    "archive_save_failed"->"အဖြေ သိမ်းဆည်း၍ မရပါ။ ဒီအဖြေကို မပိတ်ခင် ကူးယူထားပါ။"
                    else->"ဆက်သွယ်မှု အဆင်မပြေသေးပါ။ ထပ်မေးကြည့်ပါနော်။"
                }
                prompt=q
            }finally{
                lastReceipt=trace.receipt(terminal,SystemClock.elapsedRealtime(),diagnosticError)
                busy=false;client=null;job=null
            }
        }
    }
    LaunchedEffect(history.size,answer.length,runningQuestion){
        val last=list.layoutInfo.totalItemsCount-1
        if(last>=0)list.scrollToItem(last)
    }
    Scaffold(
        topBar={TopAppBar(title={Row(verticalAlignment=Alignment.CenterVertically){
            Image(painterResource(com.myanmar.ledger2d.R.drawable.btn_cherry_orb),contentDescription=null,modifier=Modifier.size(32.dp))
            Spacer(Modifier.width(8.dp));Text("Cherry AI")
        }},navigationIcon={
            TextButton({stop();onBack()},enabled=!confirming){Text("နောက်သို့")}
        },actions={TextButton({settings=true},enabled=!busy&&!archiveWorking&&!confirming&&actionAttempt==null&&profileAttempt==null&&token!=null){Text("ဆက်တင်")}})},
        containerColor=MaterialTheme.colorScheme.background
    ){ padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().padding(horizontal=16.dp)) {
            if(!loaded){CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally));return@Column}
            if(journalError)Text("အတည်ပြုချက်မှတ်တမ်း မဖတ်နိုင်သေးပါ။ သိမ်းဆည်းခွင့်ကို ယာယီပိတ်ထားပါသည်။",color=MaterialTheme.colorScheme.error)
            actionAttempt?.let{attempt->
                Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.fillMaxWidth().padding(vertical=6.dp)){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        if(attempt.savedId!=null){
                            Text(when(attempt.review.mutation?.operation){"edit"->"စာရင်းပြင်ပြီးပါပြီ";"delete"->"စာရင်းဖျက်ပြီးပါပြီ";else->"စာရင်းသွင်းပြီးပါပြီ"},style=MaterialTheme.typography.titleMedium)
                            Text("${attempt.review.terms.customerName} • ${if(attempt.review.mutation?.operation=="delete")attempt.review.mutation.beforeBets.sumOf{it.amount} else attempt.review.terms.total} ကျပ် • ${attempt.savedIds.size} စာရင်း")
                            Text("စာရင်း #"+attempt.savedIds.joinToString(", #"))
                            Text("${attempt.review.target.date} · ${attempt.review.target.session.label}")
                            if(reviewError.isNotBlank())Text(reviewError)
                            TextButton({acknowledgeSaved()},enabled=!confirming){Text("ပြီးပါပြီ")}
                        }else{
                            Text("ယခင်အတည်ပြုထားသော လုပ်ဆောင်ချက်ကို ပြန်စစ်ရန် လိုအပ်ပါသည်။")
                            TextButton({reviewOpen=true},enabled=!confirming){Text("ရလဒ် ပြန်စစ်မည်")}
                        }
                    }
                }
            }
            profileAttempt?.let{attempt->
                Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.fillMaxWidth().padding(vertical=6.dp)){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        if(attempt.savedId!=null){
                            Text(if(attempt.review.operation=="create")"စာရင်းအသစ် သိမ်းပြီးပါပြီ" else "နာမည်ပြင်ပြီးပါပြီ",style=MaterialTheme.typography.titleMedium)
                            Text(attempt.review.name+" #"+attempt.savedId)
                            if(reviewError.isNotBlank())Text(reviewError)
                            TextButton({acknowledgeProfile()},enabled=!confirming&&!journalError){Text("ပြီးပါပြီ")}
                        }else{
                            Text("ယခင် အတည်ပြုထားသော ဒိုင်၊ ထိုးသားစာရင်းကို ပြန်စစ်ရန် လိုအပ်ပါသည်။")
                            TextButton({profileReviewOpen=true},enabled=!confirming&&!journalError){Text("ရလဒ် ပြန်စစ်မည်")}
                        }
                    }
                }
            }
            if(token==null){
                Spacer(Modifier.height(28.dp))
                Text("Cherry AI ချိတ်ဆက်ရန်",style=MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                Text("ပေးထားတဲ့ ချိတ်ဆက်ဖိုင်ကို တစ်ကြိမ် ရွေးပေးပါ။ နောက်ပိုင်း အလိုအလျောက် ချိတ်ဆက်ပေးမယ်နော်။")
                Button({
                    connecting=true
                    try{activationPicker.launch(arrayOf("text/plain","application/octet-stream"))}
                    catch(_:Exception){connecting=false;status="ချိတ်ဆက်ဖိုင် ရွေး၍မရပါ။"}
                },enabled=!connecting,modifier=Modifier.fillMaxWidth().padding(vertical=12.dp)){
                    Text(if(connecting)"ချိတ်ဆက်နေပါတယ်…" else "ချိတ်ဆက်မည်")
                }
                if(status.isNotEmpty())Text(status,color=MaterialTheme.colorScheme.error)
                if(lastReceipt.isNotBlank())TextButton({diagnostics=true},enabled=!connecting){Text("AI စမ်းသပ်ချက် (Diagnostics)")}
            }else{
                LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=list,verticalArrangement=Arrangement.spacedBy(10.dp),
                    contentPadding=PaddingValues(vertical=14.dp)) {
                    if(history.isEmpty()&&runningQuestion.isBlank())item{
                        Bubble(CherryMessage("assistant","မင်္ဂလာပါရှင့်။ Cherry သုံးနည်းနဲ့ ပတ်သက်ပြီး သိချင်တာ မေးလို့ရပါတယ်နော်။"))
                    }
                    items(history){Bubble(it)}
                    if(runningQuestion.isNotBlank())item{Bubble(CherryMessage("user",runningQuestion))}
                    if(answer.isNotBlank())item{Bubble(CherryMessage("assistant",answer))}
                }
                if(archiveError){
                    Text("စကားဝိုင်း သိမ်းဆည်းမှု အဆင်မပြေပါ။ အဟောင်းတွေကို မဖျက်ထားပါ။",color=MaterialTheme.colorScheme.error)
                    if(answer.isNotBlank())TextButton({clipboard.setText(AnnotatedString(answer))}){Text("အဖြေကို ကူးယူမည်")}
                }
                val state=archiveState
                if(state!=null&&!archiveError){
                    val a=CherryContextBudget.assess(history,prompt.ifBlank{"?"},state.enabledNotes,state.budget)
                    if(a.warning||a.transportLimit)Row(verticalAlignment=Alignment.CenterVertically){
                        Text(if(a.blocked)"စကားဝိုင်းအသစ် စဖို့ လိုပါပြီ။" else "စကားဝိုင်းအရှည် သတ်မှတ်ချက် နီးလာပါပြီ။",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                        TextButton({newChatDialog=true},enabled=!busy&&!archiveWorking&&!confirming&&actionAttempt==null&&profileAttempt==null){Text("အသစ်")}
                    }
                }
                if(pendingReview!=null&&!busy&&actionAttempt==null&&profileAttempt==null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(if(pendingReview?.mutation==null)"စာရင်းအကြိုစစ်ဆေးပြီးပါပြီ။ မသိမ်းရသေးပါ။" else "စာရင်းအကြိုစစ်ဆေးပြီးပါပြီ။ မပြောင်းလဲရသေးပါ။",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                    TextButton({reviewOpen=true}){Text("ကြည့်ရန်")}
                    TextButton({pendingReview=null;reviewOpen=false;pendingProfile=null;profileReviewOpen=false}){Text("ပယ်မည်")}
                }
                if(pendingProfile!=null&&!busy&&actionAttempt==null&&profileAttempt==null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("ဒိုင်၊ ထိုးသားစာရင်း အကြိုစစ်ဆေးပြီးပါပြီ။ မသိမ်းရသေးပါ။",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                    TextButton({profileReviewOpen=true}){Text("ကြည့်ရန်")}
                    TextButton({pendingProfile=null;profileReviewOpen=false}){Text("ပယ်မည်")}
                }
                if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(vertical=6.dp))
                Row(Modifier.fillMaxWidth().padding(bottom=10.dp),verticalAlignment=Alignment.CenterVertically){
                    OutlinedTextField(prompt,{prompt=it},placeholder={Text("Cherry ကို မေးပါ…")},modifier=Modifier.weight(1f),maxLines=4,enabled=!busy&&!archiveError&&!archiveWorking&&!confirming&&actionAttempt==null&&profileAttempt==null)
                    Spacer(Modifier.width(8.dp))
                    Button(if(busy)({stop()})else({start()}),enabled=busy||(!archiveError&&!archiveWorking&&!confirming&&actionAttempt==null&&profileAttempt==null&&prompt.isNotBlank())){Text(if(busy)"ရပ်မယ်" else "ပို့မယ်")}
                }
            }
        }
    }
    val displayedReview=actionAttempt?.takeIf{it.savedId==null}?.review?:pendingReview
    if(reviewOpen&&displayedReview!=null&&!journalError)CherryEntryConfirmation(displayedReview,confirming,actionAttempt!=null,reviewError,
        onConfirm={confirmReview(displayedReview)},onDismiss={reviewOpen=false})
    val displayedProfile=profileAttempt?.takeIf{it.savedId==null}?.review?:pendingProfile
    if(profileReviewOpen&&displayedProfile!=null&&!journalError)AlertDialog(
        onDismissRequest={if(!confirming)profileReviewOpen=false},
        title={Text(if(displayedProfile.operation=="create")"စာရင်းအသစ် အတည်ပြုရန်" else "နာမည်ပြင်ရန် အတည်ပြုပါ")},
        text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(displayedProfile.kind=="agent")"ဒိုင်" else "ထိုးသား")
            displayedProfile.parentName?.let{Text("ဒိုင် — "+it)}
            displayedProfile.targetId?.let{Text("စာရင်း #"+it)}
            displayedProfile.previousName?.let{Text("နာမည်ဟောင်း — "+it)}
            Text("နာမည် — "+displayedProfile.name)
            displayedProfile.rate?.let{Text("ပေါက်ကြေးနှုန်း — "+it)}
            displayedProfile.commissionBasisPoints?.let{Text("ကော်မရှင် — "+java.math.BigDecimal.valueOf(it.toLong(),2).stripTrailingZeros().toPlainString()+"%")}
            Text(if(profileAttempt!=null)"ယခင် အတည်ပြုချက်အတိုင်း ပြန်စစ်ပါ။" else "အချက်အလက်မှန်ကန်မှ အတည်ပြုပေးပါ။")
            if(reviewError.isNotBlank())Text(reviewError,color=MaterialTheme.colorScheme.error)
        }},
        confirmButton={Button({confirmProfile(displayedProfile)},enabled=!confirming){
            Text(if(confirming)"စစ်ဆေးနေပါတယ်…" else if(profileAttempt!=null)"ရလဒ် ပြန်စစ်မည်" else "အတည်ပြု သိမ်းမည်")
        }},
        dismissButton={TextButton({profileReviewOpen=false},enabled=!confirming){Text("ပိတ်မည်")}})
    if(settings)AlertDialog(onDismissRequest={settings=false},title={Text("Cherry AI ဆက်တင်")},text={
        Column(Modifier.heightIn(max=500.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            listOf("auto" to "အလိုအလျောက်","gemma" to "Gemma","groq" to "GPT-OSS").forEach{(v,label)->
                Row(verticalAlignment=Alignment.CenterVertically){RadioButton(preference==v,{preference=v});Text(label)}
            }
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(deep,{deep=it});Text("အသေးစိတ် စဉ်းစားမယ်")}
            TextButton({settings=false;diagnostics=true},enabled=lastReceipt.isNotBlank()){Text("နောက်ဆုံး AI စမ်းသပ်ချက် (Diagnostics)")}
            TextButton({settings=false;newChatDialog=true},enabled=!archiveError){Text("စကားဝိုင်းအသစ်")}
            TextButton({settings=false;historyDialog=true},enabled=!archiveError){Text("စကားဝိုင်းမှတ်တမ်း")}
            TextButton({settings=false;checkpointsOpen=true},enabled=!archiveError&&archiveState!=null){
                Text("လုပ်လက်စနဲ့ ဆုံးဖြတ်ချက်များ")
            }
            TextButton({settings=false;memoryDialog=true},enabled=!archiveError){Text("AI မှတ်ဉာဏ် / စကားဝိုင်း Limit")}
            TextButton({scope.launch{
                try{withContext(Dispatchers.IO){access.clear()};token=null;runningQuestion="";answer="";prompt="";status="";lastReceipt="";pendingReview=null;reviewOpen=false;pendingProfile=null;profileReviewOpen=false}
                catch(_:Exception){status="ချိတ်ဆက်မှု ရှင်း၍မရပါ။"}
                settings=false
            }}){Text("ချိတ်ဆက်မှု ဖြုတ်မည်")}
        }
    },confirmButton={TextButton({settings=false}){Text("ပြီးပြီ")}})
    if(newChatDialog)AlertDialog(onDismissRequest={newChatDialog=false},
        title={Text("စကားဝိုင်းအသစ် စမလား?")},
        text={Text("အဟောင်းကို မှတ်တမ်းထဲ သိမ်းထားမယ်။ မေးခွန်း အသစ်က အဟောင်းကို အကုန်ပြန်မပို့တော့ပါ။ မပို့ရသေးတဲ့ မေးခွန်းကို ဆက်ရေးနိုင်ပါတယ်။")},
        confirmButton={TextButton({newChatDialog=false;changeArchive({archive.newChat()}){
            runningQuestion="";answer="";status=""
        }},enabled=!busy&&!archiveWorking){Text("အသစ်စမယ်")}},
        dismissButton={TextButton({newChatDialog=false}){Text("မစသေးပါ")}})
    if(checkpointsOpen) CherryCheckpointDialog(archive,prompt,{checkpointsOpen=false}) { draft ->
        if(prompt.isBlank()&&!busy&&!archiveWorking&&!confirming&&actionAttempt==null&&profileAttempt==null){
            prompt=draft
            checkpointsOpen=false
        }
    }
    if(historyDialog)CherryHistoryDialog(archive,archiveState?.active?.id.orEmpty(),{historyDialog=false})
    if(memoryDialog&&archiveState!=null)CherryMemoryDialog(archiveState!!,{memoryDialog=false},
        {id,value,complete->changeArchive({archive.saveMemory(id,value)},failed={complete(false)}){complete(true)}},
        {id->changeArchive({archive.removeMemory(id)})},
        {budget,enabled->changeArchive({archive.configure(budget,enabled)})},
        archiveWorking)
    if(diagnostics)AlertDialog(onDismissRequest={diagnostics=false},title={Text("AI စမ်းသပ်ချက်")},text={
        Column(Modifier.heightIn(max=500.dp).verticalScroll(rememberScrollState())){
            lastReceipt.split("\n\n").forEachIndexed{index,section->
                if(index==0)Text(section,style=MaterialTheme.typography.bodySmall)
                else{
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(6.dp))
                    Text(section.substringBefore('\n'),style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary)
                    Text(section.substringAfter('\n',""),style=MaterialTheme.typography.bodySmall)
                }
            }
        }
    },confirmButton={TextButton({clipboard.setText(AnnotatedString(lastReceipt))}){Text("ကူးယူမည်")}},
        dismissButton={TextButton({diagnostics=false}){Text("ပိတ်မည်")}})
}

@Composable private fun Bubble(message: CherryMessage) {
    val mine=message.role=="user"
    Box(Modifier.fillMaxWidth(),contentAlignment=if(mine) Alignment.CenterEnd else Alignment.CenterStart){
        Surface(shape=RoundedCornerShape(20.dp),color=if(mine)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            tonalElevation=if(mine)0.dp else 1.dp,modifier=Modifier.widthIn(max=340.dp)){
            Text(message.content,Modifier.padding(14.dp),color=if(mine)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
        }
    }
}
