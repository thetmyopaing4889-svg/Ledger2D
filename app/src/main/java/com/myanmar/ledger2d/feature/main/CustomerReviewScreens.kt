@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.feature.cherryai.CherryPage
import com.myanmar.ledger2d.feature.cherryai.CherryScreen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myanmar.ledger2d.core.design.LocalLanguage
import com.myanmar.ledger2d.core.domain.StatementPeriod
import com.myanmar.ledger2d.core.domain.StatementPeriods
import com.myanmar.ledger2d.core.domain.StatementRange
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal fun DrawSession.reviewLabel() =
    if (this == DrawSession.MORNING) "မနက်အကြိမ်" else "ညနေအကြိမ်"

internal fun LocalDate.reviewDate() = format(DateTimeFormatter.ofPattern("dd MMM yyyy"))

/** Unlike the bet-entry date field, a report range must not skip or shift weekends. */
@Composable
internal fun ReviewDatePicker(value: String, title: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) =
    ReviewDatePicker(value, title, modifier, premiumTouch = false, onChange = onChange)

@Composable
private fun ReviewDateActionButton(premiumTouch: Boolean, onClick: () -> Unit, label: String) {
    val title = com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(label)
    if (premiumTouch) FinalPremiumTextButton(onClick = onClick) { Text(title) }
    else Cherry3DCompactSecondaryButton(onClick = onClick) { Text(title) }
}

@Composable
internal fun ReviewDatePicker(value: String, title: String, modifier: Modifier = Modifier,
    premiumTouch: Boolean, onChange: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = runCatching { LocalDate.parse(value).reviewDate() }.getOrDefault(value),
        onValueChange = {}, modifier = modifier.fillMaxWidth(), readOnly = true,
        singleLine = true, label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(title)) },
        shape = premiumSelectorShape, colors = premiumSelectorColors(),
        trailingIcon = { ReviewDateActionButton(premiumTouch, { open = true }, "ရွေး") },
    )
    if (open) {
        val selected = runCatching { LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
        val picker = rememberDatePickerState(initialSelectedDateMillis = selected)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                ReviewDateActionButton(premiumTouch, {
                    picker.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    open = false
                }, "ရွေးမည်")
            },
            dismissButton = {
                ReviewDateActionButton(premiumTouch, { open = false }, "မလုပ်ပါ")
            },
        ) { DatePicker(picker) }
    }
}

/**
 * A single selection screen shared by Report and Analysis.
 * The result screen has NO dropdowns, date pickers, explanations or quick-entry FAB.
 * Going back from a result keeps all selections intact.
 */
