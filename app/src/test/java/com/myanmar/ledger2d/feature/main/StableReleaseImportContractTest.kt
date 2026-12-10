package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class StableReleaseImportContractTest {
    @Test fun releaseSharesRealImportWithoutDeveloperPrivilegeOrProbe() {
        val gradle=File("build.gradle.kts").readText()
        assertTrue(gradle.contains("""getByName("release").java.srcDir("src/debug/java/com/myanmar/cherrydirectcapture")"""))
        assertFalse(gradle.contains("""getByName("release").java.srcDir("src/debug/java")"""))
        val manifest=File("src/release/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("com.myanmar.cherrydirectcapture.CaptureService"))
        assertTrue(manifest.contains("android.permission.BIND_ACCESSIBILITY_SERVICE"))
        assertFalse(manifest.contains("android.permission.WRITE_SECURE_SETTINGS"))
        assertFalse(manifest.contains("SmartSetupService"))
        assertFalse(manifest.contains("SmartSetupReply"))
        val xml=File("src/release/res/xml/direct_capture_service.xml").readText()
        assertTrue(xml.contains("""android:packageNames="com.viber.voip,com.facebook.orca""""))
        assertFalse(xml.contains("com.whatsapp"))
        assertFalse(File("src/release/java/com/myanmar/cherrydirectcapture/DirectImportPlatform.kt").exists())
    }

    @Test fun releaseRouteAndUserGesturePermissionStayExplicit() {
        assertTrue(useDirectQuickEntry(true,0L,false,"com.myanmar.ledger2d"))
        assertFalse(useDirectQuickEntry(true,0L,false,"com.myanmar.ledger2d.messengerevidence"))
        assertFalse(useDirectQuickEntry(true,1L,false,"com.myanmar.ledger2d"))
        val batch=File("src/debug/java/com/myanmar/cherrydirectcapture/BatchActivity.java").readText()
        assertTrue(batch.contains("if(!BuildConfig.DEBUG){openAccessibilitySettings();return;}"))
        assertTrue(batch.contains("if(!BuildConfig.DEBUG)return;"))
    }
}
