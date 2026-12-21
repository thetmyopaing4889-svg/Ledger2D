package com.myanmar.ledger2d.feature.cherryai

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/** Decorative work stops when the user leaves the screen or the device needs to conserve power. */
internal fun cherryCanAnimate(reduced:Boolean,foreground:Boolean,enabled:Boolean,powerSave:Boolean,thermal:Int)=
    !reduced && foreground && enabled && !powerSave &&
        (Build.VERSION.SDK_INT<29 || thermal < PowerManager.THERMAL_STATUS_MODERATE)

@RequiresApi(29)
private fun observeCherryThermals(power:PowerManager,change:(Int)->Unit):()->Unit {
    val callback=PowerManager.OnThermalStatusChangedListener{change(it)}
    power.addThermalStatusListener(callback)
    change(power.currentThermalStatus)
    return {power.removeThermalStatusListener(callback)}
}

@Composable internal fun rememberCherryMotion(reduced:Boolean):Boolean {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val foreground=lifecycle.isAtLeast(Lifecycle.State.RESUMED)&&LocalWindowInfo.current.isWindowFocused
    val context=LocalContext.current.applicationContext
    val animations=ValueAnimator.areAnimatorsEnabled()
    if(reduced||!animations||!foreground)return false
    val power=remember(context){context.getSystemService(PowerManager::class.java)}?:return false
    var saving by remember(power){mutableStateOf(power.isPowerSaveMode)}
    var heat by remember(power){mutableIntStateOf(0)}
    DisposableEffect(context,power){
        val receiver=object:BroadcastReceiver(){
            override fun onReceive(context:Context,intent:Intent){saving=power.isPowerSaveMode}
        }
        ContextCompat.registerReceiver(context,receiver,IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        val stop=if(Build.VERSION.SDK_INT>=29) runCatching{observeCherryThermals(power){heat=it}}.getOrNull() else null
        onDispose{
            context.unregisterReceiver(receiver)
            stop?.invoke()
        }
    }
    return cherryCanAnimate(reduced,foreground,animations,saving,heat)
}
