package com.myanmar.ledger2d.feature.cherryai

import android.animation.ValueAnimator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.roundToInt

// Scoped to the current navigation host. Never saved to a Bundle, archive,
// page ticket or preferences. A different chat or disconnect discards it.
internal class CherryUnsentDraft {
    private var active:String?=null
    private var text=""
    fun hold(chatId:String?,value:String){
        active=chatId?.takeIf{it.isNotBlank()&&value.isNotBlank()}
        text=if(active!=null)value else ""
    }
    fun take(chatId:String?):String{
        val value=if(chatId!=null&&chatId==active)text else ""
        hold(null,"")
        return value
    }
}

/** In-memory navigation state only. No automatic page inclusion. */
internal class CherryOrigin {
    var lastBack="unobserved"
    val unsent=CherryUnsentDraft()
    var entry:Offset?=null
    var entryDp=46
    var opening=false
    var page:CherryPage?=null
    fun takePage():CherryPage?=page.also{page=null}
}
internal val LocalCherryOrigin=staticCompositionLocalOf<CherryOrigin?>{null}
internal fun cherryRailPosition(fraction:Float,travel:Int):Int =
    ((if(fraction.isFinite())fraction.coerceIn(0f,1f) else 0f)*travel.coerceAtLeast(0)).roundToInt()

@Composable internal fun CherryAiHomeEntry(modifier:Modifier=Modifier){
    val open=LocalCherryAiAction.current?:return
    val origin=LocalCherryOrigin.current
    val context=LocalContext.current
    val density=LocalDensity.current
    if(WindowInsets.ime.getBottom(density)>0)return
    val prefs=remember(context){context.applicationContext.getSharedPreferences("cherry_preview_display",android.content.Context.MODE_PRIVATE)}
    val motion=rememberCherryMotion(prefs.getBoolean("reduced",false))
    val touch=remember{MutableInteractionSource()}
    val pressed by touch.collectIsPressedAsState()
    val push by animateFloatAsState(if(pressed&&motion)1f else 0f,tween(if(pressed)85 else 185),label="press")
    val view=LocalView.current
    var fraction by remember{mutableFloatStateOf(prefs.getFloat("home_header_y",0f))}
    // Restrict drag to the free leading gutter between the status bar and
    // the first dashboard card. The opposite gutter belongs to Settings.
    BoxWithConstraints(modifier.width(48.dp)){
        val travel=(constraints.maxHeight-with(density){48.dp.roundToPx()}).coerceAtLeast(0)
        fun persist(){prefs.edit().putFloat("home_header_y",fraction).apply()}
        IconButton(onClick={
            if(origin?.opening!=true){
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                origin?.entryDp=46;origin?.page=null;origin?.opening=true;open()
            }
        },interactionSource=touch,modifier=Modifier
            .offset{IntOffset(0,cherryRailPosition(fraction,travel))}.size(48.dp)
            .onGloballyPositioned{origin?.entry=it.positionInRoot()+Offset(it.size.width/2f,it.size.height/2f)}
            .pointerInput(travel){
                if(travel>0)detectDragGestures(onDragEnd={persist()},onDragCancel={fraction=prefs.getFloat("home_header_y",0f)}){change,delta->
                    change.consume()
                    fraction=((cherryRailPosition(fraction,travel)+delta.y)/travel).coerceIn(0f,1f)
                }
            }
            .semantics{
                contentDescription="Cherry AI"
                customActions=listOf(
                    CustomAccessibilityAction("အပေါ်သို့ ရွှေ့ရန်"){fraction=0f;persist();true},
                    CustomAccessibilityAction("အောက်သို့ ရွှေ့ရန်"){fraction=1f;persist();true}
                )
            }){
            CherryEntryIcon(Modifier.size(46.dp).graphicsLayer{
                scaleX=1f-.045f*push;scaleY=scaleX
            })
        }
    }
}

internal fun cherryTravelDiameter(source:Float,destination:Float,progress:Float):Float =
    source+(destination-source)*progress.coerceIn(0f,1f)

// The avatar travels between two measured points. The chat remains composed
// throughout, so presentation changes never create or resume a request.
@Composable internal fun CherryStage(
    reduced:Boolean,canBack:Boolean,back:()->Unit,
    content:@Composable (avatar:Modifier,leave:()->Unit)->Unit
){
    val origin=LocalCherryOrigin.current
    val life by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val motion=rememberCherryMotion(reduced)
    val enabled=!reduced&&ValueAnimator.areAnimatorsEnabled()
    val art=rememberCherryArt()
    val progress=remember{Animatable(if(enabled&&origin?.opening==true&&origin.entry!=null)0f else 1f)}
    var leaving by remember{mutableStateOf(false)}
    var skipped by remember{mutableStateOf(false)}
    var dock by remember{mutableStateOf(Offset.Zero)}
    var diameter by remember{mutableFloatStateOf(0f)}
    var topLeft by remember{mutableStateOf(Offset.Zero)}
    val latestBack by rememberUpdatedState(back)
    fun leave(){if(canBack&&!leaving)leaving=true}
    BackHandler(enabled=canBack){leave()}
    // Once exit starts, lifecycle/focus changes must not replay the navigation.
    // Capture motion for this exit only. The latest callback is entry-guarded.
    if(leaving){
        LaunchedEffect(Unit){
            if(motion && !skipped && origin?.entry!=null && life.isAtLeast(Lifecycle.State.RESUMED))
                progress.animateTo(0f,tween(205))
            latestBack()
        }
    }else LaunchedEffect(enabled,skipped,life,motion){
        origin?.opening=false
        if(skipped||!enabled)progress.snapTo(1f)
        else if(!life.isAtLeast(Lifecycle.State.RESUMED))return@LaunchedEffect
        else if(!motion)progress.snapTo(1f)
        else if(progress.value<1f)progress.animateTo(1f,tween(345))
    }
    val flying by remember{derivedStateOf{progress.value<1f||leaving}}
    val sourceSize=(origin?.entryDp?:46).dp
    val start=origin?.entry
    val backdrop=MaterialTheme.colorScheme.background
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned{topLeft=it.positionInRoot()}){
        val overlaySize=minOf(170.dp,maxWidth,maxHeight)
        val anchor=Modifier.onGloballyPositioned{
            diameter=it.size.width.toFloat()
            dock=it.positionInRoot()+Offset(it.size.width/2f,it.size.height/2f)
        }.alpha(if(flying&&start!=null)0f else 1f)
        CompositionLocalProvider(LocalCherryArt provides art,LocalCherryAnimation provides (motion&&!flying)){
            Box(Modifier.fillMaxSize()){content(anchor,::leave)}
            if(flying&&start!=null){
                // Fade the surface while the icon travels directly to its measured slot.
                // Progress invalidates only the backdrop and transform, never the chat.
                Box(Modifier.fillMaxSize().drawBehind{
                    drawRect(backdrop,alpha=1f-progress.value)
                }.clickable(onClickLabel="ကျော်မည်"){skipped=true}){
                    CherryFruit(CherryActivity.Idle,Modifier.size(overlaySize).graphicsLayer{
                        val t=progress.value
                        val end=if(diameter>0f)dock else start
                        val point=lerp(start,end,t)-topLeft
                        translationX=point.x-size.width/2
                        translationY=point.y-size.height/2
                        val from=sourceSize.toPx()
                        val target=if(diameter>0f)diameter else from
                        val ratio=cherryTravelDiameter(from,target,t)/size.width.coerceAtLeast(1f)
                        scaleX=ratio;scaleY=ratio
                    },false)
                }
            }
        }
    }
}
