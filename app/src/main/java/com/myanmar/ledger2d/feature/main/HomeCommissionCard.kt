package com.myanmar.ledger2d.feature.main

import android.animation.ValueAnimator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.myanmar.ledger2d.core.domain.HomeNetCommissionOverview
import com.myanmar.ledger2d.core.domain.NetCommissionLedger
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myanmar.ledger2d.core.design.AppColors
import com.myanmar.ledger2d.core.domain.CommissionLedgerCalculator
import com.myanmar.ledger2d.core.domain.DeviceCalendar
import java.text.NumberFormat
import java.time.DayOfWeek
import java.util.Locale

private fun Long.cardAmount() = NumberFormat.getIntegerInstance(Locale.US).format(this)

/**
 * Preserve the familiar compact card at ordinary amounts. Switch only when a
 * value may not fit into a two-column card; never abbreviate monetary values.
 */
internal fun homeCommissionNeedsWideRows(
    morning: Long, evening: Long, todayTotal: Long, toDateTotal: Long,
): Boolean = listOf(morning, evening, todayTotal).any { it.cardAmount().length > 10 } ||
    toDateTotal.cardAmount().length > 9

/** Optional wrap points after thousands separators. All digits remain visible. */
internal fun homeCommissionWrapNumber(amount: Long): String =
    amount.cardAmount().replace(",", ",\u200B")


/**
 * Home-only commission presentation; saved snapshot totals and detail reports
 * remain unchanged. Two columns keep the four sums legible without a tall card.
 */
@Composable
internal fun HomeCommissionCard(
    vm: LedgerViewModel,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = DeviceCalendar.today()
    val ledger = remember(today) { vm.commissionLedger(today) }
    val lines by ledger.collectAsStateWithLifecycle(initialValue = emptyList())
    val netLedger = remember(today) { vm.netCommissionLedger(today) }
    val netRows: List<com.myanmar.ledger2d.core.domain.NetCommissionLine>? by
        netLedger.collectAsStateWithLifecycle(initialValue = null)
    val closedDays by vm.closedDays.collectAsStateWithLifecycle()
    val totals = remember(lines, today) { CommissionLedgerCalculator.overview(lines, today) }
    val gross = HomeNetCommissionOverview(totals.morning, totals.evening, totals.todayTotal, totals.toDateTotal)
    val net = remember(netRows, today) { netRows?.let { NetCommissionLedger.overview(it, today) } }
    val wide = homeCommissionNeedsWideRows(totals.morning, totals.evening, totals.todayTotal, totals.toDateTotal) ||
        homeCommissionNeedsWideRows(net?.morning ?: 0L, net?.evening ?: 0L, net?.todayTotal ?: 0L, net?.toDateTotal ?: 0L)
    val isClosed = today.dayOfWeek == DayOfWeek.SATURDAY ||
        today.dayOfWeek == DayOfWeek.SUNDAY || closedDays.any { it.date == today }

    val selectedNet by vm.homeCommissionNetMode.collectAsStateWithLifecycle()
    HomeCommissionPager(gross, net, wide, isClosed,
        selectedNet = selectedNet,
        onModeSelected = vm::selectHomeCommissionNetMode,
        onDetails = onDetails, modifier = modifier)
}

/** Both pages are measured together, with one common compact/wide policy.
 * No timed paging, extra indicator row, or animation-driven ledger writes.
 */
