@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.feature.cherryai.CherryPage
import com.myanmar.ledger2d.feature.cherryai.CherryScreen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myanmar.ledger2d.core.database.DigitCommissionRow
import com.myanmar.ledger2d.core.design.LocalLanguage
import com.myanmar.ledger2d.core.design.AppColors
import com.myanmar.ledger2d.core.domain.DigitViewFilter
import com.myanmar.ledger2d.core.domain.DigitViewSort
import com.myanmar.ledger2d.core.domain.DigitViewSelector
import com.myanmar.ledger2d.core.domain.AgentDigitGroup
import com.myanmar.ledger2d.core.domain.AgentDigitLine
import com.myanmar.ledger2d.core.domain.AgentDigitTotalsAggregator
import com.myanmar.ledger2d.core.model.DrawSession
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

private fun Long.digitMoney() = NumberFormat.getIntegerInstance(Locale.US).format(this)

/**
 * Remember which draw and agent selection produced the visible rows.
 * Without this key, the previous draw's totals can briefly appear under a
 * newly selected date or session while Room emits its first new value.
 */
private data class DigitTotalsContext(
    val date: LocalDate?,
    val session: DrawSession,
    val selectedAgent: Long,
    val agentNames: List<Pair<Long, String>>,
)
private data class LoadedDigitTotals(
    val context: DigitTotalsContext,
    val groups: List<AgentDigitGroup>,
)

