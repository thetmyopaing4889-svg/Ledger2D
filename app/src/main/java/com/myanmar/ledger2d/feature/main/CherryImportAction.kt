@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.myanmar.ledger2d.feature.main

import android.animation.ValueAnimator
import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Phone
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
@Composable internal fun CherryImportAction(enabled:Boolean,resuming:Boolean,onImport:(Boolean)->Unit){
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
    var pending by remember{mutableStateOf<Job?>(null)}
    val ring=remember{Animatable(-1f)}
    fun close(){
        expanded=false
    }
    fun refresh():ImportPermissionSnapshot=DirectImportPlatform.snapshot(c).also{snapshot=it}
    suspend fun reveal(){
        if(!allowed||!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)||!refresh().canReveal)return
        if(ValueAnimator.areAnimatorsEnabled()){
            ring.snapTo(0f);ring.animateTo(1f,tween(520));ring.snapTo(-1f)
        }
        if(allowed&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)&&refresh().canReveal){
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popup=true;expanded=true
        }
    }
    fun check(recover:Boolean=false){
        if(busy||!allowed)return
        busy=true
        pending=scope.launch{
            try{
                if(recover){
                    // Only invoked by the explicit confirmation button. Android may not
                    // tell us whether a disabled service was deliberately turned off.
                    val live=refresh()
                    if(live.state!=ImportPermissionState.READY&&live.state!=ImportPermissionState.CONNECTING&&
                        !DirectImportPlatform.recover(c)){dialog="retry";return@launch}
                }
                var now=refresh()
                if(recover||now.state==ImportPermissionState.CONNECTING){
                    repeat(20){
                        if(!now.canReveal){delay(400);now=refresh()}
                    }
                }
                when(importNext(now)){
                    ImportNext.REVEAL->reveal()
                    ImportNext.CONFIRM_RECOVERY->dialog=if(recover)"retry" else "recover"
                    ImportNext.SETUP->dialog="setup"
                    else->dialog="retry"
                }
            }finally{busy=false;ring.snapTo(-1f)}
        }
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
        snapshot.red->"အသုံးပြုခွင့် ပြန်စစ်ရန်"
        else->"အသုံးပြုခွင့် ဖွင့်ရန်"
    }
    Box{
        CherrySignatureImport(enabled&&!busy,resuming,snapshot.red,busy,ring.value,description){
            if(resuming){callback(false)}
            else if(popup){close()}
            else check()
        }
        if(popup){
            Popup(alignment=Alignment.CenterEnd,onDismissRequest={close()},
                properties=PopupProperties(focusable=true,dismissOnBackPress=true,dismissOnClickOutside=true,clippingEnabled=true)){
                // Transparent space above the cherry is also the close target. The
                // popup remains confined to the existing header band and does not reflow the editor.
                Row(Modifier.height(52.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(2.dp)){
                    SourceBubble("Viber","com.viber.voip",Color(0xFF7661D2),snapshot.viberInstalled&&snapshot.canReveal,expanded,0,144){
                        close();if(refresh().canReveal)dialog="viber" else dialog="retry"
                    }
                    SourceBubble("Messenger","com.facebook.orca",Color(0xFF1674E7),false,expanded,65,98){}
                    SourceBubble("More",null,Color(0xFF956478),true,expanded,130,52){
                        close();dialog="more"
                    }
                    Box(Modifier.width(62.dp).fillMaxHeight().clickable(role=Role.Button){close()}
                        .semantics{contentDescription="Import ပိတ်ရန်"})
                }
            }
        }
    }
    when(dialog){
        "setup"->AlertDialog(onDismissRequest={dialog=""},shape=RoundedCornerShape(24.dp),
            title={Text("🍒 Import အသုံးပြုရန်",color=AppColors.PrimaryDeep,fontWeight=FontWeight.Bold)},
            text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
                Text("Chat စာများရယူရန် Accessibility ခွင့်ပြုချက် လိုအပ်ပါတယ်။")
                Text("ရွေးထားတဲ့ Chat မှာ 🍒 ကို နှိပ်မှသာ မြင်ရသောစာများကို ဖုန်းထဲတွင် ရယူမည်။ Stop နှိပ်၍ ရပ်နိုင်ပြီး Android Settings တွင် ခွင့်ပြုချက်ကို ပြန်ပိတ်နိုင်ပါသည်။",style=MaterialTheme.typography.bodyMedium)
                if(android.os.Build.VERSION.SDK_INT>=30)
                    TextButton(onClick={dialog="advanced"}){Text("အထူး Smart Setup (စမ်းသပ်စနစ်)")}
            }},
            confirmButton={Button(onClick={dialog="";if(!DirectImportPlatform.settings(c))dialog="retry"}){Text("ခွင့်ပြုရန်")}},
            dismissButton={TextButton(onClick={dialog=""}){Text("မလုပ်သေးပါ")}})
        "advanced"->AlertDialog(onDismissRequest={dialog=""},shape=RoundedCornerShape(24.dp),
            title={Text("Smart Setup")},
            text={Text("အထူး System Settings ပြင်နိုင်သော ကျယ်ပြန့်သည့် ခွင့်ပြုချက်ဖြစ်သည်။ မဖြစ်မနေ မလိုပါ။ စမ်းသပ် APK တွင်သာ သုံးပါ။ Wireless Debugging နှင့် ချိတ်ဆက်မှုကို Setup ပြီးလျှင် ပိတ်ပါ။")},
            confirmButton={Button(onClick={dialog="";if(!DirectImportPlatform.advanced(c))dialog="retry"}){Text("ဆက်လုပ်မည်")}},
            dismissButton={TextButton(onClick={dialog="setup"}){Text("ပုံမှန် Settings")}})
        "recover"->AlertDialog(onDismissRequest={dialog=""},shape=RoundedCornerShape(24.dp),
            title={Text("စာဖမ်းယူခွင့် ပြန်ဖွင့်ရန်")},
            text={Text("Accessibility ပိတ်နေပါတယ်။ Cherry ကို ပြန်ဖွင့်ခွင့်ပြုပါက စစ်ဆေးပြီး Import ဆက်လုပ်မည်။ ကိုယ်တိုင်ပိတ်ထားပါက မလုပ်ပါနှင့်။")},
            confirmButton={Button(onClick={dialog="";check(true)}){Text("ပြန်ဖွင့်ပြီး ဆက်လုပ်မည်")}},
            dismissButton={TextButton(onClick={dialog=""}){Text("မလုပ်ပါ")}})
        "retry"->AlertDialog(onDismissRequest={dialog=""},shape=RoundedCornerShape(24.dp),
            title={Text("အသုံးပြုခွင့် ပြန်စစ်ရန်")},
            text={Text("Service ချိတ်ဆက်မှု မပြီးသေးပါ။ ပြန်စစ်နိုင်သည် သို့မဟုတ် Android Settings တွင် ခွင့်ပြုချက်ကို စစ်နိုင်သည်။")},
            confirmButton={Button(onClick={dialog="";check()}){Text("ပြန်စစ်မည်")}},
            dismissButton={TextButton(onClick={dialog="";DirectImportPlatform.settings(c)}){Text("Settings")}})
        "viber"->AlertDialog(onDismissRequest={dialog=""},shape=RoundedCornerShape(24.dp),
            title={Text("Viber")},
            text={Text("ခွင့်ပြုထားသော စမ်းသပ် Chat တစ်ခုကို ရွေးပါ။ 🍒 နှိပ်မှသာ စာဖမ်းမည်။ Chat မပြောင်းပါနှင့်။")},
            confirmButton={Button(onClick={
                dialog=""
                val now=refresh()
                if(allowed&&now.canReveal&&now.viberInstalled)callback(true) else dialog="retry"
            }){Text("Viber ဖွင့်မည်")}},
            dismissButton={TextButton(onClick={dialog=""}){Text("မလုပ်ပါ")}})
        "more"->AlertDialog(onDismissRequest={dialog=""},shape=RoundedCornerShape(24.dp),
            title={Text("အခြား App များ")},
            text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                listOf("Messenger","Messages / SMS","Telegram","WhatsApp","LINE","WeChat").forEach{
                    Text(it+"  •  စမ်းသပ်ရန် ကျန်",color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }},
            confirmButton={TextButton(onClick={dialog=""}){Text("ပိတ်မည်")}})
    }
}

