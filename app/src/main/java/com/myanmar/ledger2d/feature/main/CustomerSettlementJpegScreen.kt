@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.myanmar.ledger2d.feature.main

import android.Manifest
import com.myanmar.ledger2d.feature.cherryai.CherrySettlementReceipt
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.myanmar.ledger2d.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myanmar.ledger2d.core.database.BetEntryWithLines
import com.myanmar.ledger2d.core.design.LocalLanguage
import com.myanmar.ledger2d.core.domain.StatementPeriod
import com.myanmar.ledger2d.core.domain.StatementPeriods
import com.myanmar.ledger2d.core.domain.StatementRange
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.profile.ProfileKind
import com.myanmar.ledger2d.core.profile.ProfilePhotoStore
import com.myanmar.ledger2d.core.repository.RebateCommitAfterExportException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private enum class SettlementPreset { DRAW, DAY, WEEK, MONTH, CUSTOM }

@Composable
private fun SettlementDatePicker(label: String, text: String, enabled: Boolean = true, onDate: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = text, onValueChange = {}, readOnly = true, enabled = enabled,
        label = { Text(label) }, singleLine = true,
        trailingIcon = { Cherry3DCompactSecondaryButton(enabled = enabled, onClick = { open = true }) { Text("ရွေး") } },
        modifier = Modifier.fillMaxWidth(),
        shape = premiumSelectorShape, colors = premiumSelectorColors(),
    )
    if (open) {
        val initial = runCatching {
            LocalDate.parse(text).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                Cherry3DCompactPrimaryButton(enabled = enabled, onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onDate(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    open = false
                }) { Text("ရွေးမည်") }
            },
            dismissButton = { Cherry3DCompactSecondaryButton(onClick = { open = false }) { Text("မလုပ်ပါ") } },
        ) { DatePicker(state = state) }
    }
}