@Composable
fun AgentDigitTotalsWorkspace(
    vm: LedgerViewModel,
    onBack: () -> Unit,
    initialAgentId: Long? = null,
) {
    val language = LocalLanguage.current
    val agents by vm.agents.collectAsStateWithLifecycle()
    var selectedAgent by rememberSaveable(initialAgentId) {
        mutableLongStateOf(initialAgentId ?: language.defaultAgentId.takeIf { it > 0 } ?: -1L)
    }
    var dateText by rememberSaveable { mutableStateOf(language.selectedDate) }
    var session by rememberSaveable { mutableStateOf(language.selectedSession) }
    var allView by rememberSaveable { mutableStateOf("perAgent") }
    var resultPage by rememberSaveable { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = resultPage) { resultPage = false }
    val pageScroll = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(resultPage) { pageScroll.scrollToItem(0) }

    LaunchedEffect(language.selectedDate, language.selectedSession) {
        dateText = language.selectedDate
        session = language.selectedSession
    }
    LaunchedEffect(selectedAgent, agents) {
        if (agents.isNotEmpty() && selectedAgent > 0 && agents.none { it.id == selectedAgent }) {
            selectedAgent = -1L
        }
    }

    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    // One selected agent subscribes to ONE Room flow. "All agents" combines
    // independently recorded agent flows; it never de-duplicates forwarded bets.
    // The context key prevents old draw values from showing under a new header.
    val context = DigitTotalsContext(
        date, session, selectedAgent, agents.map { it.id to it.name },
    )
    val loaded by produceState<LoadedDigitTotals?>(null, context) {
        value = null
        val selectedAgents = if (selectedAgent == -1L) agents
            else agents.filter { it.id == selectedAgent }
        if (date == null || selectedAgents.isEmpty()) {
            value = LoadedDigitTotals(context, emptyList())
        } else {
            val sources = selectedAgents.map { vm.agentTotalsWithCommission(it.id, date, session) }
            combine(sources) { allRows: Array<List<DigitCommissionRow>> ->
                selectedAgents.mapIndexed { index, agent ->
                    AgentDigitGroup(
                        agentId = agent.id,
                        agentName = agent.name,
                        digits = allRows[index].map {
                            AgentDigitLine(it.digit, it.amount, it.commission)
                        },
                    )
                }
            }.collect { value = LoadedDigitTotals(context, it) }
        }
    }
    val groups = if (loaded?.context == context) loaded?.groups else null
    val selectedName = if (selectedAgent == -1L) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်အားလုံး")
        else agents.firstOrNull { it.id == selectedAgent }?.name ?: "ဒိုင်ရွေးရန်"
    val activeGroups = groups?.filter { it.digits.isNotEmpty() }
    val combined = remember(groups) {
        groups?.let { AgentDigitTotalsAggregator.combine(it) }
    }

    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အကွက်စုစုပေါင်း"), { if (resultPage) resultPage = false else onBack() }, includeQuickEntryFab = false,
        cherryPage=CherryPage(CherryScreen.Total,selectedAgent,date=date,session=session)) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).cherryFinancialBackground(),
            state = pageScroll,
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!resultPage) {
            item {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်နှင့် အကြိမ်ရွေးရန်"), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
                PremiumScopeDropdown(
                    "ဒိုင်ရွေးရန်", selectedName,
                    listOf(-1L to com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်အားလုံး")) + agents.map { it.id to it.name },
                    selectedAgent,
                        avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, com.myanmar.ledger2d.core.profile.ProfileKind.AGENT, photoId, Modifier.size(32.dp)) },
                ) { selectedAgent = it }
                Spacer(Modifier.height(8.dp))
                PremiumDateInput(dateText, {
                    dateText = it
                    language.setDate(it)
                }, "ရက်စွဲ")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    DrawSession.entries.forEach { draw ->
                        PremiumSelectionChip(session == draw, {
                            session = draw
                            language.setSession(draw)
                        }, label = { Text(draw.label) })
                    }
                }
            }
            item {
                PremiumSelectionButton(
                    onClick = { resultPage = true },
                    enabled = date != null && agents.isNotEmpty() &&
                        (selectedAgent == -1L || agents.any { it.id == selectedAgent }),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(language.text("ဆက်သွားရန်", "Continue")) }
            }
            } else {
                item {
                    PremiumCompactScope(
                        vm = vm,
                        agent = CherryScopePerson(com.myanmar.ledger2d.core.profile.ProfileKind.AGENT, selectedAgent, selectedName),
                        customer = null,
                        dateText = date?.reviewDate() ?: dateText,
                        sessionLabel = compactScopeSessionLabel(session),
                        onReselect = { resultPage = false },
                    )
                }
            if (date == null) {
                item { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရက်စွဲ မှန်ကန်စွာရွေးပါ"), color = MaterialTheme.colorScheme.error) }
            } else if (agents.isEmpty()) {
                item { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်မရှိသေးပါ။ ဒိုင်အသစ်ထည့်ပြီးမှ စာရင်းကြည့်နိုင်မယ်။")) }
            } else if (groups == null) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else if (selectedAgent > 0 && agents.none { it.id == selectedAgent }) {
                item { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်ရွေးချယ်မှုကို ပြန်စစ်ပါ")) }
            } else {
                item {
                    DigitTotalsSummary(
                        combined.orEmpty(),
                        title = if (selectedAgent == -1L) "ဒိုင်အားလုံး စာရင်းချုပ်" else "ဒိုင်စာရင်းချုပ်",
                    )
                }
                if (selectedAgent == -1L) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PremiumSelectionChip(allView == "perAgent", { allView = "perAgent" },
                                label = { Text(language.translate("ဒိုင်အလိုက်")) }, modifier = Modifier.weight(1f))
                            PremiumSelectionChip(allView == "combined", { allView = "combined" },
                                label = { Text(language.translate("အားလုံးပေါင်း")) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (selectedAgent == -1L && allView == "perAgent") {
                    if (activeGroups.isNullOrEmpty()) {
                        item { Text(language.translate("ဒီရက်/အကြိမ်အတွက် ထိုးစာရင်းမရှိသေးပါ။")) }
                    } else {
                        item {
                            Text(language.text("ဒိုင်အလိုက် ဂဏန်းစုစုပေါင်း (${activeGroups.orEmpty().size} ဒိုင်)", "Digit totals by agent (${activeGroups.orEmpty().size})"),
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        items(activeGroups.orEmpty(), key = { it.agentId }) { group ->
                            DigitTotalsAgentCard(vm, group)
                        }
                    }
                } else {
                    item {
                        if (combined.isNullOrEmpty()) Text(language.translate("ဒီရက်/အကြိမ်အတွက် ထိုးစာရင်းမရှိသေးပါ။"))
                        AgentDigitGrid(combined.orEmpty())
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun DigitTotalsAgentCard(vm: LedgerViewModel, group: AgentDigitGroup) {
    var expanded by rememberSaveable(group.agentId) { mutableStateOf(false) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(color = Color.Transparent, onClick = { expanded = !expanded }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        CherryProfileIdentity(vm,com.myanmar.ledger2d.core.profile.ProfileKind.AGENT,group.agentId,group.agentName,Modifier.fillMaxWidth(),avatarSize=30.dp)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ဂဏန်း ${group.digits.size} ကွက် • ထိုးကြေး ${group.totalStake.digitMoney()} ကျပ်", "Digits: ${group.digits.size} • Stake: ${group.totalStake.digitMoney()} MMK"),
                            style = MaterialTheme.typography.bodySmall)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("Net ကော်မရှင် ${group.totalNetCommission.digitMoney()} ကျပ်", "Net commission: ${group.totalNetCommission.digitMoney()} MMK"),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.Success)
                    }
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "အသေးစိတ်ပိတ်ရန်" else "အသေးစိတ်ကြည့်ရန်")
                }
            }
            if (expanded) AgentDigitGrid(group.digits)
        }
    }
}

@Composable
private fun DigitTotalsSummary(rows: List<AgentDigitLine>, title: String) {
    val stake = rows.fold(0L) { sum, row -> Math.addExact(sum, row.stake) }
    val commission = rows.fold(0L) { sum, row -> Math.addExact(sum, row.netCommission) }
    val language = LocalLanguage.current
    var showInfo by remember { mutableStateOf(false) }
    CherryFinancialPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(language.translate(title), Modifier.weight(1f), fontWeight = FontWeight.Bold, color = AppColors.PrimaryDeep)
            Cherry3DIconButton(onClick = { showInfo = true }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Info, contentDescription = language.text("အချက်အလက်", "Information"), tint = AppColors.PrimaryDeep)
            }
        }
        DigitTotalsSummaryLine("စုစုပေါင်းထိုးကြေး", "${stake.digitMoney()} ကျပ်", AppColors.PrimaryDeep)
        DigitTotalsSummaryLine("Net ကော်မရှင်", "${commission.digitMoney()} ကျပ်", AppColors.Success)
        DigitTotalsSummaryLine("ရှိသောဂဏန်း", "${rows.count { it.stake > 0L }} ကွက်")
    }
    if (showInfo) {
        AlertDialog(onDismissRequest = { showInfo = false },
            title = { Text(language.text("စာရင်းအချက်အလက်", "About these totals")) },
            text = { Text(language.text(
                "ကော်မရှင်သည် App ထဲက သိမ်းထားသော Net Commission ဖြစ်ပြီး ဒိုင်ဆီ အမှန်တကယ်ပေး/ရမယ့်ငွေ မဟုတ်ပါ။" +
                    if (title == "ဒိုင်အားလုံး စာရင်းချုပ်") "\n\nSelf နှင့် အခြားဒိုင်အောက် ပြန်သွင်းထားသောစာရင်းများ ပါနိုင်သည်။ မူလရောင်းအားအမှန်ဟု မယူဆပါနှင့်။" else "",
                "Commission is the saved net commission, not the amount payable to or receivable from an agent." +
                    if (title == "ဒိုင်အားလုံး စာရင်းချုပ်") "\n\nAll-agent totals include Self and forwarded records; they are not de-duplicated sales." else ""
            )) },
            confirmButton = { Cherry3DCompactPrimaryButton(onClick = { showInfo = false }) { Text(language.translate("ပိတ်မည်")) } })
    }
}

@Composable
private fun DigitTotalsSummaryLine(label: String, amount: String, color: Color = AppColors.Ink) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(LocalLanguage.current.translate(label), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(amount, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End, color = color)
    }
}

/** Display-only projection: never reallocate or recalculate commission. */
internal fun agentDigitGridRows(
    rows: List<AgentDigitLine>,
    filter: DigitViewFilter,
    sort: DigitViewSort,
    search: String,
): List<AgentDigitLine> {
    val byDigit = rows.associateBy { it.digit }
    return DigitViewSelector.select(rows.associate { it.digit to it.stake }, filter, sort, search)
        .map { byDigit[it.digit] ?: AgentDigitLine(it.digit, 0L, 0L) }
}

internal fun agentDigitAmountParts(row: AgentDigitLine): Pair<String, String>? =
    if (row.stake == 0L) null else row.stake.digitMoney() to "(${row.netCommission.digitMoney()})"

private fun agentDigitAmountText(row: AgentDigitLine): AnnotatedString = buildAnnotatedString {
    agentDigitAmountParts(row)?.let { (stake, commission) ->
        withStyle(SpanStyle(color = AppColors.PrimaryDeep, fontWeight = FontWeight.Bold)) { append(stake) }
        append(" ")
        withStyle(SpanStyle(color = AppColors.Success, fontWeight = FontWeight.Medium)) { append(commission) }
    }
}

/** All three agent scopes share this component; customer UI is intentionally unchanged. */
@Composable
internal fun AgentDigitGrid(rows: List<AgentDigitLine>) {
    val language = LocalLanguage.current
    var filter by rememberSaveable { mutableStateOf(DigitViewFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(DigitViewSort.STAKE_DESC) }
    var search by rememberSaveable { mutableStateOf("") }
    val staked = rows.count { it.stake > 0L }
    val visible = remember(rows, filter, sort, search) { agentDigitGridRows(rows, filter, sort, search) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            AgentDigitFilterCard(language.translate("ထိုးကြေးရှိ"), staked, filter == DigitViewFilter.STAKED,
                Modifier.weight(1f)) { filter = DigitViewFilter.STAKED }
            AgentDigitFilterCard(language.translate("ထိုးကြေးလွတ်"), 100 - staked, filter == DigitViewFilter.EMPTY,
                Modifier.weight(1f)) { filter = DigitViewFilter.EMPTY }
            AgentDigitFilterCard(language.translate("အားလုံး"), 100, filter == DigitViewFilter.ALL,
                Modifier.weight(1f)) { filter = DigitViewFilter.ALL }
        }
        OutlinedTextField(value = search, onValueChange = { search = DigitViewSelector.normalizeSearch(it) },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(language.translate("ဂဏန်းရှာရန် (3 သို့မဟုတ် 33)"), style = MaterialTheme.typography.bodySmall) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = { if (search.isNotEmpty()) Cherry3DIconButton(onClick = { search = "" }) {
                Icon(Icons.Default.Close, contentDescription = language.translate("ရှာဖွေမှုရှင်းရန်"))
            } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = premiumSelectorShape, colors = premiumSelectorColors())
        if (filter == DigitViewFilter.STAKED) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PremiumSelectionChip(sort == DigitViewSort.STAKE_DESC, { sort = DigitViewSort.STAKE_DESC },
                    label = { Text(language.translate("ငွေအများ → အနည်း")) })
                PremiumSelectionChip(sort == DigitViewSort.STAKE_ASC, { sort = DigitViewSort.STAKE_ASC },
                    label = { Text(language.translate("ငွေအနည်း → အများ")) })
                PremiumSelectionChip(sort == DigitViewSort.NUMBER, { sort = DigitViewSort.NUMBER },
                    label = { Text(language.translate("ဂဏန်းအစဉ်")) })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(buildAnnotatedString {
                withStyle(SpanStyle(color = AppColors.PrimaryDeep)) { append(language.translate("ထိုးကြေး")) }
                append(" ")
                withStyle(SpanStyle(color = AppColors.Success)) { append("(" + language.translate("Net ကော်မရှင်") + ")") }
            }, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(language.text("${visible.size} ကွက်", "${visible.size} digits"), style = MaterialTheme.typography.labelSmall, color = AppColors.Ink)
        }
        if (visible.isEmpty()) {
            Text(language.translate("ရွေးထားသော View နှင့် ကိုက်ညီသည့်ဂဏန်း မရှိပါ။"),
                Modifier.fillMaxWidth().padding(12.dp), textAlign = TextAlign.Center)
        } else {
            AgentDigitGridCells(visible)
        }
    }
}

@Composable
private fun AgentDigitFilterCard(label: String, count: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (selected) Color.White else AppColors.PrimaryDeep
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.small,
        color = if (selected) AppColors.PrimaryDeep else Color.White,
        border = BorderStroke(1.dp, AppColors.PrimaryDeep.copy(alpha = .35f))) {
        Column(Modifier.padding(horizontal = 3.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count.toString(), fontWeight = FontWeight.Black, color = ink, style = MaterialTheme.typography.titleMedium)
            Text(label, color = ink, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
private fun AgentDigitGridCells(rows: List<AgentDigitLine>) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val requiredWidth = rows.maxOf { row ->
            measurer.measure(agentDigitAmountText(row), style = style, softWrap = false, maxLines = 1).size.width
        }
        val minimum = with(density) { requiredWidth.toDp() } + 8.dp
        val columns = (5 downTo 1).firstOrNull { count ->
            (maxWidth - 4.dp * (count - 1)) / count >= minimum
        } ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            rows.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { item ->
                        val hasStake = item.stake > 0L
                        Surface(
                            modifier = Modifier.weight(1f).cherryDigitGlass(
                                base = if (hasStake) Color.White else Color(0xFFF0E9EC),
                                edge = if (hasStake) AppColors.Primary.copy(alpha = .65f) else Color(0xFFD8CCD1),
                                raised = hasStake,
                            ),
                            shape = cherryDigitGlassShape,
                            color = Color.Transparent,
                        ) {
                            Column(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 3.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(item.digit, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black,
                                    color = if (hasStake) AppColors.Ink else Color(0xFF82747B))
                                if (hasStake) Text(agentDigitAmountText(item), style = style,
                                    textAlign = TextAlign.Center, softWrap = false, maxLines = 1,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
