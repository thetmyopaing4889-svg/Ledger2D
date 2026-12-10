@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myanmar.ledger2d.core.domain.CommissionLedgerCalculator
import com.myanmar.ledger2d.core.domain.CommissionLedgerLine
import com.myanmar.ledger2d.core.domain.DeviceCalendar
import com.myanmar.ledger2d.core.domain.NetCommissionLine
import com.myanmar.ledger2d.core.domain.NetCommissionLedger
import com.myanmar.ledger2d.core.domain.StatementPeriod
import com.myanmar.ledger2d.core.domain.StatementPeriods
import com.myanmar.ledger2d.core.domain.StatementRange
import com.myanmar.ledger2d.core.model.DrawSession
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

private fun Long.commissionMoney(): String = NumberFormat.getIntegerInstance(Locale.US).format(this) + " ကျပ်"

@Composable
fun CommissionReviewScreen(vm: LedgerViewModel, onBack: () -> Unit) {
    val agents by vm.agents.collectAsStateWithLifecycle()
    val today = DeviceCalendar.today()
    val source = remember(today) { vm.commissionLedger(today) }
    val allRows by source.collectAsStateWithLifecycle(initialValue = emptyList())
    val netSource = remember(today) { vm.netCommissionLedger(today) }
    val allNetRows: List<NetCommissionLine>? by netSource.collectAsStateWithLifecycle(initialValue = null)
    var netMode by rememberSaveable { mutableStateOf(vm.homeCommissionNetMode.value) }
    var agentId by rememberSaveable { mutableLongStateOf(-1L) }
    var period by rememberSaveable { mutableStateOf(StatementPeriod.DAY) }
    var allTime by rememberSaveable { mutableStateOf(false) }
    var dateText by rememberSaveable { mutableStateOf(today.toString()) }
    var fromText by rememberSaveable { mutableStateOf(today.toString()) }
    var toText by rememberSaveable { mutableStateOf(today.toString()) }
    var sessionChoice by rememberSaveable { mutableStateOf("both") }
    var resultPage by rememberSaveable { mutableStateOf(false) }
    var view by rememberSaveable { mutableStateOf("agents") }
    val selectorFeedback = finalPremiumFeedback { }
    val anchor = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val customStart = runCatching { LocalDate.parse(fromText) }.getOrNull()
    val customEnd = runCatching { LocalDate.parse(toText) }.getOrNull()
    val range = if (allTime) {
        StatementRange(minOf(allRows.minOfOrNull { it.date } ?: today,
            allNetRows?.minOfOrNull { it.date } ?: today), today)
    } else if (anchor != null && customStart != null && customEnd != null) {
        runCatching { StatementPeriods.range(period, anchor, customStart, customEnd) }.getOrNull()
    } else null
    val draw = when (sessionChoice) {
        "am" -> DrawSession.MORNING
        "pm" -> DrawSession.EVENING
        else -> null
    }
    LaunchedEffect(agentId, agents) {
        if (agentId > 0L && agents.none { it.id == agentId }) agentId = -1L
    }
    val selectedName = if (agentId == -1L) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်အားလုံး")
        else agents.firstOrNull { it.id == agentId }?.name ?: com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်ရွေးရန်")
    val valid = range != null && (agentId == -1L || agents.any { it.id == agentId })
    val filtered = if (range != null) CommissionLedgerCalculator.select(allRows, range, agentId, draw)
        else emptyList()

    AppScaffold(
        if (resultPage) "ကော်မရှင်စာရင်းချုပ်" else "ကော်မရှင်အသေးစိတ် ရွေးချယ်ရန်",
        onBack = { if (resultPage) resultPage = false else onBack() },
        includeQuickEntryFab = false,
    ) { padding ->
        if (!resultPage) {
            LazyColumn(Modifier.fillMaxSize().padding(padding).cherryFinancialBackground(),
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အချိန်ကာလ"), fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf(
                            StatementPeriod.DAY to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရက်"), StatementPeriod.WEEK to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပတ်"),
                            StatementPeriod.MONTH to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("လ"), StatementPeriod.YEAR to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("နှစ်"),
                            StatementPeriod.CUSTOM to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စိတ်ကြိုက်"),
                        ).forEach { (id, title) ->
                            FinalPremiumSelectionChip(!allTime && period == id, onClick = {
                                period = id; allTime = false
                            }, label = { Text(title) })
                        }
                        FinalPremiumSelectionChip(allTime, onClick = { allTime = true },
                            label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အစမှ ယနေ့အထိ")) })
                    }
                }
                if (!allTime) item {
                    if (period == StatementPeriod.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReviewDatePicker(fromText, "စရက်", Modifier.weight(1f), premiumTouch = true) { fromText = it }
                            ReviewDatePicker(toText, "ဆုံးရက်", Modifier.weight(1f), premiumTouch = true) { toText = it }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = finalPremiumFeedback {
                                anchor?.let { dateText = StatementPeriods.move(period, it, -1).toString() }
                            }) { Icon(Icons.Default.ChevronLeft, "ယခင်ကာလ") }
                            Text(range?.let {
                                if (it.start == it.end) it.start.reviewDate()
                                else it.start.reviewDate() + " – " + it.end.reviewDate()
                            } ?: "ရက်စွဲမှားနေသည်", Modifier.weight(1f),
                                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = finalPremiumFeedback {
                                anchor?.let { dateText = StatementPeriods.move(period, it, 1).toString() }
                            }) { Icon(Icons.Default.ChevronRight, "နောက်ကာလ") }
                        }
                        ReviewDatePicker(dateText, "ရက်စွဲ", premiumTouch = true) { dateText = it }
                    }
                }
                if (allTime) item {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("App ထဲမှာ သိမ်းထားသော ပထမဆုံးစာရင်းမှ ယနေ့အထိ"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
                item {
                    PremiumScopeDropdown(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်ရွေးရန်"), selectedName,
                        listOf(-1L to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်အားလုံး")) + agents.map { it.id to it.name },
                        agentId, avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos,com.myanmar.ledger2d.core.profile.ProfileKind.AGENT,photoId,Modifier.size(32.dp)) },
                        modifier = Modifier.finalPremiumGlass(premiumSelectorShape, 1.dp)) { selectorFeedback(); agentId = it }
                }
                item {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အကြိမ်ရွေးရန်"), fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("both" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("နှစ်ကြိမ်လုံး"), "am" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မနက်အကြိမ်"), "pm" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ညနေအကြိမ်"))
                            .forEach { (key, name) ->
                                FinalPremiumSelectionChip(sessionChoice == key, onClick = { sessionChoice = key },
                                    label = { Text(name) })
                            }
                    }
                }
                if (!valid) item {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရက်စွဲ သို့မဟုတ် ဒိုင်ရွေးချယ်မှုကို ပြန်စစ်ပါ"),
                        color = MaterialTheme.colorScheme.error)
                }
                item {
                    FinalPremiumSelectionButton(onClick = { resultPage = true }, enabled = valid,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းကြည့်မည်"))
                    }
                }
            }
        } else if (range != null) {
            if (netMode) {
                NetCommissionReviewResults(vm, allNetRows?.let { NetCommissionLedger.select(it, range, agentId, draw) },
                    agentId, selectedName, range, draw, { resultPage = false }, {
                        netMode = false
                        vm.selectHomeCommissionNetMode(false)
                    }, Modifier.fillMaxSize().padding(padding), view = view, onViewChange = { view = it })
            } else {
                CommissionReviewResults(vm, filtered, agentId, selectedName, range, draw,
                    { resultPage = false }, {
                        netMode = true
                        vm.selectHomeCommissionNetMode(true)
                    }, Modifier.fillMaxSize().padding(padding), view = view, onViewChange = { view = it })
            }
        }
    }
}