@Composable
internal fun HomeCommissionPager(
    gross: HomeNetCommissionOverview,
    net: HomeNetCommissionOverview?,
    wide: Boolean,
    isClosed: Boolean,
    selectedNet: Boolean,
    onModeSelected: (Boolean) -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(initialPage = if (selectedNet) 1 else 0) { 2 }
    val latestMode by rememberUpdatedState(selectedNet)
    val latestSelect by rememberUpdatedState(onModeSelected)
    val latestDetails by rememberUpdatedState(onDetails)
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = remember { ValueAnimator.areAnimatorsEnabled() }
    val scale by animateFloatAsState(
        targetValue = if (motion && pressed && !pagerState.isScrollInProgress) .98f else 1f,
        animationSpec = tween(130), label = "commissionPress",
    )
    LaunchedEffect(pagerState) {
        // Navigation may restore a saved pager position; the last chosen mode is authoritative.
        val initial = if (latestMode) 1 else 0
        pagerState.scrollToPage(initial)
        var previous = initial
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != previous) {
                previous = page
                latestSelect(page == 1)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // The content is painted on the same translucent pane as its outline.
    // No Material3 Card surface or child Surface can flatten it to opaque white.
    Box(
        modifier = modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .homeRubyShadow(radius = 19.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(Color(0xEBFFFFFF))
            .background(Brush.verticalGradient(listOf(Color(0x48FFFFFF), Color(0x08D81B60), Color(0x22D81B60))))
            .border(1.5.dp, Color.White, RoundedCornerShape(19.dp))
            .clickable(
                enabled = !pagerState.isScrollInProgress,
                interactionSource = interaction, indication = null,
                onClick = {
                    latestSelect(pagerState.settledPage == 1)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestDetails()
                },
            ),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val sharedWide = wide || maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                beyondViewportPageCount = 1,
                verticalAlignment = Alignment.Top,
            ) { page ->
                val values = if (page == 0) gross else net ?: HomeNetCommissionOverview(null, null, null, null)
                HomeCommissionPage(values, page == 1, page == 1 && net == null, sharedWide, isClosed)
            }
        }
    }
}

@Composable
private fun HomeCommissionPage(
    totals: HomeNetCommissionOverview, isNet: Boolean, loading: Boolean,
    showWideRows: Boolean, isClosed: Boolean,
) {
    val language = com.myanmar.ledger2d.core.design.LocalLanguage.current
    val unavailable = if (loading) "—" else language.text("ပြန်စစ်", "Review")
    // Visual-only counters. A null value never displays a fabricated zero.
    val shownMorning = rememberHomeRollingAmount(totals.morning ?: 0L).takeIf { totals.morning != null }
    val shownEvening = rememberHomeRollingAmount(totals.evening ?: 0L).takeIf { totals.evening != null }
    val shownTodayTotal = rememberHomeRollingAmount(totals.todayTotal ?: 0L).takeIf { totals.todayTotal != null }
    val shownToDate = rememberHomeRollingAmount(totals.toDateTotal ?: 0L).takeIf { totals.toDateTotal != null }
        Column(
            modifier = Modifier.fillMaxWidth().background(Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                // The two page dots occupy the old 20dp wallet slot, not a new row.
                Box(Modifier.size(20.dp).semantics {
                    contentDescription = if (isNet) "2 / 2" else "1 / 2"
                }) {
                    Icon(Icons.Default.AccountBalanceWallet, null,
                        tint = AppColors.PrimaryDeep,
                        modifier = Modifier.size(14.dp).align(Alignment.TopCenter))
                    Row(Modifier.align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(2) { index ->
                            val active = (index == 1) == isNet
                            Box(Modifier.size(width = if (active) 8.dp else 4.dp, height = 4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) AppColors.PrimaryDeep else AppColors.PrimaryDeep.copy(alpha = .25f)))
                        }
                    }
                }
                Text(if (isNet) language.text("အသားတင်ရငွေ", "Net commission")
                    else language.translate("ကော်မရှင်ရငွေ"), modifier = Modifier.weight(1f),
                    style = HomeTypography.commissionHeading(language.code),
                    color = AppColors.Ink)
                if (isClosed) Text(language.translate("ပိတ်ရက်"), fontSize = 10.sp,
                    color = AppColors.PrimaryDeep, fontWeight = FontWeight.Bold)
                Text(language.translate("အသေးစိတ်"), style = HomeTypography.commissionAction(language.code),
                    color = AppColors.PrimaryDeep)
                Icon(Icons.Default.ChevronRight, "ကော်မရှင်အသေးစိတ်ကြည့်ရန်",
                    tint = AppColors.PrimaryDeep, modifier = Modifier.size(18.dp))
            }
            if (showWideRows) {
                // Rare large-value presentation: use the entire card width.
                // The wording and raw monetary totals are the same as compact mode.
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    HomeCommissionWideRow(language.text("မနက်အကြိမ်", "AM"), shownMorning, false, unavailable = unavailable)
                    HomeCommissionWideRow(language.text("ညနေအကြိမ်", "PM"), shownEvening, false, unavailable = unavailable)
                    HorizontalDivider(color = AppColors.Stone.copy(alpha = .75f))
                    HomeCommissionWideRow(language.text("ဒီနေ့စုစုပေါင်း", "Today total"), shownTodayTotal, true, unavailable = unavailable)
                    HomeCommissionWideRow(
                        language.text("ယနေ့အထိ", "Total to date"),
                        shownToDate, true, cumulative = true,
                        suffix = language.text(" ကျပ်", " MMK"), unavailable = unavailable,
                    )
                }
            } else {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1.12f),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    HomeCommissionAmountRow(language.text("မနက်အကြိမ်", "AM"), shownMorning, false, unavailable = unavailable)
                    HomeCommissionAmountRow(language.text("ညနေအကြိမ်", "PM"), shownEvening, false, unavailable = unavailable)
                    HorizontalDivider(color = AppColors.Stone.copy(alpha = .75f))
                    HomeCommissionAmountRow(language.text("ဒီနေ့စုစုပေါင်း", "Today total"), shownTodayTotal, true, unavailable = unavailable)
                }
                VerticalDivider(modifier = Modifier.fillMaxHeight(), color = AppColors.Stone)
                // Single pink translucent panel without a rectangular inner Surface.
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 82.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x90F8DDE7))
                        .background(Brush.verticalGradient(listOf(
                            Color(0x22D81B60), Color(0x0DD81B60)
                        )))
                        .border(1.dp, Color(0xF2FFFFFF), RoundedCornerShape(14.dp)),
                ) {
                HomeCommissionShimmer(Modifier.matchParentSize())
                Column(
                    modifier = Modifier.fillMaxWidth().background(Color.Transparent)
                        .padding(horizontal = 9.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        language.text("ယနေ့အထိ", "Total to date"),
                        style = HomeTypography.commissionMeta(language.code),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                    Text(
                        if (shownToDate == null) unavailable else
                            homeCommissionWrapNumber(shownToDate) + language.text(" ကျပ်", " MMK"),
                        fontSize = if (shownToDate == null || (totals.toDateTotal?.cardAmount()?.length ?: 0) > 13) 13.sp else 19.sp,
                        lineHeight = 20.sp, fontWeight = FontWeight.Black,
                        color = if (shownToDate == null && !loading) Color(0xFF9B163F) else AppColors.PrimaryDeep,
                        maxLines = 2, softWrap = true,
                    )
                }
                }
            }
            }
        }
}