@Composable
fun CustomerReviewWorkspace(
    vm: LedgerViewModel,
    mode: String,
    onBack: () -> Unit,
    initialAgentId: Long? = null,
    initialCustomerId: Long? = null,
) {
    require(mode == "report" || mode == "analysis")
    val lang = LocalLanguage.current
    val agents by vm.agents.collectAsStateWithLifecycle()
    val linked by vm.customer(initialCustomerId ?: 0L).collectAsStateWithLifecycle(initialValue = null)
    var agentId by rememberSaveable(mode, initialAgentId, initialCustomerId) {
        mutableLongStateOf(initialAgentId ?: lang.defaultAgentId)
    }
    var customerId by rememberSaveable(mode, initialCustomerId) {
        mutableLongStateOf(initialCustomerId ?: -1L)
    }
    val customers by vm.customers(agentId).collectAsStateWithLifecycle(initialValue = emptyList())
    var period by rememberSaveable(mode) { mutableStateOf(StatementPeriod.DAY) }
    var dateText by rememberSaveable(mode) { mutableStateOf(lang.selectedDate) }
    var startText by rememberSaveable(mode) { mutableStateOf(lang.selectedDate) }
    var endText by rememberSaveable(mode) { mutableStateOf(lang.selectedDate) }
    var drawChoice by rememberSaveable(mode) { mutableStateOf("both") }
    var resultPage by rememberSaveable(mode) { mutableStateOf(false) }

    LaunchedEffect(linked?.id, linked?.agentId) {
        linked?.let { agentId = it.agentId; customerId = it.id }
    }
    LaunchedEffect(agents, agentId) {
        if (agents.isNotEmpty() && (agentId <= 0L || agents.none { it.id == agentId })) {
            agentId = agents.first().id
            customerId = -1L
        }
    }
    LaunchedEffect(agentId, customers, customerId) {
        if (customerId > 0L && customers.isNotEmpty() && customers.none { it.id == customerId }) customerId = -1L
    }

    val selectedDate = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val range = if (mode == "report") {
        val start = runCatching { LocalDate.parse(startText) }.getOrNull()
        val end = runCatching { LocalDate.parse(endText) }.getOrNull()
        if (selectedDate != null && start != null && end != null) {
            runCatching { StatementPeriods.range(period, selectedDate, start, end) }.getOrNull()
        } else null
    } else selectedDate?.let { StatementRange(it, it) }
    val draw = if (mode == "analysis") {
        if (drawChoice == "pm") DrawSession.EVENING else DrawSession.MORNING
    } else when (drawChoice) {
        "am" -> DrawSession.MORNING
        "pm" -> DrawSession.EVENING
        else -> null
    }
    val canView = agentId > 0L && customerId != 0L && range != null && (mode != "analysis" || draw != null)
    val selectedAgentName = agents.firstOrNull { it.id == agentId }?.name ?: "Agent"
    val selectedCustomerName = if (customerId == -1L) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Customer အားလုံး")
        else customers.firstOrNull { it.id == customerId }?.name ?: "Customer"

    AppScaffold(
        title = if (resultPage && mode == "report") lang.text("ထိုးသားစာရင်း", "Customer Report")
            else lang.translate(if (resultPage) "အရှုံးအမြတ်သုံးသပ်ချက်" else "စာရင်းရွေးချယ်ရန်"),
        onBack = { if (resultPage) resultPage = false else onBack() },
        includeQuickEntryFab = false,
        boldTitle = resultPage && mode == "report",
        cherryPage=CherryPage(if(mode=="report")CherryScreen.Report else CherryScreen.Analysis,
            agentId,customerId,range?.start,draw,range?.end),
    ) { padding ->
        if (!resultPage) {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding).cherryFinancialBackground(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(if (mode == "report") "စာရင်းရှင်းတမ်း ရွေးချယ်ရန်" else "သုံးသပ်မည့်စာရင်း ရွေးချယ်ရန်"),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                item {
                    PremiumScopeDropdown(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Agent"), selectedAgentName, agents.map { it.id to it.name }, agentId,
                        avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, com.myanmar.ledger2d.core.profile.ProfileKind.AGENT, photoId, Modifier.size(32.dp)) },) {
                        agentId = it; customerId = -1L
                    }
                }
                item {
                    PremiumScopeDropdown(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသား"), selectedCustomerName,
                        listOf(-1L to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Customer အားလုံး")) + customers.map { it.id to it.name },
                        customerId, enabled = agentId > 0L,
                        avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, com.myanmar.ledger2d.core.profile.ProfileKind.CUSTOMER, photoId, Modifier.size(32.dp)) },) { customerId = it }
                }
                if (mode == "report") {
                    item {
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အချိန်ကာလ"), fontWeight = FontWeight.SemiBold)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            listOf(
                                StatementPeriod.DAY to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရက်"), StatementPeriod.WEEK to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပတ်"),
                                StatementPeriod.MONTH to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("လ"), StatementPeriod.YEAR to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("နှစ်"),
                                StatementPeriod.CUSTOM to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စိတ်ကြိုက်"),
                            ).forEach { (p, title) ->
                                PremiumSelectionChip(period == p, onClick = { period = p }, label = { Text(title) })
                            }
                        }
                    }
                }
                item {
                    if (mode == "report" && period == StatementPeriod.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReviewDatePicker(startText, "စရက်", Modifier.weight(1f)) { startText = it }
                            ReviewDatePicker(endText, "ဆုံးရက်", Modifier.weight(1f)) { endText = it }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Cherry3DIconButton(onClick = {
                                if (selectedDate != null) dateText =
                                    StatementPeriods.move(if (mode == "analysis") StatementPeriod.DAY else period, selectedDate, -1).toString()
                            }) { Icon(Icons.Default.ChevronLeft, "ယခင်ရက်စွဲ") }
                            Text(
                                if (range != null) {
                                    if (range.start == range.end) range.start.reviewDate()
                                    else "${range.start.reviewDate()} – ${range.end.reviewDate()}"
                                } else "ရက်စွဲမှားနေသည်",
                                Modifier.weight(1f), textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                            )
                            Cherry3DIconButton(onClick = {
                                if (selectedDate != null) dateText =
                                    StatementPeriods.move(if (mode == "analysis") StatementPeriod.DAY else period, selectedDate, 1).toString()
                            }) { Icon(Icons.Default.ChevronRight, "နောက်ရက်စွဲ") }
                        }
                        ReviewDatePicker(dateText, "ရက်စွဲ", onChange = { dateText = it })
                    }
                }
                item {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အကြိမ်ရွေးရန်"), fontWeight = FontWeight.SemiBold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val choices = if (mode == "report")
                            listOf("both" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("နှစ်ကြိမ်လုံး"), "am" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မနက်အကြိမ်"), "pm" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ညနေအကြိမ်"))
                        else listOf("am" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မနက်အကြိမ်"), "pm" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ညနေအကြိမ်"))
                        choices.forEach { (id, title) ->
                            PremiumSelectionChip(
                                selected = (if (mode == "analysis" && drawChoice == "both") "am" else drawChoice) == id,
                                onClick = { drawChoice = id }, label = { Text(title) },
                            )
                        }
                    }
                }
                if (range == null) item {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရွေးထားတဲ့ရက်စွဲတွေကို ပြန်စစ်ပါ"), color = MaterialTheme.colorScheme.error)
                }
                item {
                    PremiumSelectionButton(
                        onClick = { resultPage = true },
                        enabled = canView,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(if (mode == "report") "စာရင်းကြည့်မည်" else "သုံးသပ်ချက်ကြည့်မည်"))
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.ChevronRight, null)
                    }
                }
            }
        } else if (canView && range != null) {
            val subtitle = if (mode == "report") {
                if (customerId == -1L) lang.text("ထိုးသားအားလုံး", "All customers") else selectedCustomerName
            } else "$selectedAgentName • $selectedCustomerName"
            if (mode == "report") {
                CustomerLedgerReportResults(
                    vm, agentId, customerId, period, range, draw,
                    subtitle, onReselect = { resultPage = false },
                    modifier = Modifier.fillMaxSize().padding(padding),
                    agentName = selectedAgentName,
                )
            } else {
                CustomerRiskReviewResults(
                    vm, agentId, customerId, range.start, draw ?: DrawSession.MORNING,
                    agentName = selectedAgentName, customerName = selectedCustomerName,
                    onReselect = { resultPage = false },
                    modifier = Modifier.fillMaxSize().padding(padding),
                )
            }
        }
    }
}
