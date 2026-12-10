package com.myanmar.ledger2d.feature.main

/** Live permission state, never an inference from a previously completed setup. */
internal enum class ImportPermissionState { DISABLED, CONNECTING, READY, UNKNOWN }
internal data class ImportPermissionSnapshot(
    val state:ImportPermissionState,
    val special:Boolean=false,
    val viberInstalled:Boolean=false,
) {
    // A live special grant permits explicit foreground recovery, not proof of readiness.
    val red:Boolean get()=special || state==ImportPermissionState.READY || state==ImportPermissionState.CONNECTING
    val recoverable:Boolean get()=special && state==ImportPermissionState.DISABLED
    val canReveal:Boolean get()=state==ImportPermissionState.READY
}
internal enum class ImportNext { REVEAL, WAIT, RECOVER, SETUP, RETRY }
internal fun importNext(s:ImportPermissionSnapshot):ImportNext=when(s.state){
    ImportPermissionState.READY->ImportNext.REVEAL
    ImportPermissionState.CONNECTING->ImportNext.WAIT
    ImportPermissionState.DISABLED->if(s.recoverable)ImportNext.RECOVER else ImportNext.SETUP
    ImportPermissionState.UNKNOWN->ImportNext.RETRY
}

/** A normal/stale Import tap cannot authorize restoring a disabled service. */
internal fun canRequestImportRecovery(s:ImportPermissionSnapshot,recoveryActionShown:Boolean):Boolean =
    recoveryActionShown && s.recoverable

/** Only the approved personal release and isolated debug previews expose the direct entry route. */
internal fun useDirectQuickEntry(quickEntry:Boolean, entryId:Long, debug:Boolean, applicationId:String):Boolean =
    quickEntry && entryId == 0L && if (debug) {
        applicationId == "com.myanmar.ledger2d.directimportpreview" ||
            applicationId == "com.myanmar.ledger2d.messengerevidence"
    } else applicationId == "com.myanmar.ledger2d"
