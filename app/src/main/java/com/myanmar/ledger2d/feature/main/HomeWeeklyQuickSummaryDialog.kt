package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.myanmar.ledger2d.core.design.AppColors
import com.myanmar.ledger2d.core.design.LocalLanguage
import com.myanmar.ledger2d.core.model.DrawSession
import kotlinx.coroutines.CancellationException
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

private sealed interface WeeklySummaryLoad {
    data object Loading : WeeklySummaryLoad
    data object Error : WeeklySummaryLoad
    data class Ready(val summary: WeeklyQuickSummary) : WeeklySummaryLoad
}

/** Fixed viewport; only the customer list scrolls. Load on tap, never during Home composition. */
@Composable
internal fun HomeWeeklyQuickSummaryDialog(
    vm: LedgerViewModel, date: LocalDate, session: DrawSession, visibleWinner: String?,
    closed: Boolean, revision: Long, onDismiss: () -> Unit,
) {
    val language = LocalLanguage.current
    var load by remember(date, session, visibleWinner, revision) {
        mutableStateOf<WeeklySummaryLoad>(WeeklySummaryLoad.Loading)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(date, session, visibleWinner, revision) {
        load = try {
            WeeklySummaryLoad.Ready(vm.homeWeeklyQuickSummary(date, session, visibleWinner))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            WeeklySummaryLoad.Error
        }
    }
    val summary = (load as? WeeklySummaryLoad.Ready)?.summary
    val dialogHeight = minOf(560.dp, (LocalConfiguration.current.screenHeightDp * .78f).dp)
    val shape = RoundedCornerShape(24.dp)
    val format = remember { NumberFormat.getIntegerInstance(Locale.US) }
    fun money(value: Long?): String = value?.let { format.format(it) } ?: "—"
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.widthIn(max = 620.dp).fillMaxWidth(.96f).height(dialogHeight)
                .finalPremiumGlass(shape, 4.dp, 1.5.dp).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(date.displayDate() + " • " + language.translate(session.label),
                    Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = AppColors.Ink,
                    style = MaterialTheme.typography.titleSmall)
                Surface(shape = RoundedCornerShape(13.dp), color = AppColors.PrimaryDeep) {
                    Text(if (closed) language.text("ပိတ်", "Closed") else visibleWinner ?: "—",
                        Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        color = Color.White, fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.titleLarge)
                }
            }
            Column(Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFFFFF8FB), Color(0xFFF4D1DF))),
                    RoundedCornerShape(16.dp)).padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(language.text("စုစုပေါင်းထိုးကြေး", "Total stake"),
                    style = MaterialTheme.typography.labelMedium, color = AppColors.PrimaryDeep)
                Text(money(summary?.totalStake), fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineMedium, color = AppColors.PrimaryDeep,
                    textAlign = TextAlign.Center)
                Text("MMK", style = MaterialTheme.typography.labelSmall, color = AppColors.PrimaryDeep)
            }
            if (visibleWinner != null && summary != null && !summary.resultKnown) {
                Text(language.text("စာရင်းရလဒ် အတည်မပြုရသေးပါ", "Saved result not confirmed"),
                    style = MaterialTheme.typography.labelSmall, color = AppColors.PrimaryDeep)
            }
            WeeklySummaryTableRow(
                listOf(language.text("ထိုးသား", "Customer"), language.text("ထိုးကြေး", "Stake"),
                    language.text("ကော်မရှင်", "Comm."), language.text("ပေါက်ကြေး", "Win stake"),
                    language.text("လျော်ကြေး", "Payout")),
                header = true,
                modifier = Modifier.background(AppColors.PrimaryDeep, RoundedCornerShape(7.dp)),
            )
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (val state = load) {
                    WeeklySummaryLoad.Loading -> CircularProgressIndicator(Modifier.size(25.dp), strokeWidth = 2.dp)
                    WeeklySummaryLoad.Error -> Text(language.text("စာရင်းဖတ်မရပါ။ ပြန်ဖွင့်ကြည့်ပါ။",
                        "Could not load. Reopen to retry."), color = AppColors.PrimaryDeep,
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                    is WeeklySummaryLoad.Ready -> {
                        if (state.summary.groups.isEmpty()) {
                            Text(language.text("စာရင်းမရှိသေးပါ", "No entries"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall)
                        } else {
                            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                                state.summary.groups.forEach { group ->
                                    item(key = "agent-${group.agentId}") {
                                        Text(group.name, Modifier.fillMaxWidth()
                                            .background(Color(0xFFEFCEDC)).padding(horizontal = 6.dp, vertical = 5.dp),
                                            fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                            color = AppColors.PrimaryDeep)
                                    }
                                    itemsIndexed(group.customers, key = { _, row ->
                                        "customer-${group.agentId}-${row.customerId}"
                                    }) { index, row ->
                                        WeeklySummaryTableRow(
                                            listOf(row.name, money(row.stake), money(row.grossCommission),
                                                money(row.winningStake), money(row.payout)),
                                            header = false,
                                            winning = (row.winningStake ?: 0L) > 0L,
                                            modifier = Modifier.background(if (index % 2 == 0)
                                                Color(0xFFFFFAFC) else Color(0xFFF9EAF1)),
                                        )
                                        HorizontalDivider(color = Color(0xFFEBD5DE), thickness = .5.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            FinalPremiumSelectionButton(onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                Text(language.text("ပိတ်မည်", "Close"))
            }
        }
    }
}

@Composable
private fun WeeklySummaryTableRow(
    cells: List<String>, header: Boolean, modifier: Modifier = Modifier, winning: Boolean = false,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = if (header) 6.dp else 7.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        cells.forEachIndexed { index, value ->
            Text(value, Modifier.weight(if (index == 0) 1.15f else 1f),
                fontSize = 11.sp, lineHeight = 15.sp,
                fontWeight = if (header || index == 0 || (winning && index >= 3)) FontWeight.SemiBold
                    else FontWeight.Normal,
                textAlign = if (header) TextAlign.Center else if (index == 0) TextAlign.Start else TextAlign.End,
                color = if (header) Color.White else if (winning && index >= 3) AppColors.PrimaryDeep else AppColors.Ink,
                softWrap = true)
        }
    }
}