@Composable private fun SourceBubble(name:String,pkg:String?,color:Color,enabled:Boolean,expanded:Boolean,
    stagger:Long,travel:Int,onClick:()->Unit){
    val c=LocalContext.current
    val density=LocalDensity.current
    val motion=remember{Animatable(0f)}
    val icon=remember(pkg){
        pkg?.let{runCatching{c.packageManager.getApplicationIcon(it).toBitmap(64,64).asImageBitmap()}.getOrNull()}
    }
    LaunchedEffect(expanded){
        if(!ValueAnimator.areAnimatorsEnabled()){motion.snapTo(if(expanded)1f else 0f)}
        else if(expanded){delay(stagger);motion.animateTo(1f,spring(dampingRatio=.52f,stiffness=440f))}
        else motion.animateTo(0f,tween(240))
    }
    val description=when{
        enabled->""
        name=="Viber"->"App သို့မဟုတ် Permission မရနိုင်သေးပါ"
        else->"စမ်းသပ်ရန် ကျန်"
    }
    Box(Modifier.size(46.dp).graphicsLayer{
        val p=motion.value
        translationX=with(density){travel.dp.toPx()}*(1f-p)
        scaleX=(.15f+.85f*p).coerceAtLeast(.1f);scaleY=scaleX
        rotationZ=(1f-p)*(-10f)
        alpha=p.coerceIn(0f,1f)*if(enabled)1f else .45f
    }.clip(CircleShape).clickable(enabled=enabled&&expanded,role=Role.Button,onClick=onClick)
        .semantics{contentDescription=name;stateDescription=description},contentAlignment=Alignment.Center){
        Box(Modifier.size(40.dp).shadow(2.dp,CircleShape).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(color.copy(alpha=.72f),color,Color(0xFF4C304C))))
            .border(1.dp,Color.White.copy(alpha=.8f),CircleShape),contentAlignment=Alignment.Center){
            if(icon!=null)Image(icon,contentDescription=null,modifier=Modifier.size(28.dp).clip(CircleShape))
            else Icon(when(name){"Viber"->Icons.Default.Phone;"Messenger"->Icons.Default.ChatBubble;else->Icons.Default.MoreHoriz},
                contentDescription=null,tint=Color.White,modifier=Modifier.size(24.dp))
        }
    }
}
