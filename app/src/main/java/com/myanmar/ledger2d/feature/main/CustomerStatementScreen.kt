@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.design.*
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

private fun StatementPeriod.nameMm(): String = when (this) {
    StatementPeriod.DAY -> "ရက်"
    StatementPeriod.WEEK -> "ပတ်"
    StatementPeriod.MONTH -> "လ"
    StatementPeriod.YEAR -> "နှစ်"
    StatementPeriod.CUSTOM -> "စိတ်ကြိုက်"
}
private fun DrawSession.nameMm(): String = if (this == DrawSession.MORNING) "မနက်အကြိမ်" else "ညနေအကြိမ်"
private fun LocalDate.statementDate() = format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
private fun Long.statementMoney(): String = mmk()

/** Statement dates must not inherit the betting form's weekend-to-Monday coercion. */
@Composable
private fun StatementDateField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val display = runCatching { LocalDate.parse(value).statementDate() }.getOrElse { value }
    OutlinedTextField(
        value = display, onValueChange = {}, readOnly = true,
        modifier = modifier.fillMaxWidth(), label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(label)) },
        trailingIcon = { Cherry3DCompactSecondaryButton(onClick = { open = true }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရွေး")) } },
        singleLine = true,
        shape = premiumSelectorShape, colors = premiumSelectorColors(),
    )
    if (open) {
        val utc = java.time.ZoneOffset.UTC
        val selected = runCatching { LocalDate.parse(value).atStartOfDay(utc).toInstant().toEpochMilli() }.getOrNull()
        val picker = rememberDatePickerState(initialSelectedDateMillis = selected)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                Cherry3DCompactPrimaryButton(onClick = {
                    picker.selectedDateMillis?.let { millis ->
                        onChange(java.time.Instant.ofEpochMilli(millis).atZone(utc).toLocalDate().toString())
                    }
                    open = false
                }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရွေးမည်")) }
            },
            dismissButton = { Cherry3DCompactSecondaryButton(onClick = { open = false }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မလုပ်ပါ")) } },
        ) { DatePicker(state = picker) }
    }
}
private data class StatementDisplayGroup(val key: LocalDate, val title: String, val draws: List<StatementDraw>)

private fun displayGroups(draws: List<StatementDraw>, period: StatementPeriod, range: StatementRange): List<StatementDisplayGroup> {
    val days = ChronoUnit.DAYS.between(range.start, range.end) + 1
    val by = when (period) {
        StatementPeriod.YEAR -> "month"
        StatementPeriod.MONTH -> "week"
        StatementPeriod.CUSTOM -> if (days <= 31) "day" else if (days <= 120) "week" else "month"
        else -> "day"
    }
    return draws.groupBy { draw ->
        when (by) {
            "month" -> draw.date.withDayOfMonth(1)
            "week" -> draw.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            else -> draw.date
        }
    }.toSortedMap().map { (key, grouped) ->
        val label = when (by) {
            "month" -> key.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
            "week" -> {
                val first = if (key.isBefore(range.start)) range.start else key
                val last = if (key.plusDays(6).isAfter(range.end)) range.end else key.plusDays(6)
                "${first.statementDate()} – ${last.statementDate()}"
            }
            else -> key.statementDate()
        }
        StatementDisplayGroup(key, label, grouped)
    }
}

/** Customer-facing, read-only statement. The existing agent/commission screens are untouched. */
@Composable
fun CustomerStatementScreen(
    vm: LedgerViewModel,
    onBack: () -> Unit,
    initialAgentId: Long? = null,
    initialCustomerId: Long? = null,
) {
    val context = LocalLanguage.current
    val agents by vm.agents.collectAsStateWithLifecycle()
    val linkedCustomer by vm.customer(initialCustomerId ?: 0L).collectAsStateWithLifecycle(initialValue = null)
    var agentId by rememberSaveable { mutableLongStateOf(initialAgentId ?: context.defaultAgentId) }
    var customerId by rememberSaveable { mutableLongStateOf(initialCustomerId ?: -1L) }
    val customers by vm.customers(agentId).collectAsStateWithLifecycle(initialValue = emptyList())
    val closedDays by vm.closedDays.collectAsStateWithLifecycle()
    var period by rememberSaveable { mutableStateOf(StatementPeriod.WEEK) }
    var anchorText by rememberSaveable { mutableStateOf(context.selectedDate) }
    var startText by rememberSaveable {
        mutableStateOf(runCatching { LocalDate.parse(context.selectedDate).minusDays(6).toString() }.getOrElse { context.selectedDate })
    }
    var endText by rememberSaveable { mutableStateOf(context.selectedDate) }
    var selectedDraw by rememberSaveable { mutableStateOf("both") }
    var view by rememberSaveable { mutableStateOf("summary") }
    var search by rememberSaveable { mutableStateOf("") }
    val revision by vm.revision.collectAsStateWithLifecycle()

    // Legacy customer-profile entry points should open the same statement,
    // already scoped to their saved customer and agent.
    LaunchedEffect(linkedCustomer?.id, linkedCustomer?.agentId) {
        linkedCustomer?.let { agentId = it.agentId; customerId = it.id }
    }
    LaunchedEffect(agents, agentId) {
        if (agents.isNotEmpty() && (agentId <= 0L || agents.none { it.id == agentId })) {
            agentId = agents.firstOrNull()?.id ?: 0L
            customerId = -1L
        }
    }
    LaunchedEffect(agentId, customers, customerId) {
        if (customerId > 0 && customers.isNotEmpty() && customers.none { it.id == customerId }) customerId = -1L
    }
    val anchor = runCatching { LocalDate.parse(anchorText) }.getOrNull()
    val start = runCatching { LocalDate.parse(startText) }.getOrNull()
    val end = runCatching { LocalDate.parse(endText) }.getOrNull()
    val range = if (anchor != null && start != null && end != null)
        runCatching { StatementPeriods.range(period, anchor, start, end) }.getOrNull()
    else null
    val drawFilter = when (selectedDraw) {
        "am" -> DrawSession.MORNING
        "pm" -> DrawSession.EVENING
        else -> null
    }

    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အစီရင်ခံစာ"), onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).cherryFinancialBackground(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသား စာရင်းရှင်းတမ်း"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    PremiumScopeDropdown(
                        com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Agent ရွေးရန်"),
                        agents.firstOrNull { it.id == agentId }?.name ?: com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Agent ရွေးရန်"),
                        agents.map { it.id to it.name }, agentId,
                        avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, com.myanmar.ledger2d.core.profile.ProfileKind.AGENT, photoId, Modifier.size(32.dp)) },
                    ) { agentId = it; customerId = -1L; view = "summary"; search = "" }
                    PremiumScopeDropdown(
                        com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသား ရွေးရန်"),
                        if (customerId == -1L) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Customer အားလုံး") else customers.firstOrNull { it.id == customerId }?.name ?: com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသား ရွေးရန်"),
                        listOf(-1L to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Customer အားလုံး")) + customers.map { it.id to it.name },
                        customerId,
                        enabled = agentId > 0L,
                        avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, com.myanmar.ledger2d.core.profile.ProfileKind.CUSTOMER, photoId, Modifier.size(32.dp)) },
                    ) { customerId = it; search = "" }
                }
            }
            item {
                OutlinedCard(shape = premiumSelectorShape, colors = CardDefaults.outlinedCardColors(containerColor = androidx.compose.ui.graphics.Color(0xEBFFFFFF)), border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color.White)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကြည့်ရှုမည့်ကာလ"), fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatementPeriod.entries.forEach { option ->
                                PremiumSelectionChip(period == option, { period = option }, label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(option.nameMm())) })
                            }
                        }
                        if (period == StatementPeriod.CUSTOM) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatementDateField(startText, { startText = it }, "စရက်", Modifier.weight(1f))
                                StatementDateField(endText, { endText = it }, "ဆုံးရက်", Modifier.weight(1f))
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Cherry3DIconButton(onClick = {
                                    if (anchor != null) anchorText = StatementPeriods.move(period, anchor, -1).toString()
                                }) { Icon(Icons.Default.ChevronLeft, "ယခင်ကာလ") }
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        if (range == null) "ရက်စွဲမှားနေသည်"
                                        else if (range.start == range.end) range.start.statementDate()
                                        else "${range.start.statementDate()} – ${range.end.statementDate()}",
                                        textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                Cherry3DIconButton(onClick = {
                                    if (anchor != null) anchorText = StatementPeriods.move(period, anchor, 1).toString()
                                }) { Icon(Icons.Default.ChevronRight, "နောက်ကာလ") }
                            }
                            StatementDateField(anchorText, { anchorText = it }, "ရက်စွဲရွေးရန်")
                        }
                        if (range == null) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စရက်၊ ဆုံးရက်နှင့် ရက်စွဲကို ပြန်စစ်ပါ"), color = MaterialTheme.colorScheme.error)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကြည့်မည့်အကြိမ်"), style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("both" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("နှစ်ကြိမ်လုံး"), "am" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မနက်အကြိမ်"), "pm" to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ညနေအကြိမ်")).forEach { (id, label) ->
                                PremiumSelectionChip(selectedDraw == id, { selectedDraw = id }, label = { Text(label) })
                            }
                        }
                    }
                }
            }
            if (agentId <= 0L || range == null) {
                item { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Agent နှင့် မှန်ကန်သော ရက်စွဲကို ရွေးပါ"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                // Recreate the producer when the selection changes: old customer's totals
                // cannot flash under the new customer's name while a query is running.
                item {
                    key(agentId, customerId, range, drawFilter) {
                        val report by produceState<CustomerStatement?>(null, agentId, customerId, range, drawFilter, revision) {
                            value = null
                            value = vm.customerStatement(agentId, customerId, range, drawFilter)
                        }
                        if (report == null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းတွက်နေသည်…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            CustomerStatementContent(vm, report!!, customers, customerId, period, range, view, { view = it }, search, { search = it }, closedDays.map { it.date }.toSet())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementMoneyLine(label: String, amount: Long, strong: Boolean = false, positiveGood: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
        Text(
            (if (positiveGood && amount > 0) "+" else "") + amount.statementMoney(),
            fontWeight = if (strong) FontWeight.Bold else FontWeight.Medium,
            color = if (positiveGood) {
                if (amount < 0) MaterialTheme.colorScheme.error else AppColors.Success
            } else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun StatementTotalCard(t: StatementTotals, title: String, customerCount: Int? = null, distinctDraws: Pair<Int, Int>? = null) {
    val present = distinctDraws?.first ?: t.drawsWithBets
    val completed = distinctDraws?.second ?: t.completedDraws
    val waiting = present - completed
    CherryFinancialPanel {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (customerCount != null) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("စာရင်းရှိသော ထိုးသား ${customerCount} ယောက်", "Customers with entries: ${customerCount}"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            StatementMoneyLine("စုစုပေါင်းထိုးကြေး", t.totalBet, true)
            StatementMoneyLine("ရလဒ်ထွက်ပြီးသော အကြိမ်များ၏ ထိုးကြေး", t.completedBet)
            if (t.completedDraws > 0) {
                StatementMoneyLine("ပေါက်ကြေး (ရလဒ်ရပြီး)", t.winningStake, true)
                StatementMoneyLine("ပြန်လျော်ငွေ (ရလဒ်ရပြီး)", t.payout, true)
            } else if (t.awaitingDraws > 0) {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ကြေးနှင့် ပြန်လျော်ငွေ — ရလဒ်မရသေး"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အကြိမ်/ထိုးသားအလိုက် ထိုးကွက်ပေါင်း ${t.slots} ကွက်", "Bets by draw/customer: ${t.slots}"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider()
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသား အနိုင်/အရှုံး (ရလဒ်ထွက်ပြီးသော အကြိမ်များအတွက်)"), style = MaterialTheme.typography.labelMedium)
            if (t.completedDraws > 0) StatementMoneyLine("စုစုပေါင်း", t.customerWinLoss, strong = true, positiveGood = true)
            else Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(if (t.awaitingDraws > 0) "ရလဒ်မရသေး၍ အနိုင်/အရှုံး မတွက်ရသေးပါ" else "ထိုးစာရင်းမရှိပါ"),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "စာရင်းရှိသော အကြိမ် ${present} ခု • ရလဒ်ရပြီး ${completed} ခု • ရလဒ်မရသေး ${waiting} ခု",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            if (!t.isComplete) {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("သတိပြုရန် — အနိုင်/အရှုံးမှာ ရလဒ်ရပြီးသား အကြိမ်များအတွက်သာဖြစ်ပြီး ကျန်အကြိမ်များ မပါသေးပါ။"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StatementDrawCard(draws: List<StatementDraw>) {
    if (draws.isEmpty()) return
    val first = draws.first()
    val totals = CustomerStatementCalculator.totals(draws)
    val winner = first.winner
    val payoutRates = draws.flatMap { it.payoutRates }.toSet()
    OutlinedCard(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(first.session.nameMm()), fontWeight = FontWeight.Bold)
                Text(if (winner == null) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရလဒ်မရသေး") else com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ပေါက်ဂဏန်း $winner", "Winning digit: $winner"),
                    color = if (winner == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium)
            }
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ထိုးကွက်ပေါင်း ${totals.slots} ကွက်", "Total bets: ${totals.slots}"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            StatementMoneyLine("ထိုးကြေး", totals.totalBet)
            if (winner == null) {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ကြေး၊ ပြန်လျော်ငွေ၊ အနိုင်/အရှုံးကို ရလဒ်ရမှ တွက်မည်။"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            } else {
                StatementMoneyLine("ပေါက်ကြေး", totals.winningStake)
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("လျော်ကြေးအဆ: ") + when {
                    payoutRates.isEmpty() -> "—"
                    payoutRates.size == 1 -> "${payoutRates.first()} ဆ"
                    else -> payoutRates.sorted().joinToString(" / ") { "$it ဆ" }
                }, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                StatementMoneyLine("ပြန်လျော်ငွေ", totals.payout, true)
                HorizontalDivider()
                StatementMoneyLine("ထိုးသား အနိုင်/အရှုံး", totals.customerWinLoss, true, true)
            }
        }
    }
}

@Composable
private fun StatementGroupRows(group: StatementDisplayGroup) {
    val byDate = group.draws.groupBy { it.date }.toSortedMap()
    var openDay by remember(group.key) { mutableStateOf<LocalDate?>(null) }
    if (byDate.size == 1) {
        byDate.values.first().groupBy { it.session }.toSortedMap(compareBy { it.ordinal }).values.forEach { StatementDrawCard(it) }
    } else {
        byDate.forEach { (date, draws) ->
            val t = CustomerStatementCalculator.totals(draws)
            val waiting = statementDrawCounts(draws).awaiting
            OutlinedCard(onClick = { openDay = if (openDay == date) null else date }) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(date.statementDate(), fontWeight = FontWeight.Medium)
                        Icon(if (openDay == date) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                    }
                    StatementMoneyLine("ထိုးကြေး", t.totalBet)
                    if (waiting == 0) StatementMoneyLine("ထိုးသား အနိုင်/အရှုံး", t.customerWinLoss, positiveGood = true)
                    else Text(
                        if (t.completedDraws > 0) "ရလဒ်မရသေး ${waiting} ကြိမ် • ရပြီးသားအနိုင်/အရှုံး ${t.customerWinLoss.statementMoney()}"
                        else "ရလဒ်မရသေး ${waiting} ကြိမ် • အနိုင်/အရှုံး မတွက်ရသေး",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                    if (openDay == date) {
                        draws.groupBy { it.session }.toSortedMap(compareBy { it.ordinal }).values.forEach { StatementDrawCard(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementBucketList(groups: List<StatementDisplayGroup>) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    groups.forEach { group ->
        val id = group.key.toString()
        val totals = CustomerStatementCalculator.totals(group.draws)
        val unfinishedDrawCount = statementDrawCounts(group.draws).awaiting
        OutlinedCard(onClick = { expanded = if (expanded == id) null else id }) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(group.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(if (expanded == id) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                }
                StatementMoneyLine("ထိုးကြေး", totals.totalBet)
                if (unfinishedDrawCount == 0) StatementMoneyLine("ထိုးသား အနိုင်/အရှုံး", totals.customerWinLoss, positiveGood = true)
                else Text(
                    if (totals.completedDraws > 0) "ရလဒ်မရသေး ${unfinishedDrawCount} ကြိမ် • ရပြီးသားအကြိမ်များ၏ အနိုင်/အရှုံး ${totals.customerWinLoss.statementMoney()}"
                    else "ရလဒ်မရသေး ${unfinishedDrawCount} ကြိမ် • အနိုင်/အရှုံး မတွက်ရသေး",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                )
                if (expanded == id) {
                    if (totals.completedDraws > 0) {
                        StatementMoneyLine("ပေါက်ကြေး (ရလဒ်ရပြီး)", totals.winningStake)
                        StatementMoneyLine("ပြန်လျော်ငွေ (ရလဒ်ရပြီး)", totals.payout)
                    } else Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ကြေးနှင့် ပြန်လျော်ငွေ — ရလဒ်မရသေး"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    StatementGroupRows(group)
                }
            }
        }
    }
}

@Composable
private fun CustomerStatementContent(
    vm: LedgerViewModel,
    report: CustomerStatement,
    customers: List<CustomerEntity>,
    selectedCustomerId: Long,
    period: StatementPeriod,
    range: StatementRange,
    view: String,
    onView: (String) -> Unit,
    search: String,
    onSearch: (String) -> Unit,
    closedDates: Set<LocalDate>,
) {
    val all = selectedCustomerId == -1L
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val counts = statementDrawCounts(report.draws)
        val distinctCounts = if (all) counts.jobs to counts.completed else null
        StatementTotalCard(
            report.totals,
            if (all) "Customer အားလုံး — စုစုပေါင်းစာရင်း" else "ထိုးသား၏ စုစုပေါင်းစာရင်း",
            if (all) report.customers.size else null,
            distinctCounts,
        )
        if (report.draws.isEmpty()) {
            Text(
                if (period == StatementPeriod.DAY && range.start in closedDates) "ရွေးထားသောနေ့သည် ပိတ်ရက်ဖြစ်သည်။ ထိုးစာရင်းမရှိပါ။"
                else "ရွေးထားသောကာလအတွက် ထိုးစာရင်းမရှိပါ",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (all) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Cherry3DSelectionChip(view == "summary", { onView("summary") }, label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကာလအလိုက် စုစုပေါင်း")) })
                    Cherry3DSelectionChip(view == "customers", { onView("customers") }, label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသားတစ်ယောက်ချင်း")) })
                }
            }
            if (all && view == "customers") {
                OutlinedTextField(
                    value = search, onValueChange = onSearch,
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသားအမည် ရှာရန်")) },
                )
                var expandedCustomer by rememberSaveable { mutableLongStateOf(0L) }
                val people = customers.filter { report.customers.containsKey(it.id) && it.name.contains(search, ignoreCase = true) }
                if (people.isEmpty()) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကိုက်ညီသော ထိုးသားမရှိပါ"))
                people.forEach { customer ->
                    val totals = report.customers[customer.id] ?: return@forEach
                    val expanded = expandedCustomer == customer.id
                    OutlinedCard(onClick = { expandedCustomer = if (expanded) 0L else customer.id }) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CherryProfileIdentity(vm,com.myanmar.ledger2d.core.profile.ProfileKind.CUSTOMER,customer.id,customer.name,Modifier.weight(1f),avatarSize=32.dp)
                                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                            }
                            StatementMoneyLine("ထိုးကြေး", totals.totalBet)
                            if (totals.completedDraws > 0) {
                                StatementMoneyLine("ပေါက်ကြေး (ရလဒ်ရပြီး)", totals.winningStake)
                                StatementMoneyLine("ပြန်လျော်ငွေ (ရလဒ်ရပြီး)", totals.payout)
                            } else Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ကြေးနှင့် ပြန်လျော်ငွေ — ရလဒ်မရသေး"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (totals.awaitingDraws == 0) StatementMoneyLine("ထိုးသား အနိုင်/အရှုံး", totals.customerWinLoss, true, true)
                            else Text(
                                if (totals.completedDraws > 0) "ရလဒ်မရသေး ${totals.awaitingDraws} ကြိမ် • ရပြီးသားအနိုင်/အရှုံး ${totals.customerWinLoss.statementMoney()}"
                                else "ရလဒ်မရသေး ${totals.awaitingDraws} ကြိမ် • အနိုင်/အရှုံး မတွက်ရသေး",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (expanded) {
                                HorizontalDivider()
                                val groups = displayGroups(report.draws.filter { it.customerId == customer.id }, period, range)
                                StatementBucketList(groups)
                            }
                        }
                    }
                }
                if (people.isNotEmpty()) {
                    val visibleIds = people.map { it.id }.toSet()
                    val shown = CustomerStatementCalculator.totals(report.draws.filter { it.customerId in visibleIds })
                    OutlinedCard {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဖော်ပြထားသော ထိုးသားများ၏ အောက်ဆုံးစုစုပေါင်း"), fontWeight = FontWeight.Bold)
                            StatementMoneyLine("ထိုးကြေး", shown.totalBet, true)
                            if (shown.completedDraws > 0) {
                                StatementMoneyLine("ပေါက်ကြေး (ရလဒ်ရပြီး)", shown.winningStake)
                                StatementMoneyLine("ပြန်လျော်ငွေ (ရလဒ်ရပြီး)", shown.payout, true)
                            } else Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ကြေးနှင့် ပြန်လျော်ငွေ — ရလဒ်မရသေး"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (shown.awaitingDraws == 0) StatementMoneyLine("ထိုးသား အနိုင်/အရှုံး", shown.customerWinLoss, true, true)
                            else Text(
                                if (shown.completedDraws > 0) "ရလဒ်မရသေးသော အကြိမ်များ မပါဝင်သည့် အနိုင်/အရှုံး: ${shown.customerWinLoss.statementMoney()}"
                                else "ရလဒ်မရသေး၍ အနိုင်/အရှုံး မတွက်ရသေးပါ",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                            )
                            if (search.isNotBlank()) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အမည်ရှာဖွေမှုနှင့် ကိုက်ညီသော ထိုးသားများကိုသာ ပေါင်းထားသည်။"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကာလအလိုက် စာရင်းအသေးစိတ်"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val groups = displayGroups(report.draws, period, range)
                StatementBucketList(groups)
            }
        }
    }
}
