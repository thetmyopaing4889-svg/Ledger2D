package com.myanmar.ledger2d.feature.cherryai

import android.app.Activity
import android.content.ContextWrapper
import android.os.Build
import android.view.WindowManager.LayoutParams
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

// All inputs are physical pixels. The destination fills the edge-to-edge host.
// A resized host already excludes some or all of the IME. Subtract only overlap.
internal fun cherryBottomOverlap(full:Int, measured:Int, keyboard:Int, navigation:Int):Int {
    val excluded=(full-measured).coerceAtLeast(0)
    return (maxOf(keyboard,navigation)-excluded).coerceIn(0,measured)
}

// On older devices adjustResize can reduce both the host and the decor view.
// Remember the unobscured height for this configuration, not the largest IME.
internal class CherryWindowHeight {
    private var unobscured=0
    fun resolve(bounds:Int?, root:Int, measured:Int, ime:Int, nav:Int):Int {
        if(bounds!=null && bounds>0)return bounds
        if(ime<=nav)unobscured=maxOf(root,measured)
        return maxOf(unobscured,root,measured)
    }
}

@Composable
internal fun Modifier.cherryViewport():Modifier {
    val context=LocalContext.current
    val view=LocalView.current
    val window=remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>().firstOrNull()?.window
    }
    DisposableEffect(window) {
        val saved=window?.attributes?.softInputMode
        // On Android 11+ the host stays fixed. Older Android needs resize
        // to dispatch keyboard insets through WindowInsetsCompat.
        val mode=if(Build.VERSION.SDK_INT>=30) LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            else LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        val applied=saved?.let { (it and LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()) or mode }
        if(applied!=null)window?.setSoftInputMode(applied)
        onDispose {
            if(saved!=null && window?.attributes?.softInputMode==applied)window?.setSoftInputMode(saved)
        }
    }
    val config=LocalConfiguration.current
    val height=remember(window,config.orientation,config.screenWidthDp){CherryWindowHeight()}
    val bounds=remember(window,config) {
        if(Build.VERSION.SDK_INT>=30) window?.windowManager?.currentWindowMetrics?.bounds?.height() else null
    }
    val keyboard=WindowInsets.ime
    val navigation=WindowInsets.navigationBars
    // Paint the whole host, including the gesture area. Read animated insets
    // at measurement time. No additional imePadding on the composer.
    return this.background(MaterialTheme.colorScheme.background).layout { measurable,c ->
        val ime=keyboard.getBottom(this)
        val nav=navigation.getBottom(this)
        val full=height.resolve(bounds,view.rootView.height,c.maxHeight,ime,nav)
        val overlap=cherryBottomOverlap(full,c.maxHeight,ime,nav)
        val child=measurable.measure(c.copy(minHeight=(c.minHeight-overlap).coerceAtLeast(0),maxHeight=c.maxHeight-overlap))
        layout(child.width,child.height+overlap){child.placeRelative(0,0)}
    }
}