/** Independent entry point: Customer Dashboard -> full customer money statement JPEG. */
@Composable
fun CustomerSettlementJpegScreen(vm: LedgerViewModel, onBack: () -> Unit) {
    val language = LocalLanguage.current
    val context = LocalContext.current
    val agents by vm.agents.collectAsStateWithLifecycle()
    var agentId by rememberSaveable { mutableLongStateOf(language.defaultAgentId) }
    val customers by vm.customers(agentId).collectAsStateWithLifecycle(initialValue = emptyList())
    var customerId by rememberSaveable { mutableLongStateOf(-1L) }
    var preset by rememberSaveable { mutableStateOf(SettlementPreset.WEEK) }
    var anchor by rememberSaveable { mutableStateOf(language.selectedDate) }
    var fromDate by rememberSaveable { mutableStateOf(language.selectedDate) }
    var toDate by rememberSaveable { mutableStateOf(language.selectedDate) }
    var draw by rememberSaveable { mutableStateOf(DrawSession.MORNING.name) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var source by remember { mutableStateOf<CustomerSettlementSource?>(null) }
    val scope = rememberCoroutineScope()

    var recovering by remember { mutableStateOf(true) }
    var recoveryNote by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val result = runCatching {
            withContext(Dispatchers.IO) {
                vm.recoverCustomerRebateExports { base, pages ->
                    CustomerSettlementJpegExporter.hasCompleteExport(context.applicationContext,base,pages)
                }
            }
        }
        recoveryNote = result.fold(
            onSuccess = { report ->
                when {
                    report.needsReview > 0 -> language.text(
                        "ယခင် JPEG ${report.needsReview} ခု ပြန်စစ်ရန် လိုပါသည်။ မသေချာသော ငွေစာရင်း မပြောင်းပါ။",
                        "${report.needsReview} previous JPEG export(s) require review. Unverified rebates were not changed.")
                    report.recovered > 0 -> language.text(
                        "မပြီးခဲ့သော ကော်မရှင်မှတ်တမ်း ${report.recovered} ခု ပြန်သိမ်းပြီးပါပြီ။",
                        "Recovered ${report.recovered} interrupted rebate save(s).")
                    else -> null
                }
            },
            onFailure = { language.text("ယခင် JPEG မှတ်တမ်း ပြန်စစ်မရပါ။","Unable to check previous JPEG exports.") },
        )
        recovering = false
    }

    LaunchedEffect(agents) {
        if (agents.isNotEmpty() && agents.none { it.id == agentId }) {
            agentId = agents.first().id
            customerId = -1L
        }
    }
    LaunchedEffect(agentId, customers) {
        if (customerId > 0L && customers.none { it.id == customerId }) customerId = -1L
    }

    if (source != null) {
        CustomerSettlementJpegPreview(vm, source!!.rebateSnapshot!!.customerId, source!!, onBack = { source = null })
        return
    }

    val anchorDate = runCatching { LocalDate.parse(anchor) }.getOrNull()
    val customStart = runCatching { LocalDate.parse(fromDate) }.getOrNull()
    val customEnd = runCatching { LocalDate.parse(toDate) }.getOrNull()
    val range: StatementRange? =
        if (anchorDate == null || customStart == null || customEnd == null) null
        else runCatching {
            when (preset) {
                SettlementPreset.DRAW, SettlementPreset.DAY ->
                    StatementRange(anchorDate, anchorDate)
                SettlementPreset.WEEK ->
                    StatementPeriods.range(StatementPeriod.WEEK, anchorDate, customStart, customEnd)
                SettlementPreset.MONTH ->
                    StatementPeriods.range(StatementPeriod.MONTH, anchorDate, customStart, customEnd)
                SettlementPreset.CUSTOM -> StatementRange(customStart, customEnd)
            }
        }.getOrNull()
    val chosenCustomer = customers.firstOrNull { it.id == customerId }
    val selectedSession = if (preset == SettlementPreset.DRAW)
        DrawSession.entries.firstOrNull { it.name == draw } else null

    AppScaffold(
        title = language.text("စာရင်းရှင်းတမ်းထုတ်ရန်", "Export customer statement"),
        onBack = onBack,
        includeQuickEntryFab = false,
    ) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(
            Modifier.fillMaxSize().padding(padding).cherryFinancialBackground(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(language.text("ထိုးသားနှင့် စာရင်းကာလ ရွေးချယ်ရန်",
                    "Choose customer and period"),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            item {
                PremiumScopeDropdown(
                    language.text("ဒိုင်ရွေးရန်", "Select agent"),
                    agents.firstOrNull { it.id == agentId }?.name ?: "—",
                    agents.map { it.id to it.name }, agentId, enabled = !busy,
                        avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, com.myanmar.ledger2d.core.profile.ProfileKind.AGENT, photoId, Modifier.size(32.dp)) },
                ) { agentId = it; customerId = -1L; error = null }
            }
            item {
                PremiumScopeDropdown(
                    language.text("ထိုးသားရွေးရန်", "Select customer"),
                    chosenCustomer?.name ?: language.text("ထိုးသားရွေးပါ", "Choose customer"),
                    customers.map { it.id to it.name }, customerId,
                    enabled = agentId > 0L && !busy,
                        avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, com.myanmar.ledger2d.core.profile.ProfileKind.CUSTOMER, photoId, Modifier.size(32.dp)) },
                ) { customerId = it; error = null }
            }
            item {
                Text(language.text("စာရင်းရှင်းမည့်ကာလ", "Statement period"),
                    fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(
                        SettlementPreset.DRAW to language.text("တစ်ကြိမ်စာ", "One draw"),
                        SettlementPreset.DAY to language.text("တစ်ရက်စာ", "One day"),
                        SettlementPreset.WEEK to language.text("တစ်ပတ်စာ", "One week"),
                        SettlementPreset.MONTH to language.text("တစ်လစာ", "One month"),
                        SettlementPreset.CUSTOM to language.text("စိတ်ကြိုက်", "Custom"),
                    ).forEach { (option, label) ->
                        PremiumSelectionChip(preset == option, onClick = { preset = option; error = null }, enabled = !busy,
                            label = { Text(label) })
                    }
                }
            }
            if (preset == SettlementPreset.CUSTOM) {
                item { SettlementDatePicker(language.text("စရက်", "Start date"), fromDate, enabled = !busy) {
                    fromDate = it; error = null
                } }
                item { SettlementDatePicker(language.text("ဆုံးရက်", "End date"), toDate, enabled = !busy) {
                    toDate = it; error = null
                } }
            } else {
                item {
                    SettlementDatePicker(language.text("ရက်စွဲရွေးရန်", "Select date"), anchor, enabled = !busy) {
                        anchor = it; error = null
                    }
                }
            }
            if (preset == SettlementPreset.DRAW) {
                item {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DrawSession.entries.forEach { session ->
                            PremiumSelectionChip(
                                selected = draw == session.name,
                                onClick = { draw = session.name }, enabled = !busy,
                                label = { Text(language.text(
                                    if (session == DrawSession.MORNING) "မနက်အကြိမ်" else "ညနေအကြိမ်",
                                    if (session == DrawSession.MORNING) "Morning" else "Evening",
                                )) },
                            )
                        }
                    }
                }
            }
            item {
                if (range != null) {
                    Text(
                        if (range.start == range.end) range.start.toString()
                        else "${range.start} မှ ${range.end} အထိ",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else Text(language.text("ရက်စွဲကာလကို ပြန်စစ်ပါ", "Check the date range"),
                    color = MaterialTheme.colorScheme.error)
            }
            if (recoveryNote != null) item {
                Text(recoveryNote!!, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (error != null) item {
                Text(error!!, color = MaterialTheme.colorScheme.error)
            }
            item {
                Cherry3DActionButton(
                    enabled = !busy && chosenCustomer != null && range != null && !recovering,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = premiumSelectorShape,
                    colors = ButtonDefaults.buttonColors(containerColor = com.myanmar.ledger2d.core.design.AppColors.PrimaryDeep, contentColor = androidx.compose.ui.graphics.Color.White),
                    onClick = {
                        val customer = chosenCustomer ?: return@Cherry3DActionButton
                        val requestedRange = range ?: return@Cherry3DActionButton
                        val requestedSession = selectedSession
                        busy = true
                        error = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val snapshot = vm.prepareCustomerRebateStatement(
                                        customer.id, requestedRange, requestedSession,
                                    )
                                    val prepared = CustomerSettlementSource(
                                        snapshot.customerName, requestedRange, snapshot.records,
                                        snapshot.winners.mapValues { it.value.digit },
                                        requestedSession, snapshot,
                                    )
                                    CustomerSettlementCalculator.build(prepared, null)
                                    prepared
                                }
                            }
                            result.onSuccess { source = it }
                                .onFailure { error = it.message ?: "စာရင်းရှင်းတမ်း ပြင်ဆင်မရပါ။" }
                            busy = false
                        }
                    },
                ) {
                    if (busy) CircularProgressIndicator(
                        Modifier.size(20.dp), strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    ) else Text(language.text("JPEG စာရင်းရှင်းတမ်း အကြိုကြည့်ရန်", "Preview statement JPEG"))
                }
            }
            item {
                Text(
                    language.text(
                        "အတည်ပြုပြီးသော ပေါက်ဂဏန်းများဖြင့်သာ ငွေရှင်းတမ်းထုတ်မည်။ " +
                            "ကော်မရှင်ပြန်ပေးမှုကို Preview မှာ ရွေးပြီး သီးခြားမှတ်တမ်းတွင် သိမ်းမည်။ မူလထိုးစာရင်း မပြောင်းပါ။",
                        "Uses only confirmed winning results. The optional rebate is stored separately " +
                            "after all JPEG pages are saved; original bet entries remain unchanged.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun CustomerSettlementJpegPreview(
    vm: LedgerViewModel, customerId: Long,
    source: CustomerSettlementSource,
    reviewedExport:(suspend (CustomerSettlementJpegRenderer,Int,Int?)->CherrySettlementReceipt)?=null,
    onReceipt:(CherrySettlementReceipt)->Unit={},
    reviewedScopeText:String?=null,
    proposedRebateBasisPoints:Int?=null,
    onBack: () -> Unit,
) {
    val language = LocalLanguage.current
    val context = LocalContext.current
    val sourceTypeface = remember(context) {
        ResourcesCompat.getFont(context, R.font.noto_sans_myanmar_ui_regular)
    }
    val scope = rememberCoroutineScope()
    val rebateSnapshot = requireNotNull(source.rebateSnapshot) {
        "ကော်မရှင်အတည်ပြုမှုအတွက် Database snapshot မရှိပါ။"
    }
    val lockedProposal=proposedRebateBasisPoints!=null
    require(!lockedProposal || (reviewedExport!=null && (proposedRebateBasisPoints ?: -1) in 0..10000))
    val savedRates = rebateSnapshot.priorRates
    val savedRate = savedRates.singleOrNull()
    val mixedSavedRates = savedRates.size > 1
    val partialSavedScope = rebateSnapshot.hasPartiallyConfirmedScope
    var commissionEnabled by rememberSaveable(source) {
        mutableStateOf((proposedRebateBasisPoints ?: savedRate)?.let { it > 0 } ?: false)
    }
    var percentText by rememberSaveable(source) {
        mutableStateOf((proposedRebateBasisPoints ?: savedRate)?.let(::customerRebatePercentText) ?: "5")
    }
    var choiceConfirmed by rememberSaveable(source) {
        mutableStateOf(reviewedExport==null && !mixedSavedRates && !partialSavedScope)
    }
    val choiceReady = lockedProposal || choiceConfirmed
    val basisPoints = if(lockedProposal) proposedRebateBasisPoints?.takeIf{it>0} else if (commissionEnabled) customerRebateBasisPoints(percentText) else null
    val commitRateBasisPoints = if(lockedProposal) requireNotNull(proposedRebateBasisPoints) else if (commissionEnabled) basisPoints ?: -1 else 0
    val invalidPercent = if(lockedProposal) commitRateBasisPoints !in 0..rebateSnapshot.maxRateBasisPoints else commissionEnabled &&
        (basisPoints == null || basisPoints > rebateSnapshot.maxRateBasisPoints)
    val documentResult = remember(source, commissionEnabled, basisPoints, invalidPercent) {
        if (invalidPercent) null else runCatching {
            CustomerSettlementCalculator.build(source, basisPoints)
        }
    }
    val document = documentResult?.getOrNull()
    val allocationError = remember(rebateSnapshot, commitRateBasisPoints, document, choiceReady) {
        if (document == null || !choiceReady || commitRateBasisPoints < 0) null
        else runCatching {
            vm.validateCustomerRebateAllocation(
                rebateSnapshot, commitRateBasisPoints, document.rebateAmount,
            )
        }.exceptionOrNull()?.message
    }
    val photoRevision by ProfilePhotoStore.revision.collectAsStateWithLifecycle()
    val artwork by produceState<VoucherArtwork?>(null, context) {
        value = withContext(Dispatchers.IO) { loadVoucherArtwork(context.applicationContext) }
    }
    // Never show/export a previously computed rebate or portrait while rendering.
    val preparation by produceState<Pair<CustomerSettlementDocument, CustomerSettlementJpegRenderer>?>(
        null, document, sourceTypeface, photoRevision, customerId, artwork,
    ) {
        value = null
        val art = artwork
        if (document != null && art != null) {
            val headerPhoto = withContext(Dispatchers.IO) {
                loadJpegProfilePhoto(vm.profilePhotos, ProfileKind.CUSTOMER, customerId)
            }
            val ready = withContext(Dispatchers.Default) {
                CustomerSettlementJpegRenderer(document, sourceTypeface, headerPhoto, art)
            }
            value = document to ready
        }
    }
    val renderer = preparation?.takeIf { it.first === document }?.second
    val pager = rememberPagerState(pageCount = { renderer?.pageCount ?: 1 })
    var exporting by remember { mutableStateOf(false) }
    var reviewedFinished by remember { mutableStateOf(false) }
    var approvedRenderer by remember { mutableStateOf<CustomerSettlementJpegRenderer?>(null) }
    var approvedRate by remember { mutableStateOf<Int?>(null) }
    var approvedBasisPoints by remember { mutableStateOf<Int?>(null) }
    var permissionPending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val exportNow: () -> Unit = {
        val current = renderer
        val rate = commitRateBasisPoints
        if (!exporting && !reviewedFinished && current != null && !invalidPercent && choiceReady &&
            allocationError == null && rate >= 0
        ) {
            exporting = true
            scope.launch {
                if(reviewedExport!=null){
                    val receipt=try{reviewedExport(current,rate,basisPoints)}catch(_:Exception){CherrySettlementReceipt("customer","uncertain")}
                    exporting=false;reviewedFinished=true;message=receipt.message();onReceipt(receipt)
                    return@launch
                }
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        vm.exportCustomerRebateStatement(
                            rebateSnapshot, rate, current.document.rebateAmount, current.pageCount,
                        ) { base ->
                            CustomerSettlementJpegExporter.save(context.applicationContext, current, base)
                        }
                    }
                }
                exporting = false
                message = result.fold(
                    onSuccess = { language.text(
                        "JPEG ပုံ $it ပုံကို Gallery တွင် သိမ်းပြီး ကော်မရှင်မှတ်တမ်းကိုလည်း အတည်ပြုပြီးပါပြီ။",
                        "Saved $it JPEG images and confirmed the commission rebate.",
                    ) },
                    onFailure = { error ->
                        if (error is RebateCommitAfterExportException) language.text(
                            "JPEG ပုံ ${error.pages} ပုံ သိမ်းပြီးပါပြီ။ သို့သော် ကော်မရှင်မှတ်တမ်း မသိမ်းနိုင်သေးပါ။ ထပ်မထုတ်မီ စာရင်းကို ပြန်စစ်ပါ။",
                            "${error.pages} JPEG images were saved, but the rebate record was not committed. Review before exporting again.",
                        ) else language.text(
                            "JPEG သိမ်းမရပါ။ ${error.message ?: "ပြန်စမ်းကြည့်ပါ။"}",
                            "Export failed: ${error.message ?: "Please retry."}",
                        )
                    },
                )
            }
        }
    }
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionPending = false
        val approved=approvedRenderer;val approvedR=approvedRate;val approvedB=approvedBasisPoints
        approvedRenderer=null;approvedRate=null;approvedBasisPoints=null
        if (granted) {
            if(reviewedExport!=null&&(approved!==renderer||approvedR!=commitRateBasisPoints||approvedB!=basisPoints)){
                val receipt=CherrySettlementReceipt("customer","stale");reviewedFinished=true;message=receipt.message();onReceipt(receipt)
            }else if (renderer != null && !invalidPercent && choiceReady && allocationError == null) exportNow()
            else message = language.text("JPEG အဆင်သင့်မဖြစ်သေးပါ။ ပြန်စမ်းကြည့်ပါ။", "JPEG is not ready. Please try again.")
        }
        else message = language.text("Android 8/9 တွင် Gallery သိမ်းရန် Storage ခွင့်ပြုချက် လိုအပ်ပါသည်။",
            "Storage permission is required to save images on Android 8/9.")
    }

    BackHandler(enabled = permissionPending) {}
    BackHandler(enabled = exporting) {}
    message?.let { content ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text(language.text("JPEG ပုံ သိမ်းဆည်းမှု", "JPEG export")) }, text = { Text(content) },
            confirmButton = { Cherry3DCompactPrimaryButton(onClick = { message = null }) { Text(language.text("အဆင်ပြေ", "OK")) } },
        )
    }
    AppScaffold(
        title = language.text("ငွေစာရင်းရှင်းတမ်း အကြိုကြည့်ရန်", "Statement preview"),
        onBack = { if (!exporting && !permissionPending) onBack() },
        includeQuickEntryFab = false,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).cherryFinancialBackground().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if(reviewedScopeText!=null)Text(reviewedScopeText,style=MaterialTheme.typography.bodySmall)
            if(lockedProposal){
                Text(language.text("Chat မှ တောင်းထားသော ပြန်ပေးကော်မရှင်: ${customerRebatePercentText(commitRateBasisPoints)}%",
                    "Requested rebate: ${customerRebatePercentText(commitRateBasisPoints)}%"),fontWeight=FontWeight.Bold)
                val previousAmount=remember(rebateSnapshot){rebateSnapshot.previous.fold(java.math.BigInteger.ZERO){sum,row->sum.add(java.math.BigInteger.valueOf(row.rebateAmount))}}
                document?.let{doc->Text(language.text("ယခင်ပြန်ပေးငွေ $previousAmount ကျပ် → ${doc.rebateAmount} ကျပ်",
                    "Previous rebate $previousAmount MMK → ${doc.rebateAmount} MMK"),style=MaterialTheme.typography.bodySmall)}
                Text(language.text("ဤကာလတစ်ခုလုံးအတွက် နှုန်းအသစ်ဖြင့် JPEG နှင့် ပြန်ပေးငွေကို အတည်ပြုမည်။ 0% သည် ယခင်ပြန်ပေးငွေကို ရှင်းမည်။",
                    "Confirming exports the JPEG and applies this rate to the entire period. 0% clears the previous rebate."),style=MaterialTheme.typography.bodySmall)
            }else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = commissionEnabled,
                    enabled = !exporting && !permissionPending && !reviewedFinished &&
                        (commissionEnabled || rebateSnapshot.maxRateBasisPoints > 0),
                    onCheckedChange = {
                        commissionEnabled = it
                        choiceConfirmed = reviewedExport==null
                    },
                )
                Text(language.text("Customer ကို ကော်မရှင်ပြန်ပေးမည်",
                    "Pay customer a commission rebate"), fontWeight = FontWeight.Bold)
            }
            if (savedRates.isNotEmpty()) {
                Text(
                    language.text(
                        "ယခင်သိမ်းထားသောနှုန်း: ${savedRates.sorted().joinToString(" / ") { customerRebatePercentText(it) }}%",
                        "Previously saved rate(s): ${savedRates.sorted().joinToString(" / ") { customerRebatePercentText(it) }}%",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (mixedSavedRates) {
                Text(
                    language.text("ယခင်စာရင်းတွင် ကော်မရှင်နှုန်း မတူညီပါ။ နှုန်းအသစ်ကို အတည်ပြုပါ၊ သို့မဟုတ် 0% ရွေးပါ။",
                        "Previously saved rates differ. Confirm a new uniform rate or explicitly choose 0%."),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                if(!lockedProposal)Cherry3DCompactSecondaryButton(
                    enabled = !exporting && !permissionPending && !reviewedFinished,
                    onClick = { commissionEnabled = false; choiceConfirmed = true },
                ) { Text(language.text("ကော်မရှင်မပေးတော့ (0%)", "No rebate (0%)")) }
            }
            if (partialSavedScope) {
                Text(
                    language.text("ရွေးထားသောကာလအချို့တွင်သာ ယခင်ကော်မရှင်သိမ်းထားသည်။ လက်ရှိနှုန်းကို ကာလတစ်ခုလုံး အသုံးပြုရန် အတည်ပြုပါ။",
                        "Only part of this period has a saved rate. Confirm applying the selected rate to the full period."),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                if(!lockedProposal)Cherry3DCompactSecondaryButton(
                    enabled = !exporting && !permissionPending && !reviewedFinished && savedRate != null,
                    onClick = { choiceConfirmed = true },
                ) { Text(language.text("ယခင်နှုန်းကို ကာလတစ်ခုလုံး အသုံးပြုမည်",
                    "Apply saved rate to the full period")) }
            }
            if (rebateSnapshot.hasOrphanRebate) {
                Text(
                    language.text("မူလထိုးစာရင်း ဖျက်ထားသော ယခင်ပြန်ပေးငွေရှိသည်။ 0% ဖြင့်သာ အရင်ရှင်းနိုင်သည်။",
                        "A previous rebate has no matching bet entry. Clear it at 0% before applying another rate."),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                if(!lockedProposal)Cherry3DCompactSecondaryButton(
                    enabled = !exporting && !permissionPending && !reviewedFinished,
                    onClick = { commissionEnabled = false; choiceConfirmed = true },
                ) { Text(language.text("ယခင်ပြန်ပေးငွေကို 0% ဖြင့်ရှင်းမည်",
                    "Clear previous rebate at 0%")) }
            }
            if (commissionEnabled && !lockedProposal) {
                OutlinedTextField(
                    percentText, onValueChange = { percentText = it; choiceConfirmed = reviewedExport==null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(language.text("ကော်မရှင် (%)", "Commission (%)")) },
                    singleLine = true, isError = invalidPercent, enabled = !exporting && !permissionPending && !reviewedFinished,
                    shape = premiumSelectorShape, colors = premiumSelectorColors(),
                )
                Text(
                    language.text(
                        "အများဆုံး ${customerRebatePercentText(rebateSnapshot.maxRateBasisPoints)}% အထိသာ ပြန်ပေးနိုင်သည်။",
                        "Maximum allowed rebate: ${customerRebatePercentText(rebateSnapshot.maxRateBasisPoints)}%.",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (invalidPercent) Text(
                    language.text("ရရှိထားသော ကော်မရှင်ထက် မကျော်ရပါ။ 0 မှ ${customerRebatePercentText(rebateSnapshot.maxRateBasisPoints)}% အတွင်း ထည့်ပါ။",
                        "The rebate cannot exceed earned commission. Enter 0–${customerRebatePercentText(rebateSnapshot.maxRateBasisPoints)}%."),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if(reviewedExport!=null && !lockedProposal){
                val previousAmount=remember(rebateSnapshot){rebateSnapshot.previous.fold(java.math.BigInteger.ZERO){sum,row->sum.add(java.math.BigInteger.valueOf(row.rebateAmount))}}
                document?.let{doc->Text(language.text("ယခင်ပြန်ပေးငွေ $previousAmount ကျပ် → ${doc.rebateAmount} ကျပ်",
                    "Previous rebate $previousAmount MMK → ${doc.rebateAmount} MMK"),style=MaterialTheme.typography.bodySmall)}
                Text("ပြန်ပေးကော်မရှင်နှုန်းကို ဤကာလတစ်ခုလုံးအတွက် အတည်ပြုပါ။ 0% သည် ယခင်ပြန်ပေးငွေကို ရှင်းနိုင်ပါသည်။",
                    style=MaterialTheme.typography.bodySmall)
                Cherry3DCompactSecondaryButton(enabled=!exporting&&!permissionPending&&!reviewedFinished&&!invalidPercent,
                    onClick={choiceConfirmed=true}){
                    Text("ရွေးထားသောနှုန်း ${customerRebatePercentText(commitRateBasisPoints.coerceAtLeast(0))}% ကို အတည်ပြုမည်")
                }
            }
            if (allocationError != null) Text(
                allocationError, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            if (!choiceReady) Text(
                language.text("ယခင်သိမ်းထားသောနှုန်းထားကို အတည်ပြုပြီးမှ JPEG ထုတ်နိုင်ပါမည်。",
                    "Confirm the previous rebate choice before exporting."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            if (documentResult?.isFailure == true && !invalidPercent) Text(
                documentResult.exceptionOrNull()?.message ?: language.text("စာရင်းပြင်ဆင်မရပါ။","Unable to prepare statement."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            if (renderer != null && !invalidPercent) {
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .background(Color(0xFFEDE7E5)),
                ) { index ->
                    val bitmap by produceState<Bitmap?>(null, renderer, index) {
                        val image = withContext(Dispatchers.Default) {
                            renderer!!.render(index)
                        }
                        value = image
                        awaitDispose { value = null; image.recycle() }
                    }
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (bitmap == null) CircularProgressIndicator()
                        else Image(
                            bitmap!!.asImageBitmap(),
                            contentDescription = "JPEG ${index + 1}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (invalidPercent) Text(language.text("ကော်မရှင် % မှန်ကန်စွာ ထည့်ပါ။",
                        "Enter a valid commission percentage."))
                    else CircularProgressIndicator()
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Cherry3DCompactSecondaryButton(
                    enabled = !exporting && pager.currentPage > 0,
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    colors = ButtonDefaults.textButtonColors(contentColor = com.myanmar.ledger2d.core.design.AppColors.PrimaryDeep),
                ) { Text(language.text("ရှေ့", "Previous")) }
                Text(
                    language.text(
                        "စာမျက်နှာ ${pager.currentPage + 1} / ${renderer?.pageCount ?: 1}",
                        "Page ${pager.currentPage + 1} / ${renderer?.pageCount ?: 1}",
                    ),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Cherry3DCompactSecondaryButton(
                    enabled = !exporting && renderer != null &&
                        pager.currentPage < renderer!!.pageCount - 1,
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    colors = ButtonDefaults.textButtonColors(contentColor = com.myanmar.ledger2d.core.design.AppColors.PrimaryDeep),
                ) { Text(language.text("နောက်", "Next")) }
            }
            Cherry3DActionButton(
                shape = premiumSelectorShape,
                colors = ButtonDefaults.buttonColors(containerColor = com.myanmar.ledger2d.core.design.AppColors.PrimaryDeep, contentColor = Color.White),
                enabled = !exporting && !reviewedFinished && renderer != null && !invalidPercent && !permissionPending &&
                    choiceReady && allocationError == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                onClick = {
                    if (exporting || permissionPending || reviewedFinished) return@Cherry3DActionButton
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                        ContextCompat.checkSelfPermission(
                            context, Manifest.permission.WRITE_EXTERNAL_STORAGE,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionPending = true
                        approvedRenderer=renderer;approvedRate=commitRateBasisPoints;approvedBasisPoints=basisPoints
                        permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else exportNow()
                },
            ) {
                if (exporting || permissionPending) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        Text(if (permissionPending) language.text("ခွင့်ပြုချက် စောင့်နေသည်", "Waiting for permission")
                            else language.text("Gallery တွင် သိမ်းနေသည်", "Saving to Gallery"))
                    }
                } else Text(if(lockedProposal)language.text("အတည်ပြုပြီး JPEG သိမ်းမည်","Confirm and export JPEG") else language.text("JPEG ပုံ Gallery တွင် သိမ်းမည်", "Export JPEG — Gallery"))
            }
        }
    }
}
