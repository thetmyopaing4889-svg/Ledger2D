@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.myanmar.ledger2d.feature.main

import android.animation.ValueAnimator
import android.widget.Toast
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.myanmar.cherrydirectcapture.DirectImportPlatform
import com.myanmar.ledger2d.core.design.AppColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** No capture token is created by the menu, permission checks, or settings. */
@Composable internal fun CherryImportAction(enabled:Boolean,resuming:Boolean,onImport:(String?)->Unit){
    val c=LocalContext.current
    val view=LocalView.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val scope=rememberCoroutineScope()
    val callback by rememberUpdatedState(onImport)
    val allowed by rememberUpdatedState(enabled)
    var snapshot by remember{mutableStateOf(DirectImportPlatform.snapshot(c))}
    var busy by remember{mutableStateOf(false)}
    var popup by remember{mutableStateOf(false)}
    var expanded by remember{mutableStateOf(false)}
    var dialog by remember{mutableStateOf("")}
    val diameter=((LocalConfiguration.current.screenWidthDp-104)/2).coerceIn(28,46).dp
    var pending by remember{mutableStateOf<Job?>(null)}
    val ring=remember{Animatable(-1f)}
    fun close(){
        expanded=false
    }
    fun refresh():ImportPermissionSnapshot=DirectImportPlatform.snapshot(c).also{snapshot=it}
    fun unavailable(){
        Toast.makeText(c,"Import မရနိုင်သေးပါ။ ထပ်နှိပ်၍ စမ်းပါ။",Toast.LENGTH_SHORT).show()
    }
    fun launch(pkg:String){
        val now=refresh()
        if(allowed&&now.canReveal&&DirectImportPlatform.supported(pkg)&&DirectImportPlatform.installed(c,pkg))callback(pkg) else unavailable()
    }
    fun check(recoveryActionShown:Boolean){
        if(busy||!allowed||!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))return
        val first=refresh()
        val action=importNext(first)
        when(action){
            ImportNext.SETUP->{dialog="setup";return}
            ImportNext.RETRY->{unavailable();return}
            ImportNext.RECOVER->if(!canRequestImportRecovery(first,recoveryActionShown)){
                // Permission changed since the rendered button. Show the explicit recovery action.
                Toast.makeText(c,"စာဖမ်းခွင့် ပြန်ဖွင့်ရန် Import ကို နှိပ်ပါ။",Toast.LENGTH_SHORT).show();return
            }
            else->Unit
        }
        busy=true
        pending=scope.launch{
            try{
                // This is a foreground, explicitly labelled re-enable tap; never on resume.
                if(action==ImportNext.RECOVER){
                    val now=refresh()
                    if(!now.canReveal&&now.state!=ImportPermissionState.CONNECTING){
                        if(!allowed||!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)||
                            !canRequestImportRecovery(now,recoveryActionShown)||!DirectImportPlatform.recover(c)){
                            refresh();unavailable();return@launch
                        }
                    }
                }
                if(ValueAnimator.areAnimatorsEnabled())delay(520)
                var now=refresh()
                var tries=0
                while(tries<20&&(now.state==ImportPermissionState.CONNECTING||
                    action==ImportNext.RECOVER&&now.recoverable)){
                    delay(400);now=refresh();tries++
                }
                if(allowed&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){
                    if(refresh().canReveal){popup=true;expanded=true}
                    else unavailable()
                }
            }finally{busy=false}
        }
    }
    LaunchedEffect(busy){
        if(busy&&ValueAnimator.areAnimatorsEnabled()){
            while(true){ring.snapTo(0f);ring.animateTo(1f,tween(520))}
        }else ring.snapTo(-1f)
    }
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,event->
            when(event){
                Lifecycle.Event.ON_RESUME->{refresh()}
                Lifecycle.Event.ON_PAUSE->{pending?.cancel();busy=false;expanded=false;popup=false;dialog=""}
                else->Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer);pending?.cancel()}
    }
    LaunchedEffect(snapshot.state){
        if(snapshot.state==ImportPermissionState.CONNECTING){
            repeat(20){delay(400);if(refresh().state!=ImportPermissionState.CONNECTING)return@LaunchedEffect}
        }
    }
    LaunchedEffect(enabled,resuming){
        if(!enabled||resuming){pending?.cancel();busy=false;expanded=false;popup=false;dialog=""}
    }
    LaunchedEffect(expanded){
        if(!expanded&&popup){if(ValueAnimator.areAnimatorsEnabled())delay(280);popup=false}
    }
    val description=when{
        busy->"အသုံးပြုခွင့် စစ်ဆေးနေသည်"
        resuming->"ယခင် Import ဆက်လုပ်ရန်"
        snapshot.canReveal->"အသုံးပြုရန် အဆင်သင့်"
        snapshot.recoverable->"စာဖမ်းခွင့် ပြန်ဖွင့်ပြီး Import လုပ်ရန်"
        snapshot.red->"အသုံးပြုခွင့် ပြန်စစ်ရန်"
        else->"အသုံးပြုခွင့် ဖွင့်ရန်"
    }
    val recoveryActionShown=snapshot.recoverable&&!resuming
    Box{
        CherrySignatureImport(enabled,resuming,snapshot.red,busy,ring.value,description,recoveryActionShown){
            if(resuming){callback(null)}
            else if(popup){close()}
            else if(busy){ /* ignore repeated tap */ }
            else check(recoveryActionShown)
        }
        if(popup){
            Popup(alignment=Alignment.CenterEnd,onDismissRequest={close()},
                properties=PopupProperties(focusable=true,dismissOnBackPress=true,dismissOnClickOutside=true,clippingEnabled=true)){
                // Transparent space above the cherry is also the close target. The
                // popup remains confined to the existing header band and does not reflow the editor.
                Row(Modifier.height(52.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(2.dp)){
                    SourceBubble("Viber","com.viber.voip",Color(0xFF7360F2),snapshot.viberInstalled&&snapshot.canReveal,expanded,0,diameter,(diameter+2.dp)*2+(62.dp-diameter)/2){
                        close();launch("com.viber.voip")
                    }
                    SourceBubble("Messenger","com.facebook.orca",Color(0xFF0866FF),DirectImportPlatform.installed(c,"com.facebook.orca")&&snapshot.canReveal,expanded,65,diameter,diameter+2.dp+(62.dp-diameter)/2){
                        close();launch("com.facebook.orca")
                    }
                    Box(Modifier.width(62.dp).fillMaxHeight().clickable(role=Role.Button){close()}
                        .semantics{contentDescription="Import ပိတ်ရန်"})
                }
            }
        }
    }
    if(dialog=="setup")AlertDialog(onDismissRequest={dialog=""},shape=RoundedCornerShape(24.dp),
        title={Text("🍒 Import ဖွင့်ရန်",color=AppColors.PrimaryDeep,fontWeight=FontWeight.Bold)},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            val serviceLabel=c.getString(com.myanmar.ledger2d.R.string.app_name)
            Text("Accessibility Settings → $serviceLabel → Allow ကို ဖွင့်ပါ။")
            Text("ရွေးထားတဲ့ Chat မှာ 🍒 နှိပ်မှသာ မြင်ရတဲ့စာကို ဖုန်းထဲ ရယူမယ်။ Settings မှာ ပြန်ပိတ်နိုင်ပါတယ်။",style=MaterialTheme.typography.bodySmall)
            if(android.os.Build.VERSION.SDK_INT>=30&&!snapshot.special)
                Cherry3DCompactSecondaryButton(onClick={dialog="";if(!DirectImportPlatform.advanced(c))unavailable()}){
                    Text("အထူး Setup")
                }
        }},
        confirmButton={Cherry3DCompactPrimaryButton(onClick={dialog="";if(!DirectImportPlatform.settings(c))unavailable()}){Text("Settings ဖွင့်မည်")}},
        dismissButton={Cherry3DCompactSecondaryButton(onClick={dialog=""}){Text("မလုပ်သေးပါ")}})
}

