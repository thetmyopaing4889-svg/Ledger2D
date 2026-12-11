package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PremiumCompletionContractTest {
    private fun src(file: String) = File("src/main/java/com/myanmar/ledger2d/feature/main/" + file).readText()

    @Test fun homeQuickActionsKeepOneClickAndRoundPressWithoutRectangularRipple() {
        val s = src("Screens.kt")
        val action = s.substringAfter("private fun HomeQuickAction(").substringBefore("private fun HomeFooter(")
        assertTrue(action.contains("indication = null"))
        assertFalse(action.contains("LocalIndication.current"))
        assertTrue(action.contains("rememberHomePressScale(\"homeQuickAction\")"))
        assertTrue(action.contains("shape = CircleShape"))
        assertTrue(action.contains("Modifier.size(45.dp).graphicsLayer"))
        assertTrue(action.contains("onClick = onClick"))
        assertEquals(1, Regex("Modifier\\.clickable\\(").findAll(action).count())
    }

    @Test fun winningAndClosedScreensKeepDataAndCalendarGeometry() {
        val s = src("Screens.kt")
        val w = s.substringAfter("fun WinningHubScreen(").substringBefore("fun ScopedWinningScreen(")
        val closed = s.substringAfter("fun ClosedDayScreen(").substringBefore("fun BetHistoryScreen(")
        assertTrue(w.contains("finalPremiumGlass"))
        assertTrue(w.contains("height(112.dp)"))
        assertTrue(w.contains("height(108.dp)"))
        assertTrue(w.contains("vm.saveWinner(parsedDate, session, digit"))
        assertTrue(w.contains("vm.updateWinner(existing, parsedDate, session, digit"))
        assertTrue(w.contains("vm.deleteWinner(winner)"))
        assertTrue(closed.contains("vm.addClosedDay(it)"))
        assertTrue(closed.contains("vm.removeClosedDay(day)"))
        assertTrue(closed.contains("finalPremiumGlass"))
        val historyCards = s.substringAfter("(displayWinners.map { it.date } + displayClosedDates)")
            .substringBefore("@Composable private fun ResultViewCard")
        assertTrue(historyCards.contains("FinalPremiumPane(contentPadding = 16.dp"))
        assertFalse(historyCards.contains("ElevatedCard("))
    }

    @Test fun commissionModesShareBreakdownAndDateScope() {
        val gross = src("CommissionReviewScreen.kt")
        val net = src("NetCommissionReviewResults.kt")
        assertEquals(1, Regex("var view by rememberSaveable").findAll(gross).count())
        assertFalse(net.contains("var view by rememberSaveable"))
        assertTrue(gross.contains("view = view, onViewChange = { view = it }"))
        assertTrue(net.contains("range.start.reviewDate()"))
        assertTrue(net.contains("Text(day.reviewDate()"))
        assertTrue(net.contains("NetCommissionLedger.totals(rows)"))
        assertTrue(net.contains("vm.cancelOrphanCommissionRebate(line)"))
        val datePicker = src("CustomerReviewScreens.kt")
        assertTrue(datePicker.contains("ReviewDateActionButton(premiumTouch, { open = true }, \"ရွေး\")"))
        assertTrue(datePicker.contains("if (premiumTouch) FinalPremiumTextButton"))
        assertTrue(datePicker.contains("picker.selectedDateMillis?.let"))
        val scope = src("PremiumCompactScope.kt")
        val shared = src("Cherry3DActionButton.kt")
        assertTrue(scope.contains("Cherry3DCompactPrimaryButton("))
        assertTrue(scope.contains("onClick = onReselect"))
        assertTrue(shared.contains("onClick = finalPremiumFeedback(onClick)"))
        assertTrue(shared.contains(".finalPremiumPress(interaction)"))
        assertTrue(shared.contains("interactionSource = interaction"))
        assertFalse(scope.contains("finalPremiumFeedback(onReselect)"))
        assertFalse(gross.contains("onReselect = finalPremiumFeedback(onReselect)"))
        assertFalse(net.contains("finalPremiumFeedback(onReselect)"))
    }
}
