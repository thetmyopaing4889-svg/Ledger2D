package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.core.design.LocalLanguage
import com.myanmar.ledger2d.core.domain.NetCommissionLine
import com.myanmar.ledger2d.core.domain.NetCommissionLedger
import com.myanmar.ledger2d.core.domain.StatementRange
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.profile.ProfileKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun CommissionReviewModeControl(net: Boolean, onSwitch: () -> Unit) {
    val lang = LocalLanguage.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FinalPremiumSelectionChip(!net, { if (net) onSwitch() },
            label = { Text(lang.text("မူလကော်မရှင်", "Gross"), textAlign = TextAlign.Center) },
            modifier = Modifier.weight(1f))
        FinalPremiumSelectionChip(net, { if (!net) onSwitch() },
            label = { Text(lang.text("အသားတင်ကော်မရှင်", "Net"), textAlign = TextAlign.Center) },
            modifier = Modifier.weight(1f))
    }
}

@Composable
private fun NetReviewPanel(content: @Composable ColumnScope.() -> Unit) {
    FinalPremiumPane(contentPadding = 12.dp, itemSpacing = 8.dp,
        radius = 20.dp, elevation = 3.dp, rim = 1.dp, content = content)
}

@Composable
private fun netMoney(value: Long?): String {
    val lang = LocalLanguage.current
    return value?.let { NumberFormat.getIntegerInstance(Locale.US).format(it) +
        lang.text(" ကျပ်", " MMK") } ?: "—"
}

@Composable
private fun NetMoneyRow(label: String, amount: Long?, emphasis: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(netMoney(amount), Modifier.weight(1f), textAlign = TextAlign.End,
            fontWeight = if (emphasis) FontWeight.Black else FontWeight.SemiBold,
            color = if (amount == null) MaterialTheme.colorScheme.error else if (emphasis)
                com.myanmar.ledger2d.core.design.AppColors.PrimaryDeep else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun NetAmounts(rows: List<NetCommissionLine>) {
    val lang = LocalLanguage.current
    val totals = remember(rows) { NetCommissionLedger.totals(rows) }
    NetMoneyRow(lang.text("ရရှိကော်မရှင်", "Gross commission"), totals.gross)
    NetMoneyRow(lang.text("ပြန်ပေးကော်မရှင်", "Confirmed rebate"), totals.rebate)
    HorizontalDivider()
    NetMoneyRow(lang.text("အသားတင်ကော်မရှင်", "Net commission"), totals.net, true)
    if (totals.conflicts > 0) Text(lang.text("ပြန်စစ်ရန်", "Reconciliation required") +
        " (${totals.conflicts})", color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.labelMedium)
}

@Composable
internal fun NetCommissionReviewResults(
    vm: LedgerViewModel, rows: List<NetCommissionLine>?, agentId: Long, selectedName: String,
    range: StatementRange, draw: DrawSession?, onReselect: () -> Unit, onGross: () -> Unit,
    modifier: Modifier = Modifier,
    view: String,
    onViewChange: (String) -> Unit,
) {
    val lang = LocalLanguage.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<NetCommissionLine?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    LazyColumn(modifier.cherryFinancialBackground(), contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PremiumCompactScope(vm, CherryScopePerson(ProfileKind.AGENT, agentId, selectedName),
                null, range.start.reviewDate() + if (range.start == range.end) "" else " – " + range.end.reviewDate(),
                compactScopeSessionLabel(draw), finalPremiumFeedback(onReselect))
        }
        item { CommissionReviewModeControl(true, onGross) }
        if (rows == null) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        } else {
            item {
                NetReviewPanel {
                    Text(lang.text("ရွေးထားသောကာလ", "Selected period"),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    NetAmounts(rows)
                    Text(lang.text("မနက်အကြိမ်", "AM"), fontWeight = FontWeight.SemiBold)
                    NetAmounts(rows.filter { it.session == DrawSession.MORNING })
                    Text(lang.text("ညနေအကြိမ်", "PM"), fontWeight = FontWeight.SemiBold)
                    NetAmounts(rows.filter { it.session == DrawSession.EVENING })
                    Text(lang.text("ပြန်ပေးငွေမှတ်တမ်းသည် ငွေလက်ခံရရှိကြောင်း အထောက်အထား မဟုတ်ပါ။",
                        "Confirmed rebate is a statement amount, not proof of payment."),
                        style = MaterialTheme.typography.labelSmall)
                }
            }
            if (rows.isEmpty()) item { Text(lang.text("ကော်မရှင်စာရင်းမရှိပါ။", "No commission records.")) }
            if (agentId == -1L && rows.isNotEmpty()) item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FinalPremiumSelectionChip(view == "agents", { onViewChange("agents") },
                        label = { Text(lang.text("ဒိုင်တစ်ယောက်ချင်း", "By agent")) })
                    FinalPremiumSelectionChip(view == "combined", { onViewChange("combined") },
                        label = { Text(lang.text("အားလုံးစုစုပေါင်း", "Combined")) })
                }
            }
            if (agentId == -1L && view == "agents") {
                val groups = rows.groupBy { it.agentId }.toList().sortedBy { it.second.first().agentName }
                items(groups, key = { it.first }) { (_, lines) ->
                    NetAgentGroup(vm, lines, { pending = it }, busy)
                }
            } else {
                val dates = rows.groupBy { it.date }.toList().sortedByDescending { it.first }
                items(dates, key = { it.first.toString() }) { (date, lines) ->
                    NetDayGroup(date, lines, agentId == -1L, { pending = it }, busy)
                }
            }
        }
        message?.let { msg -> item { Text(msg, color = colors.onSurfaceVariant) } }
    }
    pending?.let { line ->
        AlertDialog(onDismissRequest = { if (!busy) pending = null },
            containerColor = finalPremiumDialogColor, tonalElevation = 0.dp,
            title = { Text(lang.text("ပြန်ပေးမှတ်တမ်း ပယ်ဖျက်မည်", "Cancel orphan rebate")) },
            text = { Text(line.customerName + " · " + line.date + " · " +
                compactScopeSessionLabel(line.session) + "\n" + netMoney(line.rebate) + "\n" +
                lang.text("မူလစာရင်းမရှိတော့ပါ။ ပြန်ပေးငွေမှတ်တမ်းကိုသာ ၀ သတ်မှတ်မည်။",
                    "The original draw entry is gone. Set only this confirmed rebate to zero?")) },
            confirmButton = {
                FinalPremiumTextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            vm.cancelOrphanCommissionRebate(line)
                            message = lang.text("မှတ်တမ်း ပြန်ညှိပြီးပါပြီ။", "Rebate reconciled.")
                            pending = null
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) {
                            message = e.message ?: lang.text("ပြန်စစ်ပါ။", "Review again.")
                            pending = null
                        } finally { busy = false }
                    }
                }) { Text(lang.text("အတည်ပြုမည်", "Confirm")) }
            }, dismissButton = {
                FinalPremiumTextButton(enabled = !busy, onClick = { pending = null }) { Text(lang.text("မလုပ်တော့ပါ", "Cancel")) }
            })
    }
}

