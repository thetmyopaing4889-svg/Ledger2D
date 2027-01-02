package com.myanmar.ledger2d.feature.cherryai

import android.app.Activity
import android.content.ContextWrapper
import android.os.Build
import android.view.WindowManager.LayoutParams
import android.view.ViewTreeObserver
import androidx.compose.runtime.mutableIntStateOf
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

// A host may keep its full measured height but move above the window when
// Android scrolls the focused editor into view. The IME is in window space.
// Keep the visible chat height and move its origin down by the observed pan.
internal fun cherryViewportTop(reserved:Int, windowY:Int):Int =
    -windowY.coerceIn(-reserved,0)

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
internal fun Modifier.cherryViewport(observation:CherryViewportObservation?=null):Modifier {
    val context=LocalContext.current
    val view=LocalView.current
    val window=remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>().firstOrNull()?.window
    }
    DisposableEffect(window) {
        val saved=window?.attributes?.softInputMode
        // Request resize for this destination only. With edge-to-edge the
        // host may still get the entire window and an animated IME inset.
        val mode=LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        val applied=saved?.let { (it and LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()) or mode }
        if(applied!=null)window?.setSoftInputMode(applied)
        onDispose {
            if(saved!=null && window?.attributes?.softInputMode==applied)window?.setSoftInputMode(saved)
        }
    }
    val windowY=remember(view){ mutableIntStateOf(0) }
    DisposableEffect(view) {
        val xy=IntArray(2)
        val observer=view.viewTreeObserver
        // System panning may occur after Compose measured, without a new
        // size or inset event. Sample the host (never the adjusted child).
        val listener=ViewTreeObserver.OnPreDrawListener {
            view.getLocationInWindow(xy)
            windowY.intValue=xy[1]
            true
        }
        observer.addOnPreDrawListener(listener)
        onDispose {
            val live=if(observer.isAlive)observer else view.viewTreeObserver
            if(live.isAlive)live.removeOnPreDrawListener(listener)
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
    return this.background(MaterialTheme.colorScheme.background).cherryWindowLayout(
        keyboard,navigation,{ measured,ime,nav -> height.resolve(bounds,view.rootView.height,measured,ime,nav) },
        { windowY.intValue },observation
    )
}

internal fun Modifier.cherryWindowLayout(
    keyboard:WindowInsets,
    navigation:WindowInsets,
    fullHeight:(Int,Int,Int)->Int,
    hostY:()->Int,
    observation:CherryViewportObservation?=null,
):Modifier = layout { measurable,c ->
    val ime=keyboard.getBottom(this)
    val nav=navigation.getBottom(this)
    val full=fullHeight(c.maxHeight,ime,nav)
    val overlap=cherryBottomOverlap(full,c.maxHeight,ime,nav)
    val child=measurable.measure(c.copy(minHeight=(c.minHeight-overlap).coerceAtLeast(0),maxHeight=c.maxHeight-overlap))
    layout(child.width,child.height+overlap){
        val y=if(ime>nav)hostY() else 0
        val top=if(ime>nav)cherryViewportTop(overlap,y) else 0
        observation?.measured(full,ime,nav,y,top)
        child.placeRelative(0,top)
    }
}

// Keep only the most recent visible IME geometry. No draft, route arguments or persistent state.
internal class CherryViewportObservation {
    private var visible=false
    private var full=0
    private var inset=0
    private var origin=0
    private var offset=0
    private var gap:Int?=null
    fun measured(height:Int,ime:Int,nav:Int,y:Int,top:Int) {
        visible=ime>nav
        if (!visible) return
        if (full!=height || inset!=ime || origin!=y || offset!=top) gap=null
        full=height
        inset=ime
        origin=y
        offset=top
    }
    fun positioned(bottom:Int) {
        if (visible) gap=full-inset-bottom
    }
    fun report():String = if (inset==0) "IME not observed" else
        "Last IME px / window=$full / inset=$inset / hostY=$origin / offset=$offset / composer gap="+(gap?:"unknown")
}
