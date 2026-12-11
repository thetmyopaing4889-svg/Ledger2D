package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class Cherry3DActionButtonContractTest {
    private fun src(name: String) =
        File("src/main/java/com/myanmar/ledger2d/feature/main/" + name).readText()

    @Test fun commonSurfaceUsesOneClippedGradientAndOneClickFeedback() {
        val s = src("Cherry3DActionButton.kt")
        assertTrue(s.contains("minHeight: Dp = 48.dp"))
        assertTrue(s.contains("shape ?: RoundedCornerShape(50)"))
        val primary = s.substringAfter("internal fun Cherry3DActionButton(")
            .substringBefore("@Suppress(\"UNUSED_PARAMETER\")\n@Composable\ninternal fun Cherry3DSecondaryActionButton")
        assertTrue(s.contains("private val cherryRubyStops"))
        assertTrue(s.contains("private val cherryPearlStops"))
        assertTrue(s.contains("private val cherryDisabledStops"))
        assertTrue(primary.contains("secondary -> cherryPearlStops"))
        assertTrue(primary.contains("!enabled -> cherryDisabledStops"))
        assertTrue(primary.contains("enabled = enabled"))
        assertTrue(primary.contains("onClick = finalPremiumFeedback(onClick)"))
        assertTrue(primary.contains(".finalPremiumPress(interaction)"))
        assertTrue(primary.indexOf(".clip(buttonShape)") < primary.indexOf(".background(Brush.verticalGradient"))
        assertFalse(s.contains("Color.White.copy(alpha = .85f)"))
        assertTrue(primary.contains("minimumInteractiveComponentSize()"))
        assertTrue(primary.contains("role = Role.Button"))
        assertTrue(primary.contains("indication = null"))
        assertTrue(primary.contains(".border(0.5.dp, rim.copy(alpha = .55f)"))
        assertTrue(primary.contains("MaterialTheme.typography.bodySmall"))
        assertTrue(s.contains("minHeight = 36.dp"))
        assertFalse(primary.contains("ButtonDefaults.buttonColors("))
    }

    @Test fun pairedProfileActionsAndEntryConfirmPreserveGuardsAndCallbacks() {
        val forms = src("CherryProfileFormUi.kt")
        assertTrue(forms.contains("onClick=onBack,"))
        assertTrue(forms.contains("secondary=true,"))
        assertTrue(forms.contains("val saveEnabled=canSave&&!saving"))
        assertTrue(forms.contains("onClick=onSave,enabled=saveEnabled"))
        assertTrue(forms.contains("Spacer(Modifier.height(64.dp))"))
        val entry = src("BetEntryControls.kt").substringAfter("internal fun BetEntryConfirmButton(")
        assertTrue(entry.contains("Cherry3DActionButton("))
        assertTrue(entry.contains("val saveEnabled = enabled && !saving"))
        assertTrue(entry.contains("onClick = onClick, enabled = saveEnabled"))
        assertTrue(entry.contains("if (saving) CircularProgressIndicator"))
    }

    @Test fun existingWrappersShareSurfaceAndResultCardHasNoDefaultRipple() {
        assertTrue(src("PremiumSelectionControls.kt").contains("Cherry3DActionButton("))
        assertTrue(src("CherryManagementSelectionUi.kt").contains("Cherry3DActionButton("))
        val final = src("FinalPremiumPolish.kt")
        assertEquals(2, Regex("Cherry3DActionButton\\(").findAll(final).count())
        val card = src("Screens.kt").substringAfter("private fun ResultViewCard(")
            .substringBefore("@Composable private fun WinningWeekGrid")
        assertTrue(card.contains("finalPremiumGlass(premiumSelectorShape"))
        assertTrue(card.contains("indication = null"))
        assertTrue(card.contains("Role.Button"))
        assertTrue(card.contains("onClick = finalPremiumFeedback(onClick)"))
        assertFalse(card.contains("ElevatedCard("))
    }
}
