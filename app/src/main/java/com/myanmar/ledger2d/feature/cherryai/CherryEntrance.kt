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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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

/** One launch only. No persistence or ledger content. */
internal class CherryOrigin {
    var entry:Offset?=null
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
                origin?.page=null;origin?.opening=true;open()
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
            CherryFruit(CherryActivity.Idle,Modifier.size(46.dp).graphicsLayer{
                scaleX=1f+.034f*push;scaleY=1f-.097f*push
            },motion)
        }
    }
}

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
    val progress=remember{Animatable(if(enabled&&origin?.opening==true&&origin.entry!=null)0f else 1f)}
    var leaving by remember{mutableStateOf(false)}
    var skipped by remember{mutableStateOf(false)}
    var dock by remember{mutableStateOf(Offset.Zero)}
    var diameter by remember{mutableFloatStateOf(0f)}
    var topLeft by remember{mutableStateOf(Offset.Zero)}
    val latestBack by rememberUpdatedState(back)
    fun leave(){if(canBack&&!leaving)leaving=true}
    BackHandler(enabled=canBack){leave()}
    LaunchedEffect(leaving,enabled,skipped,life,motion){
        origin?.opening=false
        if(leaving){
            if(motion&&origin?.entry!=null&&life.isAtLeast(Lifecycle.State.RESUMED))
                progress.animateTo(0f,tween(240))
            latestBack()
        }else if(skipped||!enabled)progress.snapTo(1f)
        else if(!life.isAtLeast(Lifecycle.State.RESUMED))return@LaunchedEffect
        else if(!motion)progress.snapTo(1f)
        else if(progress.value<1f)progress.animateTo(1f,tween(1250))
    }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned{topLeft=it.positionInRoot()}){
        val heroSize=minOf(190.dp,maxWidth*.52f,maxHeight*.46f)
        val t=progress.value
        val flying=t<1f||leaving
        val center=Offset(constraints.maxWidth*.5f,constraints.maxHeight*.42f)
        val anchor=Modifier.onGloballyPositioned{
            diameter=it.size.width.toFloat()
            dock=it.positionInRoot()+Offset(it.size.width/2f,it.size.height/2f)
        }.alpha(if(flying)0f else 1f)
        CompositionLocalProvider(LocalCherryAnimation provides (motion&&!flying)){
            Box(Modifier.fillMaxSize()){content(anchor,::leave)}
        }
        if(flying){
            val start=origin?.entry?.minus(topLeft)?:center
            val end=if(diameter>0f)dock-topLeft else center
            val arrival=((t-.55f)/.45f).coerceIn(0f,1f)
            val point=if(leaving)lerp(start,end,t) else lerp(lerp(start,center,(t/.35f).coerceAtMost(1f)),end,arrival)
            val backdrop=MaterialTheme.colorScheme.background
            Box(Modifier.fillMaxSize().clickable(onClickLabel="ကျော်မည်"){skipped=true}){
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()){
                    drawRect(backdrop,alpha=if(leaving)1f-t else 1f-arrival)
                }
                CherryFruit(CherryActivity.Idle,Modifier.size(heroSize).graphicsLayer{
                    translationX=point.x-size.width/2
                    translationY=point.y-size.height/2
                    val base=46.dp.toPx()/size.width.coerceAtLeast(1f)
                    val target=if(diameter>0)diameter/size.width else 1f
                    val pulse=1f+.055f*kotlin.math.sin(((t-.34f)/.21f).coerceIn(0f,1f)*kotlin.math.PI.toFloat())
                    val peak=base+(pulse-base)*(t/.34f).coerceAtMost(1f)
                    val scale=if(leaving)base+(target-base)*t else peak+(target-peak)*arrival
                    scaleX=scale;scaleY=scale
                },motion,if(leaving)1f else (t/.57f).coerceAtMost(1f))
            }
        }
    }
}
