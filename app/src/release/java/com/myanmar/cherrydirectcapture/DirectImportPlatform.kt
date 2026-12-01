package com.myanmar.cherrydirectcapture

import android.content.Context
import com.myanmar.ledger2d.feature.main.ImportPermissionSnapshot
import com.myanmar.ledger2d.feature.main.ImportPermissionState

/** Release has no direct capture service or privilege; preview route is not reachable. */
@Suppress("UNUSED_PARAMETER")
internal object DirectImportPlatform {
    fun snapshot(c:Context)=ImportPermissionSnapshot(ImportPermissionState.UNKNOWN)
    fun settings(c:Context)=false
    fun advanced(c:Context)=false
    fun recover(c:Context)=false
    fun supported(pkg:String)=false
    fun installed(c:Context,pkg:String)=false
    fun startSource(c:Context,pkg:String)=false
}
