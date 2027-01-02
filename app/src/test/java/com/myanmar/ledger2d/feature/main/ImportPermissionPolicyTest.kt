package com.myanmar.ledger2d.feature.main

import org.junit.Assert.*
import org.junit.Test

class ImportPermissionPolicyTest {
    @Test fun directQuickEntryRoutesOnlyAuthorizedVariants(){
        val authorized = setOf("com.myanmar.ledger2d.directimportpreview", "com.myanmar.ledger2d.messengerevidence")
        val packages = authorized + setOf("com.myanmar.ledger2d", "com.myanmar.ledger2d.rulespreview",
            "com.myanmar.ledger2d.setintegrationtest", "other.messengerevidence", "com.myanmar.ledger2d.cherryailite", "")
        for(pkg in packages)for(debug in listOf(false,true))
            for(quick in listOf(false,true))for(entry in listOf(0L,1L,99L)){
                assertEquals("$pkg/$debug/$quick/$entry",
                    quick && entry==0L && (if(debug) pkg in authorized else pkg=="com.myanmar.ledger2d"),
                    useDirectQuickEntry(quick,entry,debug,pkg))
            }
    }
    @Test fun aiPreviewDoesNotInheritManualImportFromItsManifest() {
        val pkg = "com.myanmar.ledger2d.cherryailite"
        assertFalse(useDirectQuickEntry(true,0L,true,pkg))
        if(com.myanmar.ledger2d.BuildConfig.CHERRY_AI_PREVIEW){
            assertTrue(com.myanmar.ledger2d.BuildConfig.DEBUG)
            val actual = com.myanmar.ledger2d.BuildConfig.APPLICATION_ID
            val suffix = if (java.lang.Boolean.getBoolean("cherry.test.sideBySide"))
                ".check" + com.myanmar.ledger2d.BuildConfig.VERSION_CODE else ""
            assertEquals(pkg + suffix, actual)
            assertFalse(useDirectQuickEntry(true,0L,true,actual))
        }
    }
    @Test fun actualDebugVariantExposesImportScreen(){
        val pkg = com.myanmar.ledger2d.BuildConfig.APPLICATION_ID
        if(com.myanmar.ledger2d.BuildConfig.DEBUG && pkg=="com.myanmar.ledger2d.messengerevidence"){
            assertTrue(useDirectQuickEntry(true,0L,true,pkg))
            val screen = java.io.File("src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt").readText()
            assertTrue(screen.contains("if (useDirectQuickEntry(quickEntry, entryId,"))
            assertTrue(screen.contains("DirectQuickEntryScreen(vm,onBack)"))
        }
    }
    @Test fun actualReleaseVariantUsesApprovedImportRoute(){
        val pkg = com.myanmar.ledger2d.BuildConfig.APPLICATION_ID
        if(!com.myanmar.ledger2d.BuildConfig.DEBUG){
            assertEquals("com.myanmar.ledger2d",pkg)
            assertTrue(useDirectQuickEntry(true,0L,false,pkg))
            assertFalse(useDirectQuickEntry(false,0L,false,pkg))
            assertFalse(useDirectQuickEntry(true,1L,false,pkg))
        }
    }
    @Test fun onlyLiveReadyCanReveal(){
        for(state in ImportPermissionState.entries)for(special in listOf(false,true)){
            val s=ImportPermissionSnapshot(state,special)
            assertEquals(special||state==ImportPermissionState.READY||state==ImportPermissionState.CONNECTING,s.red)
            assertEquals(special&&state==ImportPermissionState.DISABLED,s.recoverable)
            assertEquals(s.recoverable,canRequestImportRecovery(s,true))
            assertFalse(canRequestImportRecovery(s,false))
            assertEquals(state==ImportPermissionState.READY,s.canReveal)
            assertEquals(state==ImportPermissionState.READY,importNext(s)==ImportNext.REVEAL)
        }
    }
    @Test fun recoveryRequiresConfirmationAndGrant(){
        val missing=ImportPermissionSnapshot(ImportPermissionState.DISABLED)
        assertFalse(missing.red)
        assertEquals(ImportNext.SETUP,importNext(missing))
        val recoverable=missing.copy(special=true)
        assertTrue(recoverable.red)
        assertFalse(recoverable.canReveal)
        assertEquals(ImportNext.RECOVER,importNext(recoverable))
        assertFalse(canRequestImportRecovery(recoverable,false))
        assertTrue(canRequestImportRecovery(recoverable,true))
        assertFalse(canRequestImportRecovery(recoverable.copy(special=false),true))
        assertEquals(ImportNext.WAIT,importNext(ImportPermissionSnapshot(ImportPermissionState.CONNECTING,true)))
        assertEquals(ImportNext.RETRY,importNext(ImportPermissionSnapshot(ImportPermissionState.UNKNOWN,true)))
    }
}
