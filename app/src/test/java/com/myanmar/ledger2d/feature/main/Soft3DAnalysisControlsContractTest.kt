package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class Soft3DAnalysisControlsContractTest {
    private fun source(file: String) =
        File("src/main/java/com/myanmar/ledger2d/feature/main/" + file).readText()

    @Test fun categoryRailKeepsApprovedFrameAndCallbackWithSoftRim() {
        val tabs = source("TwoDCategoryTabs.kt")
        assertTrue(tabs.contains("Modifier.weight(1f).height(64.dp)"))
        assertTrue(tabs.contains("options.forEach { (key, label) ->"))
        assertTrue(tabs.contains("onClick = finalPremiumFeedback { onSelect(key) }"))
        assertTrue(tabs.contains("indication = null"))
        assertTrue(tabs.contains(".border(0.5.dp,"))
        assertFalse(tabs.contains("Color(0xFFFFFAFD)"))
    }

    @Test fun summaryAndDateActionsKeepOriginalStateAndCompactGeometry() {
        val summary = source("TwoDSummaryDemoScreen.kt")
        assertTrue(summary.contains("onClick={tab=index;open=\"\"}"))
        assertTrue(summary.contains("modifier=Modifier.weight(1f).heightIn(min=48.dp)"))
        val history = source("Historical2DAnalysisScreen.kt")
        assertTrue(history.contains("modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)"))
        assertTrue(history.contains("picker.selectedDateMillis?.let"))
    }

    @Test fun betterDataDisclosureActionsRetainCallbacksAndOriginalSourceLinks() {
        val math = source("CherryMathFrames.kt")
        val rules = source("CherryRuleFrames.kt")
        assertTrue(math.contains("Cherry3DCompactSecondaryButton(onClick={expanded=!expanded},"))
        assertTrue(math.contains("Cherry3DCompactSecondaryButton(onClick={poolOpen=!poolOpen})"))
        assertTrue(math.contains("TextButton(onClick={onOriginal(ref)},"))
        assertTrue(rules.contains("Cherry3DCompactSecondaryButton(onClick=onToggle,modifier=Modifier.fillMaxWidth())"))
        assertTrue(rules.contains("onClick={onOriginal(reference)}"))
    }
}
