package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Home-first B04/B05 source contracts. These are structural guards, not
 * claims of user-device sign-off. In particular, no financial calculations,
 * digit status semantics or amount presentation may change in this decoration pass.
 */
class DigitViewsHomeChromeContractTest {
    private val root = "src/main/java/com/myanmar/ledger2d/feature/main/"
    private fun file(name: String): String = File(root, name).readText()

    @Test fun agentTotalsSelectionAndResultPageUseHomeGlassWithoutRouteChanges() {
        val src = file("AgentDigitTotalsScreens.kt")
        val workspace = src.substringAfter("fun AgentDigitTotalsWorkspace(")
            .substringBefore("private fun DigitTotalsAgentCard(")
        assertTrue(workspace.contains(".padding(padding).cherryFinancialBackground()"))
        assertFalse(workspace.contains("CherryFinancialPanel {"))
        assertTrue(workspace.contains("PremiumCompactScope("))
        assertTrue(workspace.contains("onReselect = { resultPage = false }"))
        assertTrue(workspace.contains("PremiumDateInput("))
        assertTrue(workspace.contains("PremiumScopeDropdown("))
        assertTrue(workspace.contains("ScopeDropdown("))
        assertTrue(workspace.contains("selectedAgent = it"))
        assertTrue(workspace.contains("if (resultPage) resultPage = false else onBack()"))
        assertTrue(workspace.contains("if (selectedAgent == -1L) agents"))
        assertTrue(workspace.contains("vm.agentTotalsWithCommission(it.id, date, session)"))
        assertTrue(workspace.contains("AgentDigitTotalsAggregator.combine(it)"))
        assertTrue(workspace.contains("AgentDigitGrid(combined.orEmpty())"))
        assertFalse(workspace.contains("အောက်ဆုံးစုစုပေါင်း"))
        assertFalse(workspace.contains("အောက်ဆုံး ဒိုင်အားလုံးပေါင်း"))
        assertTrue(workspace.contains("DigitTotalsAgentCard(vm, group)"))
    }

    @Test fun agentTotalsKeepAllMoneyEquationsAndUseSharedGrid() {
        val src = file("AgentDigitTotalsScreens.kt")
        val summary = src.substringAfter("private fun DigitTotalsSummary(")
            .substringBefore("private fun DigitTotalsSummaryLine(")
        assertTrue(summary.contains("CherryFinancialPanel {"))
        assertTrue(summary.contains("Math.addExact(sum, row.stake)"))
        assertTrue(summary.contains("Math.addExact(sum, row.netCommission)"))
        assertTrue(summary.contains("DigitTotalsSummaryLine(\"စုစုပေါင်းထိုးကြေး\""))
        assertTrue(summary.contains("DigitTotalsSummaryLine(\"Net ကော်မရှင်\""))
        assertTrue(src.contains("AgentDigitGrid(group.digits)"))
        assertTrue(src.contains("DigitViewSelector.select(rows.associate { it.digit to it.stake }, filter, sort, search)"))
        assertTrue(src.contains("row.stake.digitMoney()"))
        assertTrue(src.contains("row.netCommission.digitMoney()"))
        assertTrue(src.contains("AppColors.Success"))
        assertTrue(src.contains("AppColors.PrimaryDeep"))
        assertTrue(src.contains("softWrap = false, maxLines = 1"))
        assertFalse(src.contains("private fun DigitTotalsTable("))
    }

    @Test fun customerDigitSelectionAndSearchChromeLeaveGridSemanticColorsUnchanged() {
        val src = file("CustomerDigitViewsScreen.kt")
        val workspace = src.substringAfter("internal fun CustomerDigitViewsWorkspace(")
            .substringBefore("private fun RowScope.DigitViewSummary(")
        assertFalse(workspace.contains("CherryFinancialPanel {"))
        assertTrue(workspace.contains("PremiumSelectionChip("))
        assertTrue(workspace.contains("colors = premiumSelectorColors()"))
        assertTrue(workspace.contains("DigitViewSelector.select(amounts, view, order, search)"))
        assertTrue(workspace.contains("DigitViewSelector.normalizeSearch(it)"))
        assertTrue(workspace.contains("DigitViewSort.STAKE_DESC"))
        assertTrue(workspace.contains("DigitViewSort.STAKE_ASC"))
        assertTrue(workspace.contains("DigitViewSort.NUMBER"))
        assertTrue(workspace.contains("val columns = if (view == DigitViewFilter.STAKED) 3 else 5"))
        assertTrue(workspace.contains("repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }"))
        assertTrue(workspace.contains("DigitViewCard("))
        assertTrue(workspace.contains("DigitViewSelector.effectiveLimit("))
        assertTrue(workspace.contains("selectedDigit?.let { digit ->"))
        assertTrue(workspace.contains("winner?.digit == item.digit"))
    }

    @Test fun bothDigitCardsUseOneLightweightGlassPaneWithoutNewActions() {
        val agent = file("AgentDigitTotalsScreens.kt").substringAfter("private fun AgentDigitGridCells(")
        val customer = file("CustomerDigitViewsScreen.kt").substringAfter("internal fun DigitViewCard(")
        val glass = file("CherryDigitGlass.kt")
        assertTrue(agent.contains(".cherryDigitGlass("))
        assertTrue(customer.contains(".cherryDigitGlass("))
        assertTrue(agent.contains("raised = hasStake"))
        assertTrue(agent.contains("if (hasStake) Text(agentDigitAmountText(item)"))
        assertTrue(agent.contains("softWrap = false, maxLines = 1"))
        assertFalse(agent.contains("onClick ="))
        assertTrue(customer.contains("rememberHomePressScale("))
        assertTrue(customer.contains("interactionSource = interaction"))
        assertTrue(customer.contains("onClick = onClick"))
        assertTrue(customer.contains("emphasized = isWinner || isClosed || isSpecial"))
        assertTrue(glass.contains("Brush.verticalGradient"))
        assertTrue(glass.contains(".shadow(if (raised) 2.dp else 0.dp"))
        assertFalse(glass.contains("BlurMaskFilter"))
        assertFalse(glass.contains("infiniteRepeatable"))
    }

    @Test fun customerDigitCellsKeepWinnerClosedSpecialLimitAndAmounts() {
        val src = file("CustomerDigitViewsScreen.kt")
        val cell = src.substringAfter("internal fun DigitViewCard(")
        assertFalse(cell.contains("CherryFinancialPanel"))
        assertTrue(cell.contains("isWinner -> AppColors.GoldSoft"))
        assertTrue(cell.contains("isClosed -> MaterialTheme.colorScheme.errorContainer"))
        assertTrue(cell.contains("isSpecial -> MaterialTheme.colorScheme.tertiary"))
        assertTrue(cell.contains("NumberFormat.getIntegerInstance(Locale.US).format(amount)"))
        assertTrue(cell.contains("if (isWinner) Text("))
        assertTrue(cell.contains("if (isClosed) Text("))
        assertTrue(cell.contains("if (isSpecial) Text("))
        assertTrue(cell.contains("if (percentUsed != null) Text("))
    }
}
