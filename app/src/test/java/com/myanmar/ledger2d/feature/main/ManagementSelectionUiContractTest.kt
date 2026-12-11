package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A07–A09: source-level design and routing contracts. CI success is not a
 * substitute for the user's planned combined Android phone visual review.
 */
class ManagementSelectionUiContractTest {
    private val root = "src/main/java/com/myanmar/ledger2d/feature/main/"
    private fun file(name: String): String = File(root + name).readText()

    @Test fun quickEntryKeepsAgentCustomerStateAndNavigation() {
        val screens = file("Screens.kt")
        val quick = screens.substringAfter("fun QuickEntryScreen(").substringBefore("@Composable fun AgentListScreen(")
        val bet = screens.substringAfter("fun BettingScreen(").substringBefore("@Composable private fun PreviewCard(")
        assertTrue(quick.contains("BettingScreen(vm, 0L, 0L, onBack = onBack, quickEntry = true)"))
        assertFalse(quick.contains("onBet("))
        assertTrue(bet.contains("var agentId by rememberSaveable"))
        assertTrue(bet.contains("var customerId by rememberSaveable"))
        assertTrue(bet.contains("vm.customers(agentId)"))
        assertTrue(bet.contains("scoped.filter { it.agentId == agentId }"))
        assertEquals(2, Regex("avatar\\s*=\\s*\\{\\s*photoId").findAll(bet).count())
        assertTrue(bet.contains("includeQuickEntryFab = !quickEntry && !busy"))
        assertTrue(bet.contains(".imePadding()"))
    }

    @Test fun settingsRetainsSelectionsHistoryBackupAndLanguageActions() {
        val settings = file("Screens.kt").substringAfter("fun SettingsScreen(")
            .substringBefore("fun SimpleListScreen(")
        assertTrue(settings.contains("cherryManagementScreenBackground()"))
        assertEquals(3, Regex("FinalPremiumPane").findAll(settings).count())
        assertTrue(settings.contains("contentPadding = 4.dp, itemSpacing = 0.dp"))
        assertEquals(2, Regex("PremiumScopeDropdown").findAll(settings).count())
        assertTrue(settings.contains("language.setDefaultAgent(it)"))
        assertTrue(settings.contains("language.setDefaultCustomer(it)"))
        assertTrue(settings.contains("enabled = language.defaultAgentId > 0"))
        assertTrue(settings.contains("onClick = vm::updateHistory"))
        assertTrue(settings.contains("HistoryUpdateState.Working"))
        assertTrue(settings.contains("HistoryUpdateState.Success"))
        assertTrue(settings.contains("HistoryUpdateState.Error"))
        assertTrue(settings.contains("CherryBackupSettings()"))
        assertTrue(settings.contains("language.set(\"my\")"))
        assertTrue(settings.contains("language.set(\"en\")"))
        assertTrue(settings.contains("SettingsActionPair("))
        assertTrue(settings.contains("radioGroup = true"))
        assertEquals(2, Regex("SettingsLanguageChoice").findAll(settings).count())
        assertEquals(2, Regex("avatar\\s*=\\s*\\{\\s*photoId").findAll(settings).count())
    }

    @Test fun addCustomerPickerKeepsOriginalAgentBoundCreateRoute() {
        val add = file("DashboardScreens.kt").substringAfter("fun AddCustomerFromHomeScreen(")
            .substringBefore("private fun AgentTotalTableWorkspace(")
        assertTrue(add.contains("rememberSaveable"))
        assertTrue(add.contains("language.defaultAgentId"))
        assertTrue(add.contains("PremiumScopeDropdown("))
        assertTrue(add.contains("ProfileKind.AGENT"))
        assertFalse(add.contains("CherryManagementSelectionPane"))
        assertTrue(add.contains("PremiumSelectionButton"))
        assertTrue(add.contains("onCreate(selected)"))
        assertTrue(add.contains("enabled = selected > 0L"))
        assertTrue(add.contains("LedgerControlDimensions.fabSafeBottom"))
    }

    @Test fun sharedSelectionGlassIsLightweightAndScopedToManagement() {
        val styling = file("CherryManagementSelectionUi.kt")
        assertTrue(styling.contains("Color(0xFFF6DCE5)"))
        assertTrue(styling.contains("Color(0xFFF9E3EB)"))
        assertTrue(styling.contains("Color(0xFFFCEEF3)"))
        assertTrue(styling.contains("Color(0xEBFFFFFF)"))
        assertTrue(styling.contains("Color.White.copy(alpha = 0.95f)"))
        assertTrue(styling.contains("Cherry3DActionButton("))
        assertTrue(file("Cherry3DActionButton.kt").contains("AppColors.PrimaryDeep"))
        assertFalse(styling.contains("BlurMaskFilter"))
        assertFalse(styling.contains("homeRubyShadow("))
        assertFalse(styling.contains("rememberInfiniteTransition"))
    }
}
