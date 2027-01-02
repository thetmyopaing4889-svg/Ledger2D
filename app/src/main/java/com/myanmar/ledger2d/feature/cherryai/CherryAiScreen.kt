package com.myanmar.ledger2d.feature.cherryai

import android.os.SystemClock
import com.myanmar.ledger2d.BuildConfig
import com.myanmar.ledger2d.feature.main.LedgerViewModel
import com.myanmar.ledger2d.feature.main.VoucherPreviewScreen
import com.myanmar.ledger2d.feature.main.AgentSettlementJpegPreview
import com.myanmar.ledger2d.feature.main.CustomerSettlementJpegPreview
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Prevent concurrent screen instances from checking/clearing an in-flight entry/profile approval. */
private object CherryEntryProfileExecution {
    private var active=false
    @Synchronized fun enter():Boolean {if(active)return false;active=true;return true}
    @Synchronized fun leave(){active=false}
}

internal val LocalCherryAiAction = compositionLocalOf<(() -> Unit)?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun CherryAiScreen(nativeRead: CherryNativeRead, voucherVm: LedgerViewModel, onHandoff:(CherryScreenDestination)->Unit, onImport:(ImportTarget?)->Unit, onBack:()->Unit) {
    val context=LocalContext.current
    val access=remember(context){CherryAccess(context)}
    val datesStore=remember(context){CherryDatesStore(context)}
    var dates by remember{mutableStateOf<CherryDates?>(null)}
    var savingDates by remember{mutableStateOf(false)}
    var datesError by remember{mutableStateOf(false)}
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
    var handoffReview by remember { mutableStateOf<Pair<String,CompletableDeferred<Boolean>>?>(null) }
    var isPageHandoff by remember { mutableStateOf(false) }
    var pendingRule by remember { mutableStateOf<CherryRuleReview?>(null) }
    var pendingPayout by remember { mutableStateOf<CherryPayoutReview?>(null) }
    var pendingCommission by remember { mutableStateOf<CherryCommissionReview?>(null) }
    val settingJournal=remember(context){CherrySettingJournal(context)}
    var settingApproval by remember { mutableStateOf<CherrySettingApproval?>(null) }
    var settingReceiptId by remember { mutableStateOf<Long?>(null) }
    var settingJournalError by remember { mutableStateOf(false) }
    var settingAcknowledgeDialog by remember { mutableStateOf(false) }
    var importTarget by remember { mutableStateOf<ImportTarget?>(null) }
    var pendingHandoff by remember { mutableStateOf<CherryScreenDestination?>(null) }
    var localPages by remember { mutableStateOf<List<CherryLocalPage>>(emptyList()) }
    var openLocalPage by remember { mutableStateOf<CherryLocalPage?>(null) }
    var localPageBusy by remember { mutableStateOf(false) }
    var localPageError by remember { mutableStateOf(false) }
    val voucherJournal=remember(context){CherryVoucherJournal(context)}
    var voucherReceipt by remember { mutableStateOf(voucherJournal.receipt()) }
    val agentSettlementJournal=remember(context){CherrySettlementJournal(context,"agent")}
    val customerSettlementJournal=remember(context){CherrySettlementJournal(context,"customer")}
    var agentSettlementReceipt by remember { mutableStateOf(agentSettlementJournal.receipt()) }
    var customerSettlementReceipt by remember { mutableStateOf(customerSettlementJournal.receipt()) }
    var pendingSettlement by remember { mutableStateOf<CherrySettlementReview?>(null) }
    var completionPreview by remember { mutableStateOf(false) }
    var settlementOpen by remember { mutableStateOf(false) }
    var pendingVoucher by remember { mutableStateOf<CherryVoucherReview?>(null) }
    var voucherOpen by remember { mutableStateOf(false) }
    var pendingReview by remember { mutableStateOf<CherryEntryReview?>(null) }
    var actionAttempt by remember { mutableStateOf<CherryEntryAttempt?>(null) }
    val profileJournal=remember(context){CherryProfileJournal(context)}
    var pendingProfile by remember { mutableStateOf<CherryProfileReview?>(null) }
    var profileAttempt by remember { mutableStateOf<CherryProfileAttempt?>(null) }
    var continuingCustomer by remember { mutableStateOf(false) }
    var continuationError by remember { mutableStateOf("") }
    var profileReviewOpen by remember { mutableStateOf(false) }
    var entryMissing by remember { mutableStateOf(false) }
    var profileMissing by remember { mutableStateOf(false) }
    var missingReceiptDialog by remember { mutableStateOf<String?>(null) }
    var journalError by remember { mutableStateOf(false) }
    var reviewOpen by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var reviewError by remember { mutableStateOf("") }
    BackHandler(enabled=confirming){}

    val launch=LocalCherryOrigin.current
    var prompt by remember { mutableStateOf("") }
    fun holdDraft(){
        if(loaded)launch?.unsent?.hold(archiveState?.active?.id?.takeIf{token!=null&&!archiveError},prompt)
    }
    LaunchedEffect(access){
        token=withContext(Dispatchers.IO){access.load()}
        dates=withContext(Dispatchers.IO){runCatching{datesStore.load()}.getOrNull()}
        try{archiveState=withContext(Dispatchers.IO){archive.load()}}
        catch(e:CancellationException){throw e}
        catch(_:Exception){archiveError=true}
        try{withContext(Dispatchers.IO){journal.load() to profileJournal.load()}.let{(entry,profile)->actionAttempt=entry?.copy(savedId=null,additionalSavedIds=emptyList());profileAttempt=profile?.copy(savedId=null);check(entry==null||profile==null)}}
        catch(e:CancellationException){throw e}
        catch(_:Exception){journalError=true}
        try{
            settingApproval=withContext(Dispatchers.IO){settingJournal.load()}
            settingReceiptId=settingApproval?.let{nativeRead.readSettingReceipt(it)}
        }catch(e:CancellationException){throw e}
        catch(_:Exception){settingJournalError=true}
        prompt=launch?.unsent?.take(archiveState?.active?.id?.takeIf{token!=null&&!archiveError}).orEmpty()
        loaded=true
    }
    var pageContext by remember{mutableStateOf(launch?.takePage())}
    var includePage by remember{mutableStateOf(false)}
    val history=archiveState?.active?.messages.orEmpty()
    // This greeting is visual only and never enters history, memory, diagnostic receipts or the wire.
    val welcome=remember(archiveState?.active?.id,dates,token!=null){
        cherryGreeting(java.time.LocalDateTime.now(),dates?:CherryDates())
    }
    var runningQuestion by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var client by remember { mutableStateOf<CherryAiClient?>(null) }
    var preference by remember { mutableStateOf("auto") }
    var deep by remember { mutableStateOf(false) }
    var usage by remember{mutableStateOf(CherryUsageView())}
    var usageFirst by remember{mutableStateOf(false)}
    var settings by remember { mutableStateOf(false) }
    var diagnostics by remember { mutableStateOf(false) }
    val attempts = remember { CherryAttemptHistory() }
    val geometry = remember { CherryViewportObservation() }
    var receiptIndex by remember { mutableIntStateOf(0) }
    val feedbackView=androidx.compose.ui.platform.LocalView.current
    val clipboard=LocalClipboardManager.current
    val list=rememberLazyListState()
    val appearance=remember(context){context.applicationContext.getSharedPreferences("cherry_preview_display",android.content.Context.MODE_PRIVATE)}
    var focus by remember{mutableStateOf(appearance.getBoolean("focus",false))}
    var reduced by remember{mutableStateOf(appearance.getBoolean("reduced",false))}
    val drawer=rememberDrawerState(DrawerValue.Closed)
    var stage by remember{mutableStateOf(CherryActivity.Idle)}
    var reportCards by remember{mutableStateOf(emptyList<CherryReportCard>())}
    var digitSheets by remember{mutableStateOf(emptyList<CherryDigitSheet>())}
    fun toggleFocus(){
        focus=!focus
        appearance.edit().putBoolean("focus",focus).apply()
    }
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
                attempts.record(trace.receipt(connectionTerminal,diagnosticNow(),connectionError))
                connecting=false
            }
        }
    }
    fun actionDiagnostic(value:String){
        attempts.annotateLatest("ENTRY",value)
    }
    fun confirmReview(review:CherryEntryReview){
        if(confirming||journalError||settingJournalError||settingApproval!=null||busy||archiveWorking||profileAttempt!=null||actionAttempt?.savedId!=null)return
        if((actionAttempt?.review?:pendingReview)!=review)return
        confirming=true;reviewError="";entryMissing=false
        scope.launch {
            // Fresh approval only writes. A persisted attempt only reads its audit receipt.
            withContext(NonCancellable){
                if(!CherryEntryProfileExecution.enter()){confirming=false;return@withContext}
                try{
                    val prior=withContext(Dispatchers.IO){journal.load()}
                    val recovering=actionAttempt!=null||prior!=null
                    val attempt=if(recovering)checkNotNull(prior).also{check(it.review==review)}else withContext(Dispatchers.IO){journal.begin(review)}
                    actionAttempt=attempt.copy(savedId=null,additionalSavedIds=emptyList());pendingReview=null
                    val savedIds=if(recovering){
                        val receipt=nativeRead.readEntryReceipt(review)
                        if(receipt==null){entryMissing=true;reviewError="ပြီးစီးမှုမှတ်တမ်း မတွေ့ပါ။ ထပ်မလုပ်ပါ။ မူရင်းစာရင်းကို စစ်ပါ။";reviewOpen=false;return@withContext}
                        check(attempt.savedIds.isEmpty()||attempt.savedIds==receipt.ids)
                        receipt.ids
                    }else nativeRead.confirmEntryReview(review).ids
                    check(savedIds.size==review.drafts.size&&savedIds.distinct().size==savedIds.size&&savedIds.all{it>0}&&(review.mutation==null||savedIds.single()==review.mutation.entryId))
                    actionAttempt=CherryEntryAttempt(review,savedIds.first(),savedIds.drop(1))
                    try{withContext(Dispatchers.IO){journal.saved(review,savedIds)}}
                    catch(_:Exception){reviewError="လုပ်ဆောင်ချက် ပြီးပါပြီ။ အတည်ပြုမှုမှတ်တမ်းကို ပြန်စစ်ရန် လိုနိုင်ပါသည်။"}
                    reviewOpen=false
                    if(!recovering&&android.os.Build.VERSION.SDK_INT>=30&&feedbackView.hasWindowFocus()){
                        runCatching{feedbackView.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)}
                    }
                    actionDiagnostic("Owner confirmed; native receipt verified; "+(review.mutation?.operation?:"saved"))
                }catch(_:DirectEntryReviewChangedException){
                    try{
                        withContext(Dispatchers.IO){journal.clear(review)}
                        actionAttempt=null;pendingRule=null;pendingPayout=null;pendingCommission=null;pendingHandoff=null;importTarget=null;digitSheets=emptyList();reportCards=emptyList();localPages=emptyList();openLocalPage=null;pendingReview=null;reviewOpen=false;pendingProfile=null;profileReviewOpen=false;pendingVoucher=null;voucherOpen=false;pendingSettlement=null;settlementOpen=false
                        status="အကြိုစစ်ဆေးထားတဲ့ အချက်အလက် ပြောင်းလဲသွားပါပြီ။ စာရင်း မပြောင်းလဲခဲ့ပါ။ အသစ်ပြန်စစ်ပေးပါ။"
                    }catch(_:Exception){reviewError="အချက်အလက် ပြောင်းလဲသွားပါပြီ။ မှတ်တမ်း ရှင်း၍မရသေးပါ။ ပြန်စစ်ပေးပါ။"}
                    actionDiagnostic("Native revalidation rejected; no ledger change")
                }catch(_:Exception){
                    // A journal write may have completed just before an error;
                    // re-open the durable attempt rather than creating a new token.
                    try{withContext(Dispatchers.IO){journal.load()}?.let{actionAttempt=it.copy(savedId=null,additionalSavedIds=emptyList());pendingReview=null}}
                    catch(_:Exception){journalError=true}
                    reviewError="သိမ်းဆည်းမှုရလဒ်ကို အတည်မပြုနိုင်သေးပါ။ ဒီအတည်ပြုချက်အတိုင်း ပြန်စစ်ပေးပါ။"
                    actionDiagnostic("Local confirmation outcome unverified; read receipt only")
                }finally{CherryEntryProfileExecution.leave();confirming=false}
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
        attempts.annotateLatest("DIRECTORY",value)
    }
    fun confirmProfile(review:CherryProfileReview){
        if(confirming||journalError||settingJournalError||settingApproval!=null||busy||archiveWorking||actionAttempt!=null||profileAttempt?.savedId!=null)return
        if((profileAttempt?.review?:pendingProfile)!=review)return
        confirming=true;reviewError="";profileMissing=false
        scope.launch{
            withContext(NonCancellable){
                if(!CherryEntryProfileExecution.enter()){confirming=false;return@withContext}
                try{
                    val prior=withContext(Dispatchers.IO){profileJournal.load()}
                    val recovering=profileAttempt!=null||prior!=null
                    val attempt=if(recovering)checkNotNull(prior).also{check(it.review==review)}else withContext(Dispatchers.IO){profileJournal.begin(review)}
                    profileAttempt=attempt.copy(savedId=null);pendingProfile=null
                    val id=if(recovering){
                        val receipt=nativeRead.readProfileReceipt(review)
                        if(receipt==null){profileMissing=true;reviewError="ပြီးစီးမှုမှတ်တမ်း မတွေ့ပါ။ ထပ်မလုပ်ပါ။ မူရင်းစာရင်းကို စစ်ပါ။";profileReviewOpen=false;return@withContext}
                        check(attempt.savedId==null||attempt.savedId==receipt)
                        receipt
                    }else nativeRead.confirmProfileReview(review)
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
                    try{withContext(Dispatchers.IO){profileJournal.load()}?.let{profileAttempt=it.copy(savedId=null);pendingProfile=null}}
                    catch(_:Exception){journalError=true}
                    reviewError="သိမ်းဆည်းမှုရလဒ် မသေချာသေးပါ။ ဒီအတည်ပြုချက်အတိုင်း ပြန်စစ်ပေးပါ။"
                    profileDiagnostic("Local directory outcome unverified; read receipt only")
                }finally{CherryEntryProfileExecution.leave();confirming=false}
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
    // Owner may abandon an unresolved attempt after checking the original app.
    // Recheck absence before clearing; never run a writer on this path.
    fun dismissMissingReceipt(kind:String){
        if(confirming||journalError)return
        confirming=true
        scope.launch{
            if(!CherryEntryProfileExecution.enter()){confirming=false;return@launch}
            try{
                if(kind=="entry"&&entryMissing){
                    val attempt=checkNotNull(actionAttempt)
                    if(nativeRead.readEntryReceipt(attempt.review)==null){
                        withContext(Dispatchers.IO){journal.clear(attempt.review)}
                        actionAttempt=null;entryMissing=false;reviewOpen=false;reviewError=""
                    }else{entryMissing=false;reviewError="မှတ်တမ်းတွေ့ပါပြီ။ ရလဒ် ပြန်စစ်ပါ။"}
                }else if(kind=="profile"&&profileMissing){
                    val attempt=checkNotNull(profileAttempt)
                    if(nativeRead.readProfileReceipt(attempt.review)==null){
                        withContext(Dispatchers.IO){profileJournal.clear(attempt.review)}
                        profileAttempt=null;profileMissing=false;profileReviewOpen=false;reviewError=""
                    }else{profileMissing=false;reviewError="မှတ်တမ်းတွေ့ပါပြီ။ ရလဒ် ပြန်စစ်ပါ။"}
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){reviewError="မှတ်တမ်း မစစ်နိုင်သေးပါ။ မပိတ်ခဲ့ပါ။"}
            finally{CherryEntryProfileExecution.leave();confirming=false}
        }
    }
    fun checkSettingReceipt(){
        if(confirming)return
        confirming=true
        scope.launch{
            try{
                settingApproval=withContext(Dispatchers.IO){settingJournal.load()}
                settingReceiptId=settingApproval?.let{nativeRead.readSettingReceipt(it)}
                settingJournalError=false
            }catch(e:CancellationException){throw e}
            catch(_:Exception){settingJournalError=true;settingReceiptId=null}
            finally{confirming=false}
        }
    }
    fun acknowledgeSettingReceipt(){
        val approval=settingApproval?:return
        if(confirming||settingJournalError)return
        confirming=true
        scope.launch{
            try{
                check(withContext(Dispatchers.IO){settingJournal.clear(approval)})
                settingApproval=null;settingReceiptId=null
            }catch(e:CancellationException){throw e}
            catch(_:Exception){status="မှတ်တမ်း မပိတ်နိုင်သေးပါ။ ပြန်စစ်ပါ။"}
            finally{confirming=false}
        }
    }
    // Called only by a fresh native confirm button. Recovery never invokes this writer.
    fun confirmSetting(approval:CherrySettingApproval,write:suspend ()->Long,discard:()->Unit){
        if(confirming||journalError||settingJournalError||settingApproval!=null||busy||archiveWorking||actionAttempt!=null||profileAttempt!=null)return
        confirming=true;settingReceiptId=null
        scope.launch{
            withContext(NonCancellable){
                var began=false
                try{
                    began=withContext(Dispatchers.IO){settingJournal.begin(approval)}
                    check(began)
                    settingApproval=approval
                    val id=write()
                    val verified=nativeRead.readSettingReceipt(approval)
                    check(id>0&&id==verified)
                    settingReceiptId=verified
                    voucherVm.notifyCherryCommissionChanged()
                    status="အတည်ပြုထားသော ပြောင်းလဲမှု ပြီးပါပြီ။"
                }catch(_:CherryCommissionChanged){
                    status="အချက်အလက် ပြောင်းသွားပါပြီ။ မပြောင်းခဲ့ပါ။ အသစ်ပြန်စစ်ရန် မှတ်တမ်းကို အရင်စစ်ပါ။"
                }catch(_:Exception){
                    status="ရလဒ် အတည်မပြုနိုင်သေးပါ။ မူရင်းစာရင်းကို ပြန်စစ်ပါ။ အလိုအလျောက် ထပ်မလုပ်ပါ။"
                }finally{
                    if(began)settingJournal.release(approval)
                    try{
                        settingApproval=withContext(Dispatchers.IO){settingJournal.load()}
                        settingReceiptId=settingApproval?.let{nativeRead.readSettingReceipt(it)}
                        settingJournalError=false
                    }catch(_:Exception){settingJournalError=true;settingReceiptId=null}
                    discard();confirming=false
                }
            }
        }
    }
    fun stop(){client?.cancel();job?.cancel()}
    DisposableEffect(Unit){onDispose {client?.cancel();job?.cancel()}}
    fun changeArchive(action:()->CherryChatState, failed:()->Unit={}, done:()->Unit={}){
        if(archiveWorking||busy||archiveError||confirming||settingJournalError||settingApproval!=null||actionAttempt!=null||profileAttempt!=null){failed();return}
        pendingRule=null;pendingPayout=null;pendingCommission=null;pendingHandoff=null;importTarget=null;digitSheets=emptyList();reportCards=emptyList();localPages=emptyList();openLocalPage=null;pendingReview=null;reviewOpen=false;pendingProfile=null;profileReviewOpen=false;pendingVoucher=null;voucherOpen=false;pendingSettlement=null;settlementOpen=false
        archiveWorking=true
        scope.launch {
            try{
                val next=withContext(Dispatchers.IO){action()}
                if(next.active.id!=archiveState?.active?.id){
                    includePage=false;pageContext=null;usage=CherryUsageView()
                }
                archiveState=next;stage=CherryActivity.Idle;done()
            }
            catch(e:CancellationException){throw e}
            catch(_:Exception){status="စကားဝိုင်း သိမ်းဆည်းမှု မအောင်မြင်ပါ။ ထပ်စမ်းကြည့်ပါ။";failed()}
            finally{archiveWorking=false}
        }
    }
    fun start(resumedPage:CherryLocalPage?=null,sendDraft:Boolean=false){
        val key=token ?: return
        if(resumedPage!=null&&(resumedPage.ticket==null||localPages.none{it===resumedPage}))return
        if(includePage&&resumedPage!=null){status="မူလစာမျက်နှာကို ဖယ်ပြီးမှ ဆက်ဖတ်ပါ။";return}
        val attached=pageContext?.takeIf{includePage&&resumedPage==null}
        val keepDraft=resumedPage!=null&&!sendDraft
        val draft=prompt.trim()
        val q=if(resumedPage==null)cherryQuestion(draft,attached) else cherryNextPageQuestion(draft,sendDraft)
        val state=archiveState?:return
        if(busy||archiveWorking||archiveError||confirming||settingJournalError||settingApproval!=null||actionAttempt!=null||profileAttempt!=null||q.isBlank())return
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
            attempts.record(trace.receipt("blocked",diagnosticNow(),reason))
            if(q.toByteArray().size>8000||history.isEmpty())status="မေးခွန်းကို အပိုင်းခွဲပြီး မေးပေးပါနော်။"
            else newChatDialog=true
            return
        }
        pendingRule=null;pendingPayout=null;pendingCommission=null;pendingHandoff=null;importTarget=null;digitSheets=emptyList();reportCards=emptyList();localPages=emptyList();openLocalPage=null;pendingReview=null;reviewOpen=false;pendingProfile=null;profileReviewOpen=false;pendingVoucher=null;voucherOpen=false;pendingSettlement=null;settlementOpen=false;reviewError=""
        val questionDay = CherryConversation.captureCalendarDay()
        includePage=false
        usage=CherryUsageView(running=true)
        val session=CherryAiClient();client=session;busy=true;if(!keepDraft)prompt="";runningQuestion=q;answer="";status="Cherry စဉ်းစားနေပါတယ်…"
        var terminal="failed"
        var diagnosticError=""
        var draftCalls=0
        var negotiated=0
        val comparison = CherryProfileComparison()
        var localReview:CherryEntryReview?=null
        var localProfile:CherryProfileReview?=null
        var localVoucher:CherryVoucherReview?=null
        var localSettlement:CherrySettlementReview?=null
        var localCommission:CherryCommissionReview?=null
        var localPayout:CherryPayoutReview?=null
        var localRule:CherryRuleReview?=null
        var localHandoff:CherryScreenDestination?=null
        var localImport:ImportTarget?=null
        var handoffCalls=0
        stage=CherryActivity.Connecting
        val localReports=mutableListOf<CherryReportCard>()
        val localDigits=mutableListOf<CherryDigitSheet>()
        val reviewedPages=linkedMapOf<String,CherryLocalPage>()
        var receivedPageTickets=emptyList<CherryPageTicket>()
        val voucherEvidence=mutableMapOf<Long,String>()
        val candidateSnapshotKey=java.util.UUID.randomUUID().toString()
        job=scope.launch {
            try {
                if(attached!=null){
                    val matches=try{nativeRead.matchesPage(attached)}catch(e:CancellationException){throw e}catch(_:Exception){false}
                    if(!matches){
                        pageContext=null
                        runningQuestion=""
                        throw CherryFailure("page_scope_changed")
                    }
                }
                session.ask(key,history.toList(),q,preference,deep,nativeRead::directoryCount,{type,args->
                    if(type in setOf(CherryEntryDraft.scope,CherryEntryBatch.scope,CherryEntryMutation.scope)){
                        draftCalls++
                        val prepared=nativeRead.prepareEntryReview(args,type)
                        localReview=prepared.review
                        prepared.response
                    }else if(type==CherrySessionRule.scope){
                        draftCalls++
                        val prepared=nativeRead.prepareSessionRuleReview(args)
                        localRule=prepared.review
                        prepared.response
                    }else if(type==CherryPayoutChange.scope){
                        draftCalls++
                        val prepared=nativeRead.preparePayoutReview(args)
                        localPayout=prepared.review
                        prepared.response
                    }else if(type==CherryCommissionChange.scope){
                        draftCalls++
                        val prepared=nativeRead.prepareCommissionReview(args)
                        localCommission=prepared.review
                        prepared.response
                    }else if(type in CherrySettlementPreview.scopes){
                        draftCalls++
                        val prepared=CherrySettlementPreview.prepare(voucherVm,type,args,proposal=negotiated>=36,optionalRate=negotiated>=41)
                        localSettlement=prepared.review
                        prepared.response
                    }else if(type==CherryVoucherPreview.scope){
                        draftCalls++
                        val prepared=nativeRead.prepareVoucher(args,voucherEvidence,bound=negotiated>=39,snapshotKey=candidateSnapshotKey)
                        localVoucher=prepared.review
                        prepared.response
                    }else if(type==CherryDirectoryProfile.scope){
                        draftCalls++
                        if(negotiated>=14){
                            val prepared=nativeRead.prepareProfileReview(args)
                            localProfile=prepared.review
                            prepared.response
                        }else nativeRead.typedRead(type,args,voucherEvidence)
                    }else nativeRead.typedRead(type,args,voucherEvidence)
                },state,
                    {action,bytes,maxHits->CherryHistoryRead.read(archive,state.active.id,action,bytes,maxHits)}, questionDay, reviewedRead={ scope,args ->
                    val destination=if(scope==CherryDashboardRead.scope)CherryScreenDestination.fromAction(args) else null
                    val smart=if(scope==CherryDashboardRead.scope&&negotiated>=55)ImportTarget.from(args) else null
                    if(destination!=null||smart!=null)handoffCalls++
                    val description=nativeRead.describeReview(scope,args,recorded=negotiated>=38,latestExtended=negotiated>=39)
                    val unavailable=org.json.JSONObject().put("scope",scope).put("status","unavailable")
                    if(description==null)unavailable else {
                        // The signed request and native description have already been checked.
                        // Only handoffs need a choice here. Writes keep their own native confirmations.
                        val allowed=cherryPermitScopedRead(scope,args.optString("view")) {
                            val decision=CompletableDeferred<Boolean>()
                            withContext(Dispatchers.Main.immediate){
                                isPageHandoff=destination!=null
                                handoffReview=description to decision
                                trace.observe(CherryEvent("review_wait_started",nativeScope=scope),diagnosticNow())
                            }
                            try {
                                kotlinx.coroutines.withTimeoutOrNull(85000){decision.await()}==true
                            }finally{
                                withContext(NonCancellable+Dispatchers.Main.immediate){
                                    trace.observe(CherryEvent("review_wait_ended",nativeScope=scope),diagnosticNow())
                                    if(handoffReview?.second===decision){handoffReview=null;isPageHandoff=false}
                                }
                            }
                        }
                        if(!allowed)throw CherryFailure("canceled")
                        val result=if(resumedPage!=null)resumedPage.readForAi(nativeRead,args,description) else nativeRead.readReviewed(scope,args,description,voucherEvidence,recorded=negotiated>=38,snapshotKey=candidateSnapshotKey,latestExtended=negotiated>=39)
                        if(negotiated>=55 && scope==CherryDashboardRead.scope && resumedPage==null &&
                            result.optString("scope")==scope && result.optString("status")=="ok"){
                            comparison.checked(args.optString("view"))
                        }
                        if(scope==result.optString("scope"))CherryReportCard.from(result,description)?.let{localReports.add(it)}
                        if(scope==CherryDashboardRead.scope && args.optString("view") in setOf("AGENT_DIGIT_LEDGER","AGENT_DIGIT_GROUPS")){
                            CherryDigitSheet.from(result,description)?.let{localDigits.add(it)}
                        }
                        if(negotiated>=44)(if(resumedPage!=null)resumedPage.acceptNext(result,description) else CherryLocalPage.from(result,candidateSnapshotKey,description))?.let{page->
                            reviewedPages[page.scopeKey]=page
                        }
                        if(smart!=null&&result.optString("status")=="ok")localImport=smart
                        if(destination!=null&&result.optString("status")=="ok"&&result.optString("handoff")==destination.name)localHandoff=destination
                        result
                    }
                },pageResume=resumedPage?.ticket,onPageTickets={receivedPageTickets=it}){ event ->
                    withContext(Dispatchers.Main.immediate){
                        if(event.type=="native_result")comparison.accepted(
                            event.nativeScope==CherryDashboardRead.scope && event.nativeStatus=="ok")
                        trace.observe(event,SystemClock.elapsedRealtime())
                        usage=usage.observe(event,System.currentTimeMillis())
                        stage=when(event.type){
                            "native_read","local_read_started","search","tool_discovery"->CherryActivity.Tool
                            "local_read_finished","route","status_ready"->CherryActivity.Waiting
                            "text"->CherryActivity.Streaming
                            else->stage
                        }
                        when(event.type){
                            "status_ready"->negotiated=event.protocol?:0
                            "search"->status="လိုအပ်တဲ့ အချက်အလက်တွေ ရှာနေပါတယ်…"
                            "tool_discovery"->status="လိုအပ်တဲ့ လုပ်ဆောင်ချက်တွေ စစ်နေပါတယ်…"
                            "native_read"->status=cherryReadStatus(event.nativeScope)
                            "local_read_finished"->status="ရလဒ်ကို စစ်ဆေးနေပါတယ်…"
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
                    val completedAnswer=answer+reviewedPages.values.joinToString("\n\n",prefix=if(reviewedPages.isEmpty())"" else "\n\nဖုန်းမှ စစ်ဆေးထားသော စာမျက်နှာ အခြေအနေ\n"){if(resumedPage!=null)it.turnCoverage else it.coverage}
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
                if(draftCalls==0&&handoffCalls==0){
                    digitSheets=localDigits.toList()
                    reportCards=localReports.toList()
                }
                if(negotiated>=44&&draftCalls==0&&handoffCalls==0)localPages=reviewedPages.values.filter{it.next!=null}.map{it.withTicket(receivedPageTickets)}
                // ask() has verified the native-result receipt and terminal answer.
                // A partial/canceled/failed or multi-draft turn cannot expose Save.
                if(negotiated>=30&&handoffCalls==1&&draftCalls==0&&!journalError){pendingHandoff=localHandoff;importTarget=localImport}
                if(negotiated>=10&&draftCalls==1&&handoffCalls==0&&!journalError){
                    pendingReview=localReview
                    if(negotiated>=14){pendingProfile=localProfile;profileReviewOpen=localProfile!=null}
                    if(negotiated>=31)pendingCommission=localCommission
                    if(negotiated>=34)pendingPayout=localPayout
                    if(negotiated>=35)pendingRule=localRule
                    if(negotiated>=19)pendingVoucher=localVoucher
                    if(negotiated>=20)pendingSettlement=localSettlement
                    completionPreview=negotiated>=36
                    if(completionPreview){
                        reviewOpen=localReview!=null
                        voucherOpen=localVoucher!=null&&voucherJournal.receipt()?.state!="uncertain"
                        val settlementReceipt=if(localSettlement is CherrySettlementReview.Agent)agentSettlementJournal.receipt() else customerSettlementJournal.receipt()
                        settlementOpen=localSettlement!=null&&settlementReceipt?.state !in setOf("uncertain","rebate_pending")
                    }
                }
                else if(negotiated>=10&&(draftCalls>1||handoffCalls>1||draftCalls>0&&handoffCalls>0))status=if(negotiated>=13)"လုပ်ဆောင်ချက် အကြိုစစ်ဆေးမှု တစ်ခုထက်ပိုနေပါတယ်။ တစ်ခုချင်း ပြန်မေးပေးပါ။" else "စာရင်းအကြိုစစ်ဆေးချက် တစ်ခုထက်ပိုနေပါတယ်။ ဒိုင်၊ ထိုးသား၊ ရက်နှင့် အချိန်တူသော စာရင်းများကို တစ်စုတည်း ပြန်မေးပေးပါ။"
            }catch(e:CancellationException){
                terminal="canceled";diagnosticError="client_canceled"
                status="ရပ်ထားပါတယ်။ ထပ်မေးနိုင်ပါတယ်။";if(!keepDraft)prompt=if(attached==null)q else draft
            }catch(e:Exception){
                diagnosticError=(e as? CherryFailure)?.code ?: "transport_or_client_error"
                if(diagnosticError=="canceled")terminal="canceled"
                status=cherryProviderFailure(diagnosticError) ?: when((e as? CherryFailure)?.code){
                    "unauthorized"->"ချိတ်ဆက်မှု မမှန်တော့ပါ။ ဆက်တင်ထဲ ချိတ်ဆက်မှုဖြုတ်ပြီး ပြန်ချိတ်ပါ။"
                    "disabled"->"Cherry AI ကို Server မှာ ဖွင့်ပေးဖို့ လိုသေးပါတယ်။"
                    "status_timeout","status_transport_error"->"AI ဆီ မေးခွန်း မပို့ရသေးပါ။ ချိတ်ဆက်မှု စစ်ဆေးလို့ မရသေးပါဘူး။"
                    "rate_limited","quota_exhausted"->"AI အသုံးပြုခွင့် ခဏပြည့်နေပါတယ်။ နောက်မှ ထပ်မေးပါနော်။"
                    "page_scope_changed"->"ဒိုင်နဲ့ ထိုးသား အချက်အလက်ကို အတည်မပြုနိုင်လို့ မပို့ရသေးပါ။ မူလစာမျက်နှာမှာ ပြန်ရွေးပေးပါ။"
                    "agent_report_unclear"->"ဒိုင်တစ်ယောက်ရဲ့ နာမည် ဒါမှမဟုတ် နံပါတ်၊ ကြည့်ချင်တဲ့ ရက်နဲ့ အစီရင်ခံစာလား၊ အသားတင်ကော်မရှင်လား ပြောပေးပါနော်။ တစ်ခါမှာ ၃၁ ရက်အထိ ကြည့်လို့ရပါတယ်ရှင့်။"
                    "statement_identity_required"->"စာရင်းရှင်းတမ်းအတွက် ဒိုင်နဲ့ ထိုးသားကို အတိအကျ မခွဲနိုင်သေးဘူးရှင့်။ အဲဒီတုန်းက စာရင်းတင်ခဲ့တဲ့ ဒိုင်နဲ့ ထိုးသားကို ပြောပေးပါနော်။"
                    "read_draw_unclear"->"ကြည့်ချင်တဲ့ ရက်နဲ့ အကြိမ် မသေချာသေးပါဘူးရှင့်။ ဘယ်ရက်အတွက် မနက်ပွဲ၊ ညနေပွဲ ဒါမှမဟုတ် နှစ်ပွဲလုံး ကြည့်ချင်တာလဲ ပြောပေးပါနော်။"
                    "read_identity_unclear"->"ဘယ်သူ့စာရင်းကို ကြည့်မလဲ မသေချာသေးပါဘူးရှင့်။ စာရင်းတင်ခဲ့တဲ့ ဒိုင်နဲ့ ထိုးသားနာမည်ကို ပြောပေးပါနော်။ နာမည်တူရင် ဒိုင် #၃၊ ထိုးသား #၁၂ လိုမျိုး သက်ဆိုင်ရာ နံပါတ်နဲ့ ပြောပေးပါရှင့်။"
                    "read_context_only"->"အရင်စာရင်းကို ဆက်ကြည့်ဖို့ပဲ နားလည်ထားပါတယ်ရှင့်။ စာရင်းပြင်ချင်ရင် ပြင်မယ့်အချက်ကို သီးသန့်ပြောပေးပါနော်။"
                    "statement_scope_invalid"->"ဒိုင်နဲ့ ထိုးသားတစ်ဦးစီအတွက် စမယ့်ရက်နဲ့ ဆုံးမယ့်ရက်ကို ၃၁ ရက်အတွင်း သတ်မှတ်ပေးပါနော်။"
                    "invalid_tool","invalid_tool_group","invalid_tool_slot","invalid_tool_arguments","invalid_tool_name"->"AI ရွေးထားတဲ့ လုပ်ဆောင်ချက်ကို စစ်ဆေးလို့ မအောင်မြင်ပါ။ စာရင်း မပြောင်းခဲ့ပါ။"
                    "preview_unverified"->"ဖုန်းက အကြိုစစ်ဆေးချက် မရသေးပါ။ မသိမ်းရသေးပါ။"
                    "upstream_capacity","upstream_unavailable","provider_timeout"->"AI ဝန်ဆောင်မှု ခဏ မရသေးပါ။ နောက်မှ ပြန်စမ်းပါ။"
                    "repeat_tool"->"လုပ်ဆောင်ချက် ထပ်နေတဲ့အတွက် ရပ်ထားပါတယ်။ မေးခွန်းကို ပြန်မေးနိုင်ပါတယ်နော်။"
                    "agent_transport_limit"->"လုပ်ဆောင်ချက်ရဲ့ သတ်မှတ်ချက် ပြည့်သွားပါတယ်။ မပြီးသေးတဲ့အပိုင်းကို သီးသန့်မေးနိုင်ပါတယ်နော်။"
                    "canceled"->"ရပ်ထားပါတယ်။"
                    "page_resume_unsupported"->"ဒီ Gateway မှာ AI နောက်စာမျက်နှာ ဖတ်ခြင်း မရသေးပါ။ အသစ်ပြန်မေးပါ။"
                    "archive_save_failed"->"အဖြေ သိမ်းဆည်း၍ မရပါ။ ဒီအဖြေကို မပိတ်ခင် ကူးယူထားပါ။"
                    else->"ဆက်သွယ်မှု အဆင်မပြေသေးပါ။ ထပ်မေးကြည့်ပါနော်။"
                }
                if(!keepDraft)prompt=if(attached==null)q else draft
            }finally{
                val key=attempts.record(trace.receipt(terminal,SystemClock.elapsedRealtime(),diagnosticError))
                comparison.role(terminal)?.let { customer ->
                    observeCherryProfile(context.applicationContext,scope,attempts,key,customer)
                }
                usage=usage.copy(running=false,interrupted=terminal!="complete")
                stage=when(terminal){
                    "complete"->CherryActivity.Done
                    "canceled"->CherryActivity.Stopped
                    else->CherryActivity.Failed
                }
                busy=false;client=null;job=null
            }
        }
    }
    val visibleSettlement=pendingSettlement
    if(settlementOpen&&visibleSettlement!=null){
        when(visibleSettlement){
            is CherrySettlementReview.Agent->AgentSettlementJpegPreview(voucherVm,visibleSettlement.agentId,
                visibleSettlement.session,visibleSettlement.document,
                reviewedExport={renderer->exportReviewedAgentSettlement(context,voucherVm,visibleSettlement,renderer)},
                onReceipt={receipt->agentSettlementReceipt=receipt;status=receipt.message();if(completionPreview){settlementOpen=false;pendingSettlement=null}},
                reviewedScopeText=visibleSettlement.label(),
                onBack={settlementOpen=false;pendingSettlement=null;agentSettlementReceipt=agentSettlementJournal.receipt()?:agentSettlementReceipt})
            is CherrySettlementReview.Customer->CustomerSettlementJpegPreview(voucherVm,visibleSettlement.customerId,visibleSettlement.source,
                reviewedExport={renderer,rate,bp->exportReviewedCustomerSettlement(context,voucherVm,visibleSettlement,renderer,rate,bp)},
                onReceipt={receipt->customerSettlementReceipt=receipt;status=receipt.message();if(completionPreview){settlementOpen=false;pendingSettlement=null}},
                reviewedScopeText=visibleSettlement.label()+" • ထိုးသား #"+visibleSettlement.customerId,
                proposedRebateBasisPoints=visibleSettlement.proposedRebateBasisPoints,
                onBack={settlementOpen=false;pendingSettlement=null;customerSettlementReceipt=customerSettlementJournal.receipt()?:customerSettlementReceipt})
        }
        return
    }
    val visibleVoucher=pendingVoucher
    if(voucherOpen&&visibleVoucher!=null){
        VoucherPreviewScreen(voucherVm,visibleVoucher.customerId,visibleVoucher.date,visibleVoucher.session,visibleVoucher.entryIds,
            reviewed=visibleVoucher,
            reviewedExport={renderer->exportReviewedVoucher(context,nativeRead,visibleVoucher,renderer)},
            onReceipt={receipt->voucherReceipt=receipt;status=receipt.message();if(completionPreview){voucherOpen=false;pendingVoucher=null}},
            onBack={voucherOpen=false;pendingVoucher=null;voucherReceipt=voucherJournal.receipt()?:voucherReceipt})
        return
    }
    val canChange=loaded&&!busy&&!archiveWorking&&!confirming&&!settingJournalError&&settingApproval==null&&
        actionAttempt==null&&profileAttempt==null&&token!=null&&!connecting
    val canOpen=canChange&&pendingReview==null&&pendingProfile==null&&pendingSettlement==null&&
        pendingVoucher==null&&pendingCommission==null&&pendingRule==null&&pendingPayout==null&&pendingHandoff==null&&importTarget==null
    val activity=when{
        connecting->CherryActivity.Connecting
        busy->stage
        prompt.isNotBlank()&&stage!=CherryActivity.Failed&&stage!=CherryActivity.Stopped->CherryActivity.Typing
        else->stage
    }
    fun closeMenu(){scope.launch{drawer.close()}}
    CherryStage(reduced||drawer.isOpen,canBack=!confirming,back={holdDraft();stop();onBack()}){avatar,leave->
    ModalNavigationDrawer(
        drawerState=drawer,gesturesEnabled=drawer.isOpen,
        drawerContent={CherryMenu(canChange&&!archiveError,canOpen,
            onNew={closeMenu();newChatDialog=true},onHistory={closeMenu();historyDialog=true},
            onSettings={closeMenu();usageFirst=false;settings=true},
            onUsage={closeMenu();usageFirst=true;settings=true},
            onImport={holdDraft();closeMenu();onImport(null)},importEnabled=loaded&&!busy&&!archiveWorking&&!confirming&&!connecting&&
                pendingReview==null&&pendingProfile==null&&pendingHandoff==null&&importTarget==null&&actionAttempt==null&&profileAttempt==null&&
                pendingVoucher==null&&pendingSettlement==null&&pendingCommission==null&&pendingPayout==null&&pendingRule==null&&settingApproval==null&&!settingJournalError,
            onOpen={destination->if(canOpen){closeMenu();pendingHandoff=destination}})}
    ){
    Scaffold(
        modifier=Modifier.cherryViewport(geometry),
        contentWindowInsets=WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        topBar={CherryHeader(focus,reduced,activity,!confirming,avatar,
            menu={scope.launch{drawer.open()}},toggle={toggleFocus()},back=leave)},
        containerColor=MaterialTheme.colorScheme.background
    ){ padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).wrapContentWidth(Alignment.CenterHorizontally).widthIn(max=720.dp).fillMaxWidth().padding(horizontal=16.dp)) {
            if(!loaded){CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally));return@Column}
            if(journalError)Text("အတည်ပြုချက်မှတ်တမ်း မဖတ်နိုင်သေးပါ။ သိမ်းဆည်းခွင့်ကို ယာယီပိတ်ထားပါသည်။",color=MaterialTheme.colorScheme.error)
            if(settingJournalError)Column{
                Text("ပြောင်းလဲမှု မှတ်တမ်း မစစ်နိုင်သေးပါ။ အတည်ပြုမှုကို ယာယီပိတ်ထားပါသည်။",color=MaterialTheme.colorScheme.error)
                TextButton({checkSettingReceipt()},enabled=!confirming){Text("မှတ်တမ်း ပြန်စစ်မည်")}
            }
            settingApproval?.let{approval->
                val label=when(approval.kind){"commission"->"ကော်မရှင်";"payout"->"လျော်ကြေးနှုန်း";else->"သတ်မှတ်ချက်"}
                Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.fillMaxWidth().padding(vertical=6.dp)){
                    Column(Modifier.padding(12.dp)){
                        if(settingReceiptId!=null&&!settingJournalError){
                            Text("$label ပြောင်းလဲမှု မှတ်တမ်း #$settingReceiptId အတည်ပြုပြီးပါပြီ။")
                            Text("ယခင်လုပ်ဆောင်ချက်၏ မှတ်တမ်းဖြစ်သည်။ လက်ရှိနှုန်းအတည်ပြုချက် မဟုတ်ပါ။",style=MaterialTheme.typography.bodySmall)
                            TextButton({acknowledgeSettingReceipt()},enabled=!confirming){Text("ပြီးပါပြီ")}
                        }else{
                            Text("$label ပြောင်းလဲမှု ရလဒ် မအတည်ပြုနိုင်သေးပါ။ ထပ်မလုပ်ပါ။")
                            TextButton({checkSettingReceipt()},enabled=!confirming){Text("ရလဒ်သာ ပြန်စစ်မည်")}
                            TextButton({settingAcknowledgeDialog=true},enabled=!confirming&&!settingJournalError){Text("မူရင်းစာရင်းတွင် စစ်ပြီးပြီ")}
                        }
                    }
                }
            }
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
                            Text("ယခင်အတည်ပြုထားသော လုပ်ဆောင်ချက်၏ ပြီးစီးမှုမှတ်တမ်းကိုသာ ပြန်စစ်မည်။ ထပ်မလုပ်ပါ။")
                            if(reviewError.isNotBlank())Text(reviewError)
                            TextButton({reviewOpen=true},enabled=!confirming){Text("ရလဒ်သာ ပြန်စစ်မည်")}
                            if(entryMissing)TextButton({missingReceiptDialog="entry"},enabled=!confirming){Text("မူရင်းစာရင်းတွင် စစ်ပြီးပြီ")}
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
                            if (attempt.review.kind == "customer" && attempt.review.operation == "create" &&
                                !settingJournalError && settingApproval == null && actionAttempt == null &&
                                pendingReview == null && reviewError.isBlank()) {
                                TextButton({ continuationError = ""; continuingCustomer = true },
                                    enabled = !confirming && !journalError) { Text("စာရင်းဆက်သွင်းမည်") }
                            }
                            TextButton({acknowledgeProfile()},enabled=!confirming&&!journalError){Text("ပြီးပါပြီ")}
                        }else{
                            Text("ယခင် ဒိုင်၊ ထိုးသားလုပ်ဆောင်ချက်၏ ပြီးစီးမှုမှတ်တမ်းကိုသာ ပြန်စစ်မည်။ ထပ်မလုပ်ပါ။")
                            if(reviewError.isNotBlank())Text(reviewError)
                            TextButton({profileReviewOpen=true},enabled=!confirming&&!journalError){Text("ရလဒ်သာ ပြန်စစ်မည်")}
                            if(profileMissing)TextButton({missingReceiptDialog="profile"},enabled=!confirming&&!journalError){Text("မူရင်းစာရင်းတွင် စစ်ပြီးပြီ")}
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

            }else{
                Box(Modifier.weight(1f).fillMaxWidth()){
                LazyColumn(Modifier.fillMaxSize(),state=list,verticalArrangement=Arrangement.spacedBy(20.dp),
                    contentPadding=PaddingValues(top=12.dp,bottom=18.dp)) {
                    if(history.isEmpty()&&runningQuestion.isBlank())item{
                        if(prompt.isBlank()&&canOpen&&!archiveError)CherryWelcome(welcome){prompt=it}
                        else Text(welcome,style=MaterialTheme.typography.titleMedium)
                    }
                    items(history){Bubble(it)}
                    if(runningQuestion.isNotBlank())item{Bubble(CherryMessage("user",runningQuestion))}
                    if(answer.isNotBlank())item{Bubble(CherryMessage("assistant",answer),streaming=busy)}
                    if(!busy)items(reportCards){CherryInlineReport(it)}
                    if(!busy&&digitSheets.isNotEmpty())item{ReviewedDigitButtons(digitSheets)}
                }
                CherryTail(list,archiveState?.active?.id,runningQuestion.isNotBlank())
                }
                if(archiveError){
                    Text("စကားဝိုင်း သိမ်းဆည်းမှု အဆင်မပြေပါ။ အဟောင်းတွေကို မဖျက်ထားပါ။",color=MaterialTheme.colorScheme.error)
                    if(answer.isNotBlank())TextButton({clipboard.setText(AnnotatedString(answer))}){Text("အဖြေကို ကူးယူမည်")}
                }
                val state=archiveState
                if(state!=null&&!archiveError){
                    val a=CherryContextBudget.assess(history,cherryQuestion(prompt.ifBlank{"?"},pageContext?.takeIf{includePage}),state.enabledNotes,state.budget)
                    if(a.warning||a.transportLimit)Row(verticalAlignment=Alignment.CenterVertically){
                        Text(if(a.blocked)"စကားဝိုင်းအသစ် စဖို့ လိုပါပြီ။" else "စကားဝိုင်းအရှည် သတ်မှတ်ချက် နီးလာပါပြီ။",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                        TextButton({newChatDialog=true},enabled=!busy&&!archiveWorking&&!confirming&&!settingJournalError&&settingApproval==null&&actionAttempt==null&&profileAttempt==null){Text("အသစ်")}
                    }
                }
                for(receipt in listOfNotNull(agentSettlementReceipt,customerSettlementReceipt)){
                    if(receipt.state in setOf("uncertain","rebate_pending"))Column(Modifier.fillMaxWidth()){
                        Text(receipt.message(),style=MaterialTheme.typography.bodySmall)
                        TextButton({scope.launch {
                            val ok=withContext(Dispatchers.IO){
                                if(receipt.kind=="agent")agentSettlementJournal.acknowledgeUncertain(true)
                                else customerSettlementJournal.acknowledgeUncertain(!runCatching{voucherVm.pendingCustomerRebateExports()}.getOrDefault(true))
                            }
                            if(ok){if(receipt.kind=="agent")agentSettlementReceipt=null else customerSettlementReceipt=null}
                            else status="မူရင်း ထိုးသားစာရင်းရှင်းတမ်းတွင် ယခင်ကော်မရှင်မှတ်တမ်းကို ပြန်စစ်ရန် လိုပါသည်။"
                        }}){Text("Gallery နှင့် စာရင်းကို စစ်ပြီးပါပြီ")}
                    }else if(receipt.state=="saved")Text(receipt.message(),style=MaterialTheme.typography.bodySmall)
                }
                if(!busy&&!archiveWorking&&!confirming&&localPages.isNotEmpty()){
                    localPages.forEach{page->
                        TextButton({openLocalPage=page;localPageError=false}){
                            Text("ဖုန်းထဲတွင် ဆက်ကြည့်မည် · ${page.shown}/${page.total}\n${page.description.lineSequence().first()}")
                        }
                        if(page.ticket!=null){
                            val allowed=!archiveError&&!settingJournalError&&settingApproval==null&&actionAttempt==null&&profileAttempt==null
                            TextButton({start(page)},enabled=allowed){
                                Text("AI ဖြင့် နောက်စာမျက်နှာဖတ်မည် · ${page.shown+1} / ${page.total}")
                            }
                            if(prompt.isNotBlank())TextButton({start(page,sendDraft=true)},enabled=allowed){
                                Text("ရေးထားတဲ့ မေးခွန်းပါ ပို့ပြီး နောက်စာမျက်နှာ ဖတ်မယ်")
                            }
                        }
                    }
                }
                importTarget?.takeIf{!busy&&!archiveWorking&&!confirming&&canChange}?.let { target ->
                    Text(target.label)
                    Row {
                        TextButton({if(importTarget==target){holdDraft();importTarget=null;onImport(target)}}){Text("Smart Import ဖွင့်မည်")}
                        TextButton({importTarget=null}){Text("ပယ်မည်")}
                    }
                }
                pendingHandoff?.takeIf{!busy&&!archiveWorking&&!confirming&&!settingJournalError&&settingApproval==null&&actionAttempt==null&&profileAttempt==null}?.let { destination ->
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(destination.label+" · ဖွင့်ရန် အသင့်ရှိပါသည်။",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                        TextButton({if(pendingHandoff==destination){holdDraft();pendingHandoff=null;onHandoff(destination)}}){Text("ဖွင့်မည်")}
                        TextButton({pendingHandoff=null}){Text("ပယ်မည်")}
                    }
                }
                if(pendingSettlement!=null&&!busy&&actionAttempt==null&&profileAttempt==null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("စာရင်းရှင်းတမ်း အကြိုကြည့်နိုင်ပါပြီ။ JPEG မသိမ်းရသေးပါ။",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                    val receipt=if(pendingSettlement is CherrySettlementReview.Agent)agentSettlementReceipt else customerSettlementReceipt
                    TextButton({settlementOpen=true},enabled=receipt?.state !in setOf("uncertain","rebate_pending")){Text("ကြည့်မည်")}
                    TextButton({pendingSettlement=null;settlementOpen=false;status="JPEG အကြိုပြင်ဆင်မှု ပယ်ဖျက်ပြီးပါပြီ။ မသိမ်းပါ။"}){Text("ပယ်မည်")}
                }
                if(voucherReceipt?.state=="uncertain")Column(Modifier.fillMaxWidth()){
                    Text(checkNotNull(voucherReceipt).message(),style=MaterialTheme.typography.bodySmall)
                    TextButton({scope.launch {
                        if(withContext(Dispatchers.IO){voucherJournal.acknowledgeUncertain()})voucherReceipt=null
                    }}){Text("Gallery ကို စစ်ပြီးပါပြီ")}
                }else if(voucherReceipt?.state=="saved"){
                    Text(checkNotNull(voucherReceipt).message(),style=MaterialTheme.typography.bodySmall)
                }
                if(pendingVoucher!=null&&!busy&&actionAttempt==null&&profileAttempt==null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("ဘောင်ချာ အကြိုကြည့်နိုင်ပါပြီ။ JPEG မသိမ်းရသေးပါ။",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                    TextButton({voucherOpen=true},enabled=voucherReceipt?.state!="uncertain"){Text("ကြည့်မည်")}
                    TextButton({pendingVoucher=null;voucherOpen=false;status="JPEG အကြိုပြင်ဆင်မှု ပယ်ဖျက်ပြီးပါပြီ။ မသိမ်းပါ။"}){Text("ပယ်မည်")}
                }
                if(pendingReview!=null&&!busy&&actionAttempt==null&&profileAttempt==null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(if(pendingReview?.mutation==null)"စာရင်းအကြိုစစ်ဆေးပြီးပါပြီ။ မသိမ်းရသေးပါ။" else "စာရင်းအကြိုစစ်ဆေးပြီးပါပြီ။ မပြောင်းလဲရသေးပါ။",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                    TextButton({reviewOpen=true}){Text("ကြည့်ရန်")}
                    TextButton({pendingReview=null;reviewOpen=false;status="စာရင်း အကြိုပြင်ဆင်မှု ပယ်ဖျက်ပြီးပါပြီ။ မသိမ်းပါ။"}){Text("ပယ်မည်")}
                }
                if(pendingProfile!=null&&!busy&&actionAttempt==null&&profileAttempt==null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("ဒိုင်၊ ထိုးသားစာရင်း အကြိုစစ်ဆေးပြီးပါပြီ။ မသိမ်းရသေးပါ။",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                    TextButton({profileReviewOpen=true}){Text("ကြည့်ရန်")}
                    TextButton({pendingProfile=null;profileReviewOpen=false;status="ဒိုင်၊ ထိုးသား အကြိုပြင်ဆင်မှု ပယ်ဖျက်ပြီးပါပြီ။ မသိမ်းပါ။"}){Text("ပယ်မည်")}
                }
                if(!busy&&(canOpen||includePage))pageContext?.let{page->
                    CherryPageCue(page,includePage,canChange,{includePage=it},{includePage=false;pageContext=null})
                }
                CherryLiveStatus(status,busy&&activity!=CherryActivity.Streaming)
                Row(Modifier.fillMaxWidth().padding(bottom=10.dp).onGloballyPositioned {
                    geometry.positioned((it.positionInWindow().y+it.size.height).toInt())
                },verticalAlignment=Alignment.CenterVertically){
                    CherryComposerField(prompt,!busy&&!archiveError&&!archiveWorking&&!confirming&&!settingJournalError&&settingApproval==null&&actionAttempt==null&&profileAttempt==null){prompt=it;stage=CherryActivity.Idle}
                    Spacer(Modifier.width(8.dp))
                    CherrySend(busy,enabled=busy||(!archiveError&&!archiveWorking&&!confirming&&!settingJournalError&&settingApproval==null&&actionAttempt==null&&profileAttempt==null&&prompt.isNotBlank())){if(busy)stop() else start()}
                }
            }
        }
    }
    }
    }
    missingReceiptDialog?.let{kind->AlertDialog(onDismissRequest={missingReceiptDialog=null},
        title={Text("မသေချာသော မှတ်တမ်း ပိတ်ရန်")},
        text={Text("ပြီးစီးမှုမှတ်တမ်း မတွေ့ပါ။ မူရင်းစာရင်းကို ကိုယ်တိုင်စစ်ပြီးမှ ပိတ်ပါ။ ပိတ်ခြင်းသည် အောင်မြင်ကြောင်း အတည်ပြုခြင်း မဟုတ်ပါ။ ထပ်မလုပ်ပါ။")},
        confirmButton={TextButton({missingReceiptDialog=null;dismissMissingReceipt(kind)}){Text("စစ်ပြီး ပိတ်မည်")}},
        dismissButton={TextButton({missingReceiptDialog=null}){Text("မပိတ်သေးပါ")}})}
    if(settingAcknowledgeDialog)AlertDialog(onDismissRequest={settingAcknowledgeDialog=false},
        title={Text("မသေချာသော မှတ်တမ်း ပိတ်ရန်")},
        text={Text("မူရင်းစာရင်းကို ကိုယ်တိုင်စစ်ပြီးမှ ပိတ်ပါ။ ပိတ်ခြင်းသည် ပြောင်းလဲမှုအောင်မြင်ကြောင်း မဆိုလိုပါ။ ယခင်လုပ်ဆောင်ချက်ကို ပြန်မလုပ်ပါ။")},
        confirmButton={TextButton({settingAcknowledgeDialog=false;acknowledgeSettingReceipt()}){Text("စစ်ပြီး ပိတ်မည်")}},
        dismissButton={TextButton({settingAcknowledgeDialog=false}){Text("မပိတ်သေးပါ")}})
    pendingRule?.takeIf{!busy}?.let { review ->
        val a=org.json.JSONObject(review.action);val op=a.getString("operation")
        val all=op in setOf("SET_ALL_LIMIT","CLEAR_ALL_LIMIT")
        val closed=op in setOf("CLOSE_DIGITS","OPEN_DIGITS")
        fun limit(v:Long?)=v?.let{"$it ကျပ်"}?:"မသတ်မှတ်"
        fun closure(v:Boolean)=if(v)"ပိတ်" else "ဖွင့်"
        val label=when(op){
            "SET_ALL_LIMIT"->"ပုံမှန် Limit သတ်မှတ်ရန်"
            "CLEAR_ALL_LIMIT"->"ပုံမှန် Limit ဖယ်ရှားရန်"
            "SET_SPECIAL_LIMIT"->"ဂဏန်းသီးသန့် Limit သတ်မှတ်ရန်"
            "CLEAR_SPECIAL_LIMIT"->"ဂဏန်းသီးသန့် Limit ဖယ်ရှားရန်"
            "CLOSE_DIGITS"->"ဂဏန်းပိတ်ရန်"
            else->"ပိတ်ဂဏန်း ဖွင့်ရန်"
        }
        AlertDialog(onDismissRequest={if(!confirming){pendingRule=null;status="အတည်မပြုဘဲ ပယ်ဖျက်လိုက်ပါပြီ။ မပြောင်းခဲ့ပါ။"}},title={Text(label)},
            text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("ဒိုင်: ${review.agentName} (#${a.getString("agentId")})")
                review.customerName?.let{Text("ထိုးသား: $it (#${a.getString("customerId")})")}
                Text(a.getString("date")+" · "+a.getString("session"))
                if(all){
                    Text("ပုံမှန် Limit: "+limit(review.old.all)+" → "+limit(review.proposed.all))
                    Text("ရှိပြီးသား သီးသန့် Limit များ မပြောင်းပါ: "+(if(review.old.special.isEmpty())"မရှိ" else review.old.special.entries.joinToString(", "){"${it.key}: ${it.value}"}))
                    Text("သက်ရောက်မည့်ဂဏန်း ${review.rows.size} လုံး")
                }
                review.parent?.let{parent->
                    Text("ဒိုင် Limit နှင့် ပိတ်ဂဏန်းများ ဆက်လက်သက်ရောက်သည်။ ပုံမှန်: "+limit(parent.all))
                    if(parent.special.isNotEmpty())Text("ဒိုင်သီးသန့်: "+parent.special.entries.joinToString(", "){"${it.key}: ${it.value}"})
                }
                for(row in review.rows.filter{!all||it.stake>0}){
                    if(closed)Text("${row.digit}: "+closure(row.wasClosed)+" → "+closure(row.isClosed)+" · ရှိပြီးသား ${row.stake} ကျပ်")
                    else {
                        if(!all)Text("${row.digit} သီးသန့်: "+limit(review.old.special[row.digit])+" → "+limit(review.proposed.special[row.digit]))
                        Text("${row.digit}: "+limit(row.before)+" → "+limit(row.after)+" · ရှိပြီးသား ${row.stake} ကျပ်")
                    }
                }
                if(review.rows.any{it.after!=null&&it.stake>it.after})Text("ရှိပြီးသား ထိုးကြေးက Limit ထက်များနေသော ဂဏန်း ရှိသည်။")
                if(review.rows.any{it.isClosed&&it.stake>0})Text("ပိတ်ထားမည့် ဂဏန်းတွင် ရှိပြီးသားစာရင်း ရှိသည်။")
                Text("သတ်မှတ်ချက်ကိုသာ ပြောင်းမည်။ သွင်းပြီးသားစာရင်းများ မပြင်၊ မဖျက်ပါ။")
            }},
            confirmButton={Button({
                if(pendingRule==review)confirmSetting(CherrySettingApproval.rule(review),
                    write={nativeRead.confirmSessionRuleReview(review)},discard={pendingRule=null})
            },enabled=!confirming){Text("အတည်ပြုမည်")}},
            dismissButton={TextButton({pendingRule=null;status="အတည်မပြုဘဲ ပယ်ဖျက်လိုက်ပါပြီ။ မပြောင်းခဲ့ပါ။"},enabled=!confirming){Text("ပယ်မည်")}})
    }
    pendingPayout?.takeIf{!busy}?.let { review ->
        val a=org.json.JSONObject(review.action);val only=a.getString("mode")=="DRAW"
        AlertDialog(onDismissRequest={if(!confirming){pendingPayout=null;status="အတည်မပြုဘဲ ပယ်ဖျက်လိုက်ပါပြီ။ မပြောင်းခဲ့ပါ။"}},
            title={Text(if(only)"ဒီပွဲ လျော်ကြေးနှုန်း ပြောင်းရန်" else "ပုံမှန် လျော်ကြေးနှုန်း ပြောင်းရန်")},
            text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("ဒိုင်: ${review.agentName} (#${a.getString("agentId")})")
                Text(a.getString("date")+" · "+a.getString("session"))
                Text("ထိရောက်နှုန်း: ${review.oldRate} → ${a.getString("rate")}")
                Text("ပုံမှန်နှုန်း: ${review.profileRate} → "+(if(only)review.profileRate.toString() else a.getString("rate")))
                Text("စစ်ဆေးထားသောစာရင်း ${review.entries.size} စောင် · ထိုးကြေး ${review.stake} ကျပ်")
                Text("နှုန်းပြောင်းမည့်စာရင်း ${review.entries.count{it.oldRate!=it.newRate}} စောင်")
                if(only)Text("နောက်ပွဲနှုန်း ${review.followingRate} မပြောင်းပါ။") else Text("နောက်သတ်မှတ်နှုန်း: "+(review.nextChange?:"မရှိသေးပါ"))
                Text(if(only)"ဒီပွဲအတွက်သာ ပြောင်းမည်။" else "ဤပွဲမှစ၍ ပြောင်းမည်။ နောက်သတ်မှတ်ထားသော နှုန်းများနှင့် အတိတ်ပွဲများ မပြောင်းပါ။")
                Text("ကော်မရှင်နှင့် ငွေပေးချေမှု မပြောင်းပါ။")
            }},
            confirmButton={Button({
                if(pendingPayout==review)confirmSetting(CherrySettingApproval.payout(review),
                    write={nativeRead.confirmPayoutReview(review)},discard={pendingPayout=null})
            },enabled=!confirming){Text("အတည်ပြုမည်")}},
            dismissButton={TextButton({pendingPayout=null;status="အတည်မပြုဘဲ ပယ်ဖျက်လိုက်ပါပြီ။ မပြောင်းခဲ့ပါ။"},enabled=!confirming){Text("ပယ်မည်")}})
    }
    pendingCommission?.takeIf{!busy}?.let { review ->
        val a=org.json.JSONObject(review.action)
        fun percent(bp:Int)=java.math.BigDecimal.valueOf(bp.toLong(),2).stripTrailingZeros().toPlainString()+"%"
        AlertDialog(onDismissRequest={if(!confirming){pendingCommission=null;status="အတည်မပြုဘဲ ပယ်ဖျက်လိုက်ပါပြီ။ မပြောင်းခဲ့ပါ။"}},
            title={Text(if(CherryCommissionChange.forward(a))"ပုံမှန်ကော်မရှင်နှုန်း ပြောင်းရန်" else "ဒီပွဲ၏ ကော်မရှင်ပြောင်းရန်")},
            text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("ဒိုင်: ${review.agentName} (#${a.getString("agentId")})")
                Text(if(CherryCommissionChange.bulk(a))review.customerName else "ထိုးသား: ${review.customerName} (#${a.getString("customerId")})")
                Text(a.getString("date")+" · "+a.getString("session"))
                if(CherryCommissionChange.bulk(a)){
                    Text("အောက်ပါ ထိုးသားအားလုံး · နှုန်းအသစ် "+percent(a.getInt("rateBasisPoints")))
                    for(member in review.members){
                        val memberAction=org.json.JSONObject(member.action)
                        Text("${member.customerName} (#${memberAction.getString("customerId")}) · "+percent(member.oldRate)+" → "+percent(a.getInt("rateBasisPoints"))+
                            " · ${member.oldCommission} → ${member.newCommission} ကျပ် · ${member.entries} စောင်")
                        if(CherryCommissionChange.forward(a))Text("ပုံမှန်နှုန်း: "+percent(checkNotNull(member.profileRate))+" · နောက်သတ်မှတ်နှုန်း: "+(member.nextChange?:"မရှိသေးပါ"))
                    }
                }else Text("လက်ရှိထိရောက်နှုန်း: "+percent(review.oldRate)+" → "+percent(a.getInt("rateBasisPoints")))
                Text("စစ်ဆေးထားသောစာရင်း ${review.entries} စောင် · ထိုးကြေး ${review.stake} ကျပ်")
                if(CherryCommissionChange.forward(a)){
                    if(!CherryCommissionChange.bulk(a))Text("ပုံမှန်နှုန်း: "+percent(checkNotNull(review.profileRate))+" → "+percent(a.getInt("rateBasisPoints")))
                    Text("ပြန်တွက်မည့်စာရင်း ${review.changedEntries} စောင်")
                    if(!CherryCommissionChange.bulk(a))Text("နောက်ထပ် သတ်မှတ်နှုန်း: "+(review.nextChange?:"မရှိသေးပါ"))
                }
                Text("မှတ်တမ်းပါ ကော်မရှင် ${review.oldCommission} → ${review.newCommission} ကျပ်")
                Text(if(CherryCommissionChange.forward(a))"ဤပွဲမှစ၍ နှုန်းအသစ်သုံးမည်။ စတင်ပွဲ၏ သီးသန့်နှုန်းပါ ပြောင်းမည်။ နောက်ပိုင်း သတ်မှတ်နှုန်းများနှင့် အခြားပွဲသီးသန့်နှုန်းများကို မဖျက်ပါ။ အတိတ်ပွဲ မပြောင်းပါ။" else "ဤပွဲအတွက်သာ ပြန်တွက်မည်။ တခြားပွဲနှင့် ပုံမှန်နှုန်း မပြောင်းပါ။")
                if(CherryCommissionChange.bulk(a))Text("ထိုးသားအားလုံးကို တစ်ကြိမ်တည်း ပြောင်းမည်။ တစ်ယောက်ယောက်၏ အချက်အလက် ကွဲလွဲပါက အားလုံး မပြောင်းပါ။")
            }},
            confirmButton={Button({
                if(pendingCommission==review)confirmSetting(CherrySettingApproval.commission(review),
                    write={nativeRead.confirmCommissionReview(review)},discard={pendingCommission=null})
            },enabled=!confirming){Text("အတည်ပြုမည်")}},
            dismissButton={TextButton({pendingCommission=null;status="အတည်မပြုဘဲ ပယ်ဖျက်လိုက်ပါပြီ။ မပြောင်းခဲ့ပါ။"},enabled=!confirming){Text("ပယ်မည်")}})
    }
    openLocalPage?.let{page->
        AlertDialog(onDismissRequest={if(!localPageBusy)openLocalPage=null},
            title={Text("ဖုန်းထဲမှ စာရင်း · ${page.offset+1}–${page.shown}/${page.total}")},
            text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(page.description)
                Text("AI ဆီ ထပ်မပို့ပါ။ ဖုန်းထဲမှ ဖတ်ရန်သာ ဖြစ်ပါသည်။")
                val rows=page.rows
                for(i in 0 until rows.length()){
                    Text(cherryLocalRowText(rows.getJSONObject(i)),style=MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                }
                if(localPageError)Text("စာရင်းပြောင်းသွားခြင်း သို့မဟုတ် ဖတ်၍မရခြင်း ဖြစ်နိုင်သည်။ အသစ်ပြန်မေးပါ။",color=MaterialTheme.colorScheme.error)
            }},
            confirmButton={TextButton({
                localPageBusy=true
                scope.launch {
                    try{
                        val next=page.advance(nativeRead)
                        if(openLocalPage===page){
                            if(next==null)localPageError=true else openLocalPage=next
                        }
                    }catch(e:CancellationException){throw e}
                    catch(_:Exception){if(openLocalPage===page)localPageError=true}
                    finally{localPageBusy=false}
                }
            },enabled=page.next!=null&&!localPageBusy&&!localPageError){Text(if(localPageBusy)"ဖတ်နေသည်…" else "နောက်စာမျက်နှာ")}},
            dismissButton={TextButton({openLocalPage=null},enabled=!localPageBusy){Text("ပိတ်မည်")}})
    }
    handoffReview?.let { (description,decision) ->
        AlertDialog(onDismissRequest={decision.complete(false)},
            title={Text(if(isPageHandoff)"စာမျက်နှာဖွင့်ရန်" else "Smart Import",style=MaterialTheme.typography.titleLarge)},
            text={Text(description+if(isPageHandoff)"\nဖွင့်ရန် ခလုတ် ပြင်ဆင်မလား။" else "\nရွေးထားတဲ့ စာရင်းကို စစ်ပြီး Smart Import အတွက် ပြင်ဆင်မလား။")},
            confirmButton={Button({decision.complete(true)},enabled=!decision.isCompleted){Text("ပြင်ဆင်မည်")}},
            dismissButton={TextButton({decision.complete(false)}){Text("ပယ်မည်")}})
    }
    profileAttempt?.takeIf { continuingCustomer }?.let { attempt ->
        CherryCustomerEntry(attempt, confirming, continuationError, { continuingCustomer = false }) { day, session, raw ->
            if (!confirming && !journalError && !settingJournalError && settingApproval == null &&
                actionAttempt == null && pendingReview == null && profileAttempt == attempt) {
                confirming = true
                continuationError = ""
                scope.launch {
                    if (!CherryEntryProfileExecution.enter()) {
                        confirming = false
                        continuationError = "ခဏနေမှ ထပ်စစ်ပေးပါ။"
                        return@launch
                    }
                    try {
                        val preview = nativeRead.previewForCreatedCustomer(attempt, day, session, raw)
                        if (preview.review == null) {
                            continuationError = if (preview.response.optString("state") == "blocked")
                                "ပိတ်ထားတဲ့ဂဏန်း သို့မဟုတ် ကန့်သတ်ချက်ကို စစ်ပေးပါ။"
                            else preview.response.optString("issue", "စာရင်းစာသား ပြန်စစ်ပေးပါ။")
                        } else {
                            withContext(Dispatchers.IO) {
                                check(profileJournal.load() == attempt && journal.load() == null)
                                profileJournal.clear(attempt.review)
                            }
                            profileAttempt = null
                            continuingCustomer = false
                            pendingReview = preview.review
                            reviewError = ""
                            reviewOpen = true
                            profileDiagnostic("Verified customer receipt and prepared local entry preview only")
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        continuationError = "စာရင်း မသွင်းရသေးပါ။ ဒိုင်၊ ထိုးသားနဲ့ စာရင်းအချက်အလက်တွေ ပြန်စစ်ပေးပါ။"
                    } finally {
                        CherryEntryProfileExecution.leave()
                        confirming = false
                    }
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
        title={Text(when {
            displayedProfile.operation!="create"->"နာမည်ပြင်ရန်"
            displayedProfile.kind=="agent"->"ဒိုင်အသစ်"
            else->"ထိုးသားအသစ်"
        },style=MaterialTheme.typography.titleLarge)},
        text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(displayedProfile.operation!="create")Text(if(displayedProfile.kind=="agent")"ဒိုင်" else "ထိုးသား")
            displayedProfile.parentName?.let{Text("ဒိုင် — "+it)}
            displayedProfile.targetId?.let{Text("စာရင်း #"+it)}
            displayedProfile.previousName?.let{Text("နာမည်ဟောင်း — "+it)}
            Column(Modifier.fillMaxWidth().cherryGlass(16).padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(displayedProfile.name,style=MaterialTheme.typography.titleMedium)
            HorizontalDivider()
            displayedProfile.rate?.let{Text("ပေါက်ကြေးနှုန်း — "+it)}
            displayedProfile.commissionBasisPoints?.let{Text("ကော်မရှင် — "+java.math.BigDecimal.valueOf(it.toLong(),2).stripTrailingZeros().toPlainString()+"%")}
            }
            Text(if(profileAttempt!=null)"ယခင် အတည်ပြုမှုမှတ်တမ်းကိုသာ ဖတ်စစ်မည်။ ထပ်မလုပ်ပါ။" else "အချက်အလက်မှန်ကန်မှ အတည်ပြုပေးပါ။")
            if(reviewError.isNotBlank())Text(reviewError,color=MaterialTheme.colorScheme.error)
        }},
        confirmButton={Button({confirmProfile(displayedProfile)},enabled=!confirming){
            Text(if(confirming)"စစ်ဆေးနေပါတယ်…" else if(profileAttempt!=null)"ရလဒ်သာ ပြန်စစ်မည်" else "အတည်ပြု သိမ်းမည်")
        }},
        dismissButton={TextButton({profileReviewOpen=false},enabled=!confirming){Text("ပိတ်မည်")}})
    if(settings)CherrySettings(usage,usageFirst,close={settings=false},
        model={
            Text("အလိုအလျောက် ရွေးထားရင် Cherry က အလုပ်အလိုက် ရွေးပေးပါတယ်။ ရွေးထားတဲ့ AI မရချိန်မှာ အခြား AI ကို ပြောင်းသုံးနိုင်ပါတယ်။",style=MaterialTheme.typography.bodySmall)
            CherryModelOptions(preference,canChange){preference=it}
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(deep,{deep=it},enabled=canChange);Text("အသေးစိတ် စဉ်းစားမယ်")}
        },appearance={
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("အဖြေအပြည့်ဖတ်ရန် (Focus)",Modifier.weight(1f))
                Switch(focus,{toggleFocus()})
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("လှုပ်ရှားမှု လျှော့မည်",Modifier.weight(1f))
                Switch(reduced,{reduced=it;appearance.edit().putBoolean("reduced",it).apply()})
            }
        },conversations={
            if(canChange){
                TextButton({settings=false;newChatDialog=true},enabled=!archiveError){Text("စကားဝိုင်းအသစ်")}
                TextButton({settings=false;historyDialog=true},enabled=!archiveError){Text("စကားဝိုင်းမှတ်တမ်း")}
                TextButton({settings=false;checkpointsOpen=true},enabled=!archiveError&&archiveState!=null){
                    Text("လုပ်လက်စနဲ့ ဆုံးဖြတ်ချက်များ")
                }
                TextButton({settings=false;memoryDialog=true},enabled=!archiveError){Text("AI မှတ်ဉာဏ် / စကားဝိုင်း Limit")}
            }else Text(if(token==null)"Cherry ကို အရင်ချိတ်ဆက်ပါ။" else "လက်ရှိအလုပ် ပြီးမှ ပြင်နိုင်ပါမယ်။")
        },diagnostics={
            CherryLocalSettings(enabled=!busy&&!connecting)
            TextButton({settings=false;receiptIndex=0;diagnostics=true},enabled=!busy&&!connecting&&attempts.size>0){Text("AI စမ်းသပ်ချက်များ (Diagnostics) · ${attempts.size}")}
        },family={
            CherryFamilyPanel()
            CherryBackupPanel(archive,archiveState,canOpen&&!archiveError&&!savingDates&&!journalError){next->
                archiveState=next
            }
            CherryDatesPanel(dates,savingDates,datesError){next->
                val expected=dates
                if(expected!=null&&!savingDates){
                    datesError=false
                    savingDates=true
                    scope.launch{
                        try{
                            withContext(Dispatchers.IO){datesStore.replace(expected,next)}
                            dates=next
                        }catch(e:CancellationException){throw e}
                        catch(_:Exception){datesError=true}
                        finally{savingDates=false}
                    }
                }
            }
        },version=diagnosticBuild,canDisconnect=canChange&&!savingDates,disconnect={
            if(canChange)scope.launch{
                    try{withContext(Dispatchers.IO){access.clear()};includePage=false;pageContext=null;token=null;usage=CherryUsageView();runningQuestion="";answer="";prompt="";status="";attempts.clear();pendingRule=null;pendingPayout=null;pendingCommission=null;pendingHandoff=null;importTarget=null;digitSheets=emptyList();reportCards=emptyList();localPages=emptyList();openLocalPage=null;pendingReview=null;reviewOpen=false;pendingProfile=null;profileReviewOpen=false;pendingVoucher=null;voucherOpen=false;pendingSettlement=null;settlementOpen=false}
                    catch(_:Exception){status="ချိတ်ဆက်မှု ရှင်း၍မရပါ။"}
                    settings=false
            }
        })
    if(newChatDialog)AlertDialog(onDismissRequest={newChatDialog=false},
        title={Text("စကားဝိုင်း အပိုင်းသစ် စမလား?")},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("အဟောင်းကို မဖျက်ဘဲ မှတ်တမ်းထဲ သိမ်းထားမယ်။ မပို့ရသေးတဲ့ မေးခွန်းကို ဆက်ရေးနိုင်ပါတယ်။")
            Text("ဆက်စကားဝိုင်းရွေးရင် နောက်ဆုံး မေးဖြေ ၃ စုံအထိ မူရင်းအတိုင်း ထည့်မယ်။ Limit မဆံ့ရင် ထို့ထက်နည်းနိုင်တယ်။ အဟောင်းကို လိုအပ်မှ ပြန်ရှာနိုင်ပြီး အားလုံးမှတ်မိမယ်လို့ မဆိုလိုပါ။")
            TextButton({
                val active=archiveState?.active?.id
                if(active!=null){
                    val question=prompt.trim()
                    newChatDialog=false
                    changeArchive({archive.continueChat(active,question)}){
                        runningQuestion="";answer=""
                        val carried=(archiveState?.active?.messages?.size?:0)/2
                        status="မူရင်း မေးဖြေ $carried စုံဖြင့် ဆက်စကားဝိုင်း စထားပါတယ်။ မေးခွန်းကို ပို့နိုင်ပါတယ်။"
                    }
                }
            },enabled=!busy&&!archiveWorking&&history.isNotEmpty()&&prompt.trim().toByteArray().size<=8000){Text("နောက်ဆုံးစကားများနှင့် ဆက်မယ်")}
        }},
        confirmButton={TextButton({newChatDialog=false;changeArchive({archive.newChat()}){
            runningQuestion="";answer="";status=""
        }},enabled=!busy&&!archiveWorking){Text("အသစ်စမယ်")}},
        dismissButton={TextButton({newChatDialog=false}){Text("မစသေးပါ")}})
    if(checkpointsOpen) CherryCheckpointDialog(archive,prompt,{checkpointsOpen=false}) { draft ->
        if(prompt.isBlank()&&!busy&&!archiveWorking&&!confirming&&!settingJournalError&&settingApproval==null&&actionAttempt==null&&profileAttempt==null){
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
    if(diagnostics) {
        val selectedReceipt=attempts.at(receiptIndex)+"\n\nPREVIEW UI · screen observations\n"+
            geometry.report()+"\nPrevious Back destination / "+(launch?.lastBack?:"unobserved")
        AlertDialog(onDismissRequest={diagnostics=false},title={Text("AI စမ်းသပ်ချက်")},text={
        Column(Modifier.heightIn(max=500.dp)){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                TextButton({receiptIndex--},enabled=receiptIndex>0){Text("ပိုသစ်")}
                Text("${receiptIndex+1} / ${attempts.size}",style=MaterialTheme.typography.labelLarge)
                TextButton({receiptIndex++},enabled=receiptIndex+1<attempts.size){Text("ပိုဟောင်း")}
            }
            key(receiptIndex){
            Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState())){
            Text("၁ က နောက်ဆုံးအကြိမ်ပါ။ ဒီစာမျက်နှာက ထွက်ရင် မှတ်တမ်းတွေ ပျောက်ပါမယ်။",style=MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            selectedReceipt.split("\n\n").forEachIndexed{index,section->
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
        } }
    },confirmButton={TextButton({clipboard.setText(AnnotatedString(selectedReceipt))}){Text("ကူးယူမည်")}},
        dismissButton={TextButton({diagnostics=false}){Text("ပိတ်မည်")}})
    }
}

@Composable private fun Bubble(message:CherryMessage,streaming:Boolean=false) {
    if(message.role=="user"){
        Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.CenterEnd){
            Box(Modifier.padding(start=28.dp).widthIn(max=400.dp).cherryQuestionSurface()){
                androidx.compose.foundation.text.selection.SelectionContainer{
                    Text(message.content,Modifier.padding(horizontal=16.dp,vertical=12.dp),
                        style=MaterialTheme.typography.bodyLarge.copy(lineHeight=28.sp),
                        color=MaterialTheme.colorScheme.onBackground)
                }
            }
        }
    }else CherryAnswer(message.content,streaming)
}
