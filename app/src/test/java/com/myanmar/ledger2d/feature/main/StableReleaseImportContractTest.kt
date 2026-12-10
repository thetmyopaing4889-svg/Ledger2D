package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class StableReleaseImportContractTest {
    @Test fun releaseSharesRealImportAndDeclaresUserInitiatedSmartSetup() {
        val gradle=File("build.gradle.kts").readText()
        assertTrue(gradle.contains("""getByName("release").java.srcDir("src/debug/java/com/myanmar/cherrydirectcapture")"""))
        assertFalse(gradle.contains("""getByName("release").java.srcDir("src/debug/java")"""))

        val manifest=File("src/release/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("com.myanmar.cherrydirectcapture.CaptureService"))
        assertTrue(manifest.contains("android.permission.BIND_ACCESSIBILITY_SERVICE"))
        assertTrue(manifest.contains("android.permission.WRITE_SECURE_SETTINGS"))
        assertTrue(manifest.contains("com.myanmar.cherrydirectcapture.SmartSetupService"))
        assertTrue(manifest.contains("""android:foregroundServiceType="shortService""""))
        assertTrue(manifest.contains("""android:process=":setup""""))
        assertTrue(manifest.contains("""android:exported="false""""))
        assertTrue(manifest.contains("com.myanmar.cherrydirectcapture.SmartSetupReply"))

        val xml=File("src/release/res/xml/direct_capture_service.xml").readText()
        assertTrue(xml.contains("""android:packageNames="com.viber.voip,com.facebook.orca""""))
        assertFalse(xml.contains("com.whatsapp"))
        assertFalse(File("src/release/java/com/myanmar/cherrydirectcapture/DirectImportPlatform.kt").exists())
    }

    @Test fun releaseRouteKeepsSetupAndRecoveryBehindExplicitUserGestures() {
        assertTrue(useDirectQuickEntry(true,0L,false,"com.myanmar.ledger2d"))
        assertFalse(useDirectQuickEntry(true,0L,false,"com.myanmar.ledger2d.messengerevidence"))
        assertFalse(useDirectQuickEntry(true,1L,false,"com.myanmar.ledger2d"))

        val bridge=File("src/debug/java/com/myanmar/cherrydirectcapture/DirectImportPlatform.kt").readText()
        assertFalse(bridge.contains("BuildConfig.DEBUG"))
        assertTrue(bridge.contains("DirectEntryJournal.hasPendingCapture(c)"))
        assertTrue(bridge.contains("CapturePermission.restoreOwn(c)"))

        val batch=File("src/debug/java/com/myanmar/cherrydirectcapture/BatchActivity.java").readText()
        assertFalse(batch.contains("if(!BuildConfig.DEBUG){openAccessibilitySettings();return;}"))
        assertFalse(batch.contains("BuildConfig.DEBUG&&android.os.Build.VERSION.SDK_INT>=30"))
        // Evidence export remains developer-only; enabling Smart Setup must not expose it.
        assertTrue(batch.contains("if(!BuildConfig.DEBUG)return;"))

        val importUi=File("src/main/java/com/myanmar/ledger2d/feature/main/CherryImportAction.kt").readText()
        assertFalse(importUi.contains("BuildConfig.DEBUG&&android.os.Build.VERSION.SDK_INT>=30&&!snapshot.special"))
        assertTrue(importUi.contains("""Text("အထူး Setup")"""))
    }

    @Test fun smartSetupGrantsOnlyTheCurrentKnownAppPackageAndVerifiesThePermission() {
        val service=File("src/debug/java/com/myanmar/cherrydirectcapture/SmartSetupService.java").readText()
        assertFalse(service.contains("BuildConfig.DEBUG"))
        assertTrue(service.contains(""""com.myanmar.ledger2d".equals(packageName)"""))
        assertTrue(service.contains(""""com.myanmar.ledger2d.messengerevidence".equals(packageName)"""))
        assertTrue(service.contains("""pm grant "+getPackageName()+" android.permission.WRITE_SECURE_SETTINGS"""))
        assertTrue(service.contains("CapturePermission.special(this)"))
        assertTrue(service.contains("setThrowOnUnauthorised(true)"))
        assertTrue(service.contains("KeyPairGenerator.getInstance(\"RSA\")"))
    }
}