@Composable private fun SourceBubble(name:String,pkg:String?,color:Color,enabled:Boolean,expanded:Boolean,
    stagger:Long,diameter:Dp,travel:Dp,onClick:()->Unit){
    val c=LocalContext.current
    val density=LocalDensity.current
    val motion=remember{Animatable(0f)}
    LaunchedEffect(expanded){
        if(!ValueAnimator.areAnimatorsEnabled()){motion.snapTo(if(expanded)1f else 0f)}
        else if(expanded){delay(stagger);motion.animateTo(1f,spring(dampingRatio=.52f,stiffness=440f))}
        else motion.animateTo(0f,tween(240))
    }
    val description=when{
        enabled->""
        else->"App သို့မဟုတ် Permission မရနိုင်သေးပါ"
    }
    Box(Modifier.size(diameter).graphicsLayer{
        val p=motion.value
        translationX=with(density){travel.toPx()}*(1f-p)
        scaleX=(.15f+.85f*p).coerceAtLeast(.1f);scaleY=scaleX
        rotationZ=(1f-p)*(-10f)
        alpha=p.coerceIn(0f,1f)*if(enabled)1f else .72f
    }.clip(CircleShape).clickable(enabled=enabled&&expanded,role=Role.Button,onClick=onClick)
        .semantics{contentDescription=name;stateDescription=description},contentAlignment=Alignment.Center){
        SourceOrb(name,pkg,color,diameter-4.dp)
    }
}

/** One circular face, not a launcher tile inside a second ring. */
@Composable private fun SourceOrb(name:String,pkg:String?,color:Color,diameter:Dp){
    val context=LocalContext.current
    val image=remember(pkg){pkg?.let{runCatching{
        context.packageManager.getApplicationIcon(it).toBitmap(128,128).asImageBitmap()
    }.getOrNull()}}
    Box(Modifier.size(diameter).shadow(3.dp,CircleShape).clip(CircleShape)
        .background(Brush.radialGradient(listOf(color.copy(alpha=.55f),color,Color(0xFF40253D)))),contentAlignment=Alignment.Center){
        if(image!=null)Image(image,contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
        else Text(name.take(3),color=Color.White,fontSize=10.sp,fontWeight=FontWeight.Bold,maxLines=1)
        Canvas(Modifier.matchParentSize()){
            drawCircle(Brush.radialGradient(listOf(Color.Transparent,Color.Transparent,Color.Black.copy(alpha=.25f)),center=Offset(size.width*.36f,size.height*.26f),radius=size.width*.80f))
            drawOval(Brush.verticalGradient(listOf(Color.White.copy(alpha=.68f),Color.Transparent)),topLeft=Offset(size.width*.20f,size.height*.10f),size=Size(size.width*.52f,size.height*.26f))
            drawCircle(Color.White.copy(alpha=.55f),style=Stroke(width=.8.dp.toPx()))
        }
    }
}
