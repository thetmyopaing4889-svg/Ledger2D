package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class FinalPremiumPolishContractTest {
    private fun read(name: String) = File("src/main/java/com/myanmar/ledger2d/feature/main/" + name).readText()
    @Test fun commissionModesShareCherryGlassAndRetainFinancialState() {
        val gross = read("CommissionReviewScreen.kt")
        val net = read("NetCommissionReviewResults.kt")
        assertTrue(gross.contains("FinalPremiumPane(contentPadding = 16.dp"))
        assertTrue(net.contains("FinalPremiumPane(contentPadding = 12.dp"))
        assertTrue(net.contains("modifier.cherryFinancialBackground()"))
        assertTrue(gross.contains("finalPremiumGlass(CardDefaults.outlinedShape, 1.dp)"))
        assertTrue(net.contains("finalPremiumGlass(CardDefaults.outlinedShape, 1.dp)"))
        assertTrue(net.contains("NetCommissionLedger.totals(rows)"))
        assertTrue(net.contains("vm.cancelOrphanCommissionRebate(line)"))
        assertTrue(net.contains("amount == null"))
    }

    @Test fun settingsBackupControlsKeepExistingSafetyAndGeometry() {
        val settings = read("Screens.kt").substringAfter("fun SettingsScreen(")
        val backup = read("CherryBackupSettings.kt")
        assertTrue(settings.contains("FinalPremiumPane(contentPadding = 4.dp, itemSpacing = 0.dp)"))
        assertTrue(settings.contains("onClick = vm::updateHistory"))
        assertTrue(settings.contains("CherryBackupSettings()"))
        assertTrue(backup.contains("Modifier.fillMaxWidth().padding(10.dp)"))
        assertTrue(backup.contains("SettingsActionPair("))
        assertTrue(backup.contains("FinalPremiumOutlinedButton(onClick="))
        assertTrue(backup.contains("enabled=!busy&&!restartNeeded"))
        assertTrue(backup.contains("password.length>=8"))
        assertTrue(backup.contains("password==repeatPassword"))
        assertTrue(backup.contains("manager.backup(uri,secret)"))
        assertTrue(backup.contains("manager.inspect(uri,secret)"))
        assertTrue(backup.contains("manager.restore(uri,secret)"))
        assertTrue(backup.contains("secret.fill("))
        assertTrue(backup.contains("PasswordVisualTransformation()"))
    }

    @Test fun decorationIsLightweightAndLocallyOptIn() {
        val style = read("FinalPremiumPolish.kt")
        assertTrue(style.contains("Brush.verticalGradient"))
        assertTrue(style.contains("ValueAnimator.areAnimatorsEnabled()"))
        assertTrue(style.contains("HapticFeedbackType.TextHandleMove"))
        assertFalse(style.contains("BlurMaskFilter"))
        assertFalse(style.contains("rememberInfiniteTransition"))
    }
}