@Composable
private fun NetAgentGroup(vm: LedgerViewModel, lines: List<NetCommissionLine>,
    onCancel: (NetCommissionLine) -> Unit, busy: Boolean) {
    val first = lines.first()
    var open by rememberSaveable(first.agentId) { mutableStateOf(false) }
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    NetReviewPanel {
        Row(Modifier.fillMaxWidth().finalPremiumPress(interaction).clickable(interactionSource = interaction,
            indication = null, onClick = finalPremiumFeedback { open = !open }), verticalAlignment = Alignment.CenterVertically) {
            CherryProfileIdentity(vm, ProfileKind.AGENT, first.agentId, first.agentName, Modifier.weight(1f),
                avatarSize = 34.dp)
            Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
        }
        NetAmounts(lines)
        if (open) lines.groupBy { it.date }.toList().sortedByDescending { it.first }.forEach { (date, rows) ->
            key(date) { NetDayGroup(date, rows, false, onCancel, busy) }
        }
    }
}

@Composable
private fun NetDayGroup(day: LocalDate, lines: List<NetCommissionLine>, showAgents: Boolean,
    onCancel: (NetCommissionLine) -> Unit, busy: Boolean) {
    val lang = LocalLanguage.current
    var open by rememberSaveable(day.toString(), showAgents) { mutableStateOf(false) }
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    OutlinedCard(Modifier.fillMaxWidth().finalPremiumGlass(CardDefaults.outlinedShape, 1.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().finalPremiumPress(interaction).clickable(interactionSource = interaction,
                indication = null, onClick = finalPremiumFeedback { open = !open }), verticalAlignment = Alignment.CenterVertically) {
                Text(day.reviewDate(), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
            }
            NetAmounts(lines)
            if (open) DrawSession.entries.forEach { session ->
                val drawRows = lines.filter { it.session == session }
                if (drawRows.isNotEmpty()) {
                    HorizontalDivider()
                    Text(compactScopeSessionLabel(session), fontWeight = FontWeight.Bold)
                    NetAmounts(drawRows)
                    drawRows.sortedWith(compareBy<NetCommissionLine> { it.agentName }.thenBy { it.customerName })
                        .forEach { line ->
                            HorizontalDivider()
                            if (showAgents) Text(line.agentName, style = MaterialTheme.typography.labelSmall)
                            Text(line.customerName, fontWeight = FontWeight.SemiBold)
                            NetAmounts(listOf(line))
                            if (line.orphan && line.requiresReconciliation) {
                                FinalPremiumTextButton(enabled = !busy, onClick = { onCancel(line) }) {
                                    Text(lang.text("ပြန်ပေးမှတ်တမ်း ပယ်ဖျက်ရန်", "Cancel orphan rebate"))
                                }
                            } else if (line.requiresReconciliation) {
                                Text(lang.text("ဖောက်သည်ငွေရှင်းတမ်းတွင် ပြန်အတည်ပြုပါ။",
                                    "Reconfirm in the customer statement."), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                }
            }
        }
    }
}
