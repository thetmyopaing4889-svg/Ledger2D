package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class SettingsCompactLayoutTest {
    private fun read(name: String) = File("src/main/java/com/myanmar/ledger2d/feature/main/" + name).readText()

    @Test fun pairsKeepOrdinaryViewportCompactAndAccessibilityFallback() {
        assertTrue(settingsPairSideBySide(330f, 1f))
        assertTrue(settingsPairSideBySide(300f, 1.2f))
        assertFalse(settingsPairSideBySide(299f, 1f))
        assertFalse(settingsPairSideBySide(330f, 1.3f))
    }

    @Test fun onlySettingsUsesCompactSpacingAndBothActionsRemainReachable() {
        val src = read("Screens.kt").substringAfter("fun SettingsScreen(").substringBefore("fun SimpleListScreen(")
        assertTrue(src.contains(".verticalScroll(rememberScrollState())"))
        assertTrue(src.contains("padding(horizontal = 12.dp, vertical = 10.dp)"))
        assertFalse(src.contains("padding(bottom = 96.dp)"))
        assertTrue(src.contains("SettingsActionPair("))
        assertTrue(src.contains("radioGroup = true"))
        assertTrue(src.contains("HistoryUpdateState.Error"))
        val backup = read("CherryBackupSettings.kt")
        assertTrue(backup.contains("SettingsActionPair("))
        assertTrue(backup.contains("mode=\"backup\";error=null;status=null"))
        assertTrue(backup.contains("mode=\"restore\";error=null;status=null"))
        assertTrue(backup.indexOf("Includes ledger, results") > backup.indexOf("if(mode==\"backup\" || mode==\"restore\")"))
        assertTrue(backup.contains("This replaces current app data."))
        assertTrue(backup.contains("Do not edit ledger data until relaunch."))
        val layout = read("SettingsCompactLayout.kt")
        assertTrue(layout.contains("Role.RadioButton"))
        assertTrue(layout.contains("selectableGroup()"))
        assertTrue(layout.contains("heightIn(min = 48.dp)"))
    }
}
