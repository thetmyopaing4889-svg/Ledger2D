package com.myanmar.ledger2d.feature.main

import org.junit.Assert.*
import org.junit.Test

class ImportPermissionPolicyTest {
    @Test fun onlyLiveReadyCanReveal(){
        for(state in ImportPermissionState.entries)for(special in listOf(false,true)){
            val s=ImportPermissionSnapshot(state,special)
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
        assertEquals(ImportNext.CONFIRM_RECOVERY,importNext(recoverable))
        assertEquals(ImportNext.WAIT,importNext(ImportPermissionSnapshot(ImportPermissionState.CONNECTING,true)))
        assertEquals(ImportNext.RETRY,importNext(ImportPermissionSnapshot(ImportPermissionState.UNKNOWN,true)))
    }
}
