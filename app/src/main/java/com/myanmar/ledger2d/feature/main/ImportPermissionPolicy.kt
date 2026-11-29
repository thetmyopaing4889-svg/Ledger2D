package com.myanmar.ledger2d.feature.main

/** Live permission state, never an inference from a previously completed setup. */
internal enum class ImportPermissionState { DISABLED, CONNECTING, READY, UNKNOWN }
internal data class ImportPermissionSnapshot(
    val state:ImportPermissionState,
    val special:Boolean=false,
    val viberInstalled:Boolean=false,
) {
    // Red can mean ready or recoverable, not proof of a connected service.
    val red:Boolean get()=state==ImportPermissionState.READY ||
        state==ImportPermissionState.CONNECTING || (state==ImportPermissionState.DISABLED&&special)
    val canReveal:Boolean get()=state==ImportPermissionState.READY
}
internal enum class ImportNext { REVEAL, WAIT, CONFIRM_RECOVERY, SETUP, RETRY }
internal fun importNext(s:ImportPermissionSnapshot):ImportNext=when(s.state){
    ImportPermissionState.READY->ImportNext.REVEAL
    ImportPermissionState.CONNECTING->ImportNext.WAIT
    ImportPermissionState.DISABLED->if(s.special)ImportNext.CONFIRM_RECOVERY else ImportNext.SETUP
    ImportPermissionState.UNKNOWN->ImportNext.RETRY
}