@Composable
private fun CommissionReviewResults(
    vm: LedgerViewModel,
    rows: List<CommissionLedgerLine>,
    agentId: Long,
    selectedName: String,
    range: StatementRange,
    draw: DrawSession?,
    onReselect: () -> Unit,
    onNet: () -> Unit,
    modifier: Modifier = Modifier,
    view: String,
    onViewChange: (String) -> Unit,
) {
    val groups = rows.groupBy { it.agentId }.toList().sortedBy { it.second.first().agentName }
    LazyColumn(modifier.cherryFinancialBackground(), contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PremiumCompactScope(
                vm = vm,
                agent = CherryScopePerson(com.myanmar.ledger2d.core.profile.ProfileKind.AGENT, agentId, selectedName),
                customer = null,
                dateText = range.start.reviewDate() + (if (range.start == range.end) "" else " – " + range.end.reviewDate()),
                sessionLabel = compactScopeSessionLabel(draw),
                onReselect = finalPremiumFeedback(onReselect),
            )
        }
        item { CommissionReviewModeControl(false, onNet) }
        item {
            FinalPremiumPane(contentPadding = 16.dp, itemSpacing = 10.dp, elevation = 4.dp) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရွေးထားသောကာလ ကော်မရှင်စုစုပေါင်း"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(CommissionLedgerCalculator.total(rows).commissionMoney(),
                        fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineMedium,
                        color = com.myanmar.ledger2d.core.design.AppColors.PrimaryDeep)
                    HorizontalDivider()
                    CommissionMoneyRow("မနက်အကြိမ်", CommissionLedgerCalculator.total(
                        rows.filter { it.session == DrawSession.MORNING }))
                    CommissionMoneyRow("ညနေအကြိမ်", CommissionLedgerCalculator.total(
                        rows.filter { it.session == DrawSession.EVENING }))
                }
            }
        }
        if (rows.isEmpty()) {
            item { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရွေးထားသောကာလအတွက် ကော်မရှင်စာရင်းမရှိပါ။")) }
        } else {
            if (agentId == -1L) item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FinalPremiumSelectionChip(view == "agents", onClick = { onViewChange("agents") },
                        label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်တစ်ယောက်ချင်း")) })
                    FinalPremiumSelectionChip(view == "combined", onClick = { onViewChange("combined") },
                        label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အားလုံးစုစုပေါင်း")) })
                }
            }
            if (agentId == -1L && view == "agents") {
                items(groups, key = { it.first }) { (_, lines) ->
                    CommissionAgentGroup(vm, lines)
                }
            } else {
                val dates = rows.groupBy { it.date }.toList().sortedByDescending { it.first }
                items(dates, key = { it.first.toString() }) { (day, lines) ->
                    CommissionDayGroup(day, lines, showAgents = agentId == -1L)
                }
            }
            item {
                HorizontalDivider()
                CommissionMoneyRow("အောက်ဆုံးစုစုပေါင်း", CommissionLedgerCalculator.total(rows), bold = true)
                if (agentId == -1L) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်အားလုံး၏ သိမ်းထားသော ကော်မရှင်ပေါင်း"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CommissionMoneyRow(label: String, amount: Long, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(amount.commissionMoney(), textAlign = TextAlign.End,
            color = if (bold) com.myanmar.ledger2d.core.design.AppColors.PrimaryDeep else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (bold) FontWeight.Black else FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CommissionAgentGroup(vm: LedgerViewModel, lines: List<CommissionLedgerLine>) {
    val first = lines.firstOrNull() ?: return
    var open by rememberSaveable(first.agentId) { mutableStateOf(false) }
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        modifier = Modifier.fillMaxWidth().finalPremiumGlass(RoundedCornerShape(20.dp), 3.dp),
        color = Color.Transparent,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, Color.White),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(onClick = finalPremiumFeedback { open = !open }, color = Color.Transparent,
                modifier = Modifier.finalPremiumPress(interaction), interactionSource = interaction) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        CherryProfileIdentity(vm,com.myanmar.ledger2d.core.profile.ProfileKind.AGENT,first.agentId,first.agentName,Modifier.fillMaxWidth(),avatarSize=34.dp)
                        Text(CommissionLedgerCalculator.total(lines).commissionMoney(),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                }
            }
            if (open) {
                lines.groupBy { it.date }.toList().sortedByDescending { it.first }.forEach { (date, dateRows) ->
                    CommissionDayGroup(date, dateRows, showAgents = false)
                }
            }
        }
    }
}

