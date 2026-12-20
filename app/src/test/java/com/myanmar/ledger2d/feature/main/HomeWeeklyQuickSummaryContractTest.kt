package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class HomeWeeklyQuickSummaryContractTest {
    private fun src(name: String) = File("src/main/java/com/myanmar/ledger2d/feature/main/" + name).readText()
    @Test fun homeLoadsOnlySelectedDrawAndKeepsGrid() {
        val weekly = src("Screens.kt").substringAfter("private fun HomeWeeklyResults(").substringBefore("private fun HomeBottomBar(")
        assertTrue(weekly.contains("HomeWeeklyQuickSummaryDialog(vm, date, session, visibleWinner, closed, revision)"))
        assertTrue(weekly.contains("onSelect(date,session)"))
        assertTrue(weekly.contains("rememberHomePressScale(\"weeklyDigit\")"))
        assertTrue(weekly.contains("val digit=winnerMap[date to session]"))
        assertTrue(weekly.contains("slideInHorizontally"))
        assertFalse(weekly.contains("vm.agentReport("))
    }
    @Test fun fixedDialogAndReadOnlySavedSnapshot() {
        val dialog = src("HomeWeeklyQuickSummaryDialog.kt")
        assertTrue(dialog.contains(".height(dialogHeight)"))
        assertTrue(dialog.contains("Box(Modifier.weight(1f).fillMaxWidth()"))
        assertEquals(1, Regex("LazyColumn\\(").findAll(dialog).count())
        assertFalse(dialog.contains("verticalScroll("))
        assertTrue(dialog.contains("money(row.grossCommission)"))
        assertTrue(dialog.contains("money(row.winningStake)"))
        assertTrue(dialog.contains("money(row.payout)"))
        assertTrue(dialog.contains("Cherry3DCompactPrimaryButton(onClick = onDismiss"))
        val primary = src("Cherry3DActionButton.kt")
            .substringAfter("internal fun Cherry3DActionButton(")
            .substringBefore("@Suppress(\"UNUSED_PARAMETER\")\n@Composable\ninternal fun Cherry3DSecondaryActionButton")
        assertTrue(primary.contains(".border(0.5.dp, rim.copy(alpha = .55f), buttonShape)"))
        assertTrue(primary.contains("else -> Color(0xFFD15A85)"))
        assertFalse(primary.contains("BorderStroke(1.dp, Color.White)"))
        val vm = src("LedgerViewModel.kt").substringAfter("internal suspend fun homeWeeklyQuickSummary(").substringBefore("/** Agent JPEG")
        assertTrue(vm.contains("readHomeWeeklyQuickSummary(container, date, session, visibleWinner)"))
        val source = src("WeeklyQuickSummary.kt").substringAfter("internal suspend fun readHomeWeeklyQuickSummary(")
        assertTrue(source.contains("container.database.withTransaction"))
        assertTrue(source.contains("agentStatementRatedRows(-1L, date, date)"))
        assertTrue(source.contains("agentStatementCommissionRows(-1L, date, date)"))
        assertTrue(source.contains("container.winners.get(date, session)?.digit"))
        assertFalse(source.contains("netCommission"))
        assertTrue(src("Screens.kt").contains("projectHomeWeeklyResults(history, recoveredDaily, winners, recoveryLocks,"))
    }
}
