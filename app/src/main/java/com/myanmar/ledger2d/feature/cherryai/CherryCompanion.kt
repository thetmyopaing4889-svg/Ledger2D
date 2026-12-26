package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.min

internal enum class CherryActivity(val label:String) {
    Idle("Cherry AI"), Typing("စာရိုက်နေသည်"), Connecting("ချိတ်ဆက်နေသည်"),
    Waiting("စဉ်းစားနေသည်"), Tool("အချက်အလက် စစ်နေသည်"), Streaming("ဖြေနေသည်"),
    Done("အဖြေ သိမ်းပြီးပြီ"), Stopped("ရပ်လိုက်ပြီ"), Failed("မပြီးသေးပါ")
}

internal val LocalCherryAnimation=compositionLocalOf{false}

internal fun cherryStageHeight(screenHeight:Int,focus:Boolean,ime:Boolean,fontScale:Float):Int = when {
    focus||ime||fontScale>1.55f->0
    screenHeight<=0->90 // Window size may be unknown before first layout.
    screenHeight<420->0
    screenHeight<535->76
    else->min(170,screenHeight/5)
}

@Composable internal fun CherryHeader(
    focus:Boolean, reduced:Boolean, activity:CherryActivity, canLeave:Boolean,avatar:Modifier,
    menu:()->Unit,toggle:()->Unit,back:()->Unit
){
    val density=LocalDensity.current
    val ime=WindowInsets.ime.getBottom(density)>0
    val screenHeight=(LocalWindowInfo.current.containerSize.height/density.density).toInt()
    val available=cherryStageHeight(screenHeight,false,ime,density.fontScale)
    val extent=if(focus)0.dp else available.dp
    val moving=LocalCherryAnimation.current&&!reduced
    // A zero-duration animation still waits for a frame. Compact and static layouts resize immediately.
    val height=if(moving&&available>0)animateDpAsState(extent,tween(260),label="companion").value else extent
    val dark=MaterialTheme.colorScheme.background.luminance()<.4f
    val accent=if(dark)Color(0xffea649a) else Color(0xfffc679c)
    val base=MaterialTheme.colorScheme.background
    val ink=MaterialTheme.colorScheme.onBackground
    Surface(color=base,contentColor=ink){
        Column(Modifier.fillMaxWidth().statusBarsPadding()){
            Row(Modifier.fillMaxWidth().heightIn(min=56.dp).padding(horizontal=4.dp),
                verticalAlignment=Alignment.CenterVertically){
                IconButton(menu,enabled=canLeave){Icon(Icons.Outlined.Menu,"စကားဝိုင်း မီနူး")}
                Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
                    if(height<=1.dp){
                        CherryFruit(activity,avatar.size(40.dp),moving)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Cherry AI",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(available>0)IconButton(toggle){Icon(if(focus)Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
                    if(focus)"Cherry ကို အကြီးပြမည်" else "အဖြေအပြည့် ဖတ်မည်")}
                IconButton(back,enabled=canLeave){Icon(Icons.Outlined.ArrowBack,"နောက်သို့")}
            }
            if(height>1.dp){
                Box(Modifier.fillMaxWidth().height(height).drawWithCache{
                    val center=Offset(size.width*.5f,size.height*.53f)
                    val veil=Brush.radialGradient(listOf(accent.copy(alpha=if(dark).21f else .17f),Color.Transparent),
                        center,size.height.coerceAtLeast(1f)*.95f)
                    val fade=Brush.verticalGradient(listOf(base,Color.Transparent,Color.Transparent,base))
                    onDrawBehind{drawRect(veil);drawRect(fade)}
                },contentAlignment=Alignment.Center){
                    CherryFruit(activity,avatar.size(height).clickable(interactionSource=remember { androidx.compose.foundation.interaction.MutableInteractionSource() },indication=null,onClickLabel="အဖြေအပြည့် ဖတ်မည်",onClick=toggle),moving)
                }
            }
        }
    }
}