@Composable
private fun HomeCommissionWideRow(
    label: String,
    amount: Long?,
    emphasis: Boolean,
    cumulative: Boolean = false,
    suffix: String = "",
    unavailable: String = "—",
) {
    val language = com.myanmar.ledger2d.core.design.LocalLanguage.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = HomeTypography.commissionRowLabel(language.code, emphasis),
            color = if (emphasis) AppColors.PrimaryDeep
                else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
        Text(
            if (amount == null) unavailable else homeCommissionWrapNumber(amount) + suffix,
            modifier = Modifier.weight(1.5f),
            fontSize = if (cumulative) 15.sp else 13.sp,
            lineHeight = 18.sp,
            fontWeight = if (emphasis) FontWeight.Black else FontWeight.Bold,
            color = if (emphasis) AppColors.PrimaryDeep else AppColors.Ink,
            textAlign = TextAlign.End,
            softWrap = true,
            // No maxLines or ellipsis: money values are never truncated.
        )
    }
}

@Composable
private fun HomeCommissionAmountRow(label: String, amount: Long?, emphasis: Boolean, unavailable: String) {
    val language = com.myanmar.ledger2d.core.design.LocalLanguage.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = HomeTypography.commissionRowLabel(language.code, emphasis),
            color = if (emphasis) AppColors.PrimaryDeep
                else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            amount?.cardAmount() ?: unavailable,
            fontSize = if (amount == null || amount.cardAmount().length > 11) 11.sp else 14.sp,
            lineHeight = 18.sp,
            color = if (emphasis) AppColors.PrimaryDeep else AppColors.Ink,
            fontWeight = FontWeight.Bold, maxLines = 1,
            softWrap = false,
        )
    }
}
