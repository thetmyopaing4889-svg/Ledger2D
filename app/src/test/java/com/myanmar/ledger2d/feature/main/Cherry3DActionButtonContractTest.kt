package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class Cherry3DActionButtonContractTest {
    private fun src(name: String) =
        File("src/main/java/com/myanmar/ledger2d/feature/main/" + name).readText()

    @Test fun commonSurfaceUsesOneClippedGradientAndOneClickFeedback() {
        val s = src("Cherry3DActionButton.kt")
        assertTrue(s.contains("minHeight: Dp = 54.dp"))
        assertTrue(s.contains("RoundedCornerShape(50)"))
        assertTrue(s.contains("secondary -> listOf"))
        assertTrue(s.contains("!enabled -> listOf"))
        assertTrue(s.contains("enabled = enabled"))
        assertTrue(s.contains("onClick = finalPremiumFeedback(onClick)"))
        assertTrue(s.contains(".finalPremiumPress(interaction)"))
        assertTrue(s.indexOf(".clip(shape)") < s.indexOf(".background(Brush.verticalGradient"))
        assertFalse(s.contains("Color.White.copy(alpha = .85f)"))
        assertTrue(s.contains("elevation = null"))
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
