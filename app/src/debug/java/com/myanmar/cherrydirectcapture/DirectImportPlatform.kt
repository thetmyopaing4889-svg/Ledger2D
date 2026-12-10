package com.myanmar.cherrydirectcapture

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.myanmar.ledger2d.feature.main.DirectEntryJournal
import com.myanmar.ledger2d.feature.main.ImportPermissionSnapshot
import com.myanmar.ledger2d.feature.main.ImportPermissionState

/** Narrow preview-only bridge. No background action; caller is a foreground user gesture. */
internal object DirectImportPlatform {
    fun snapshot(c:Context):ImportPermissionSnapshot=runCatching{
        ImportPermissionSnapshot(
            ImportPermissionState.valueOf(CapturePermission.status(c).name),
            CapturePermission.special(c),
            c.packageManager.getLaunchIntentForPackage("com.viber.voip")!=null
        )
    }.getOrDefault(ImportPermissionSnapshot(ImportPermissionState.UNKNOWN))
    fun settings(c:Context):Boolean=runCatching{
        c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));true
    }.getOrDefault(false)
    fun advanced(c:Context):Boolean=runCatching{
        if(!com.myanmar.ledger2d.BuildConfig.DEBUG)return settings(c)
        if(android.os.Build.VERSION.SDK_INT<30||DirectEntryJournal.hasPendingCapture(c))return false
        c.startActivity(Intent(c,BatchActivity::class.java).setAction(BatchActivity.SETUP_ACTION));true
    }.getOrDefault(false)
    /** Explicit recovery confirmation in Compose is required before this call. */
    fun recover(c:Context):Boolean=runCatching{
        if(!com.myanmar.ledger2d.BuildConfig.DEBUG)return settings(c)
        !CaptureService.armed()&&CapturePermission.special(c)&&
            CapturePermission.status(c)==PermissionState.Status.DISABLED&&CapturePermission.restoreOwn(c)
    }.getOrDefault(false)

    fun supported(pkg:String):Boolean=MessengerStructure.previewSupported(pkg)
    fun installed(c:Context,pkg:String):Boolean=CapturePolicy.target(pkg)&&runCatching{c.packageManager.getLaunchIntentForPackage(pkg)!=null}.getOrDefault(false)
    /** Explicit source selection; capture itself still requires the overlay tap. */
    fun startSource(c:Context,pkg:String):Boolean {
        val token=DirectEntryJournal.captureToken(c)
        if(token.isEmpty()||CaptureService.armed()||!snapshot(c).canReveal||!supported(pkg))return false
        val launch=c.packageManager.getLaunchIntentForPackage(pkg)?:return false
        return runCatching{
            val scope=c.getSharedPreferences("direct_capture_scope",Context.MODE_PRIVATE)
            // A fresh token may clear only the previous preview capture store, never ledger data.
            if(token==scope.getString("token",""))return false
            CaptureService.endSession()
            CaptureStore(c).use{it.clear()}
            if(!scope.edit().putString("token",token).commit())return false
            if(!CaptureService.beginSession(pkg))return false
            try{c.startActivity(launch);true}catch(e:RuntimeException){CaptureService.endSession();false}
        }.getOrElse{CaptureService.endSession();false}
    }
}