@Composable
private fun CommissionDayGroup(day: LocalDate, lines: List<CommissionLedgerLine>, showAgents: Boolean) {
    var open by rememberSaveable(day, showAgents) { mutableStateOf(false) }
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    OutlinedCard(Modifier.fillMaxWidth().finalPremiumGlass(CardDefaults.outlinedShape, 1.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, Color.White)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(onClick = finalPremiumFeedback { open = !open }, color = Color.Transparent,
                modifier = Modifier.finalPremiumPress(interaction), interactionSource = interaction) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(day.reviewDate(), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(CommissionLedgerCalculator.total(lines).commissionMoney(),
                        style = MaterialTheme.typography.bodySmall)
                    Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                }
            }
            if (open) {
                DrawSession.entries.forEach { session ->
                    val drawRows = lines.filter { it.session == session }
                    if (drawRows.isNotEmpty()) {
                        HorizontalDivider()
                        CommissionMoneyRow(session.reviewLabel(), CommissionLedgerCalculator.total(drawRows), true)
                        drawRows.sortedWith(compareBy<CommissionLedgerLine> { it.agentName }
                            .thenBy { it.customerName }).forEach { line ->
                            Row(Modifier.fillMaxWidth().padding(start = 7.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    if (showAgents) Text(line.agentName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(line.customerName, style = MaterialTheme.typography.bodySmall)
                                }
                                Text(line.amount.commissionMoney(),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.End)
                            }
                        }
                    }
                }
            }
        }
    }
}
