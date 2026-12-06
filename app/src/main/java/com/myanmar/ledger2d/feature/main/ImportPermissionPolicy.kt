package com.myanmar.ledger2d.feature.main

/** Live permission state, never an inference from a previously completed setup. */
internal enum class ImportPermissionState { DISABLED, CONNECTING, READY, UNKNOWN }
internal data class ImportPermissionSnapshot(
    val state:ImportPermissionState,
    val special:Boolean=false,
    val viberInstalled:Boolean=false,
) {
    // Red means enabled; CONNECTING can recover by waiting without changing settings.
    val red:Boolean get()=state==ImportPermissionState.READY || state==ImportPermissionState.CONNECTING
    val canReveal:Boolean get()=state==ImportPermissionState.READY
}
internal enum class ImportNext { REVEAL, WAIT, SETUP, RETRY }
internal fun importNext(s:ImportPermissionSnapshot):ImportNext=when(s.state){
    ImportPermissionState.READY->ImportNext.REVEAL
    ImportPermissionState.CONNECTING->ImportNext.WAIT
    ImportPermissionState.DISABLED->ImportNext.SETUP
    ImportPermissionState.UNKNOWN->ImportNext.RETRY
}

/** Only isolated, authorized debug installs expose the experimental import screen. */
internal fun useDirectQuickEntry(quickEntry:Boolean, entryId:Long, debug:Boolean, applicationId:String):Boolean =
    quickEntry && entryId == 0L && debug &&
        (applicationId == "com.myanmar.ledger2d.directimportpreview" ||
         applicationId == "com.myanmar.ledger2d.messengerevidence")
