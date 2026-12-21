package com.myanmar.ledger2d.feature.cherryai

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.*

/** Only the single 160 px render is needed outside the chat destination. */
@Composable internal fun CherryEntryIcon(modifier:Modifier=Modifier) {
    Image(bitmap=ImageBitmap.imageResource(R.drawable.living_cherry_home),
        contentDescription=null, modifier=modifier, filterQuality=FilterQuality.Low)
}

internal class CherryArt(val main:ImageBitmap,val small:ImageBitmap,val stem:ImageBitmap,
    val leaf:ImageBitmap,val bloom:ImageBitmap)

internal val LocalCherryArt=compositionLocalOf<State<CherryArt?>?>{null}

// One decode per stage. The header and the short entrance overlay share these references.
@Composable internal fun rememberCherryArt():State<CherryArt?> {
    val resources=LocalContext.current.applicationContext.resources
    return produceState<CherryArt?>(null,resources){
        value=withContext(Dispatchers.IO){
            fun part(@androidx.annotation.DrawableRes id:Int)=BitmapFactory.decodeResource(resources,id)?.asImageBitmap()
            CherryArt(part(R.drawable.living_cherry_main)?:return@withContext null,
                part(R.drawable.living_cherry_small)?:return@withContext null,
                part(R.drawable.living_cherry_stem)?:return@withContext null,
                part(R.drawable.living_cherry_leaf)?:return@withContext null,
                part(R.drawable.living_cherry_bloom)?:return@withContext null)
        }
    }
}

/** Only the request reducer changes activity. The clock animates the current expression. */
internal data class CherryPose(val open:Float,val tilt:Float,val gaze:Float,val curve:Float,
    val smileEyes:Boolean,val glow:Float,val bob:Float,val sway:Float,val bloom:Float,
    val glance:Float)

internal fun cherryPose(state:CherryActivity,elapsed:Float,moving:Boolean):CherryPose {
    val t=if(moving)elapsed.coerceAtLeast(0f) else 0f
    val drift=sin(1.9635f*t)
    val pulse=if(moving)(1-cos(t*4.1f))/2 else 0f
    val celebrating=state==CherryActivity.Done&&t<1.65f
    val nod=if(celebrating&&moving&&t<.58f)sin(t/.58f*PI.toFloat()) else 0f
    val blink=(1f-abs(t%4.8f-3.61f)/.119f).coerceIn(0f,1f)
    val tilt=when(state){
        CherryActivity.Typing->-6.4f
        CherryActivity.Waiting->8.5f
        CherryActivity.Failed->-3.8f
        CherryActivity.Streaming->.5f
        else->4.2f
    }
    val gaze=when(state){
        CherryActivity.Typing->3.2f
        CherryActivity.Waiting->-2f
        CherryActivity.Tool->-1f
        else->0f
    }
    val glance=when(state){
        CherryActivity.Typing->.86f*sin(4.7f*t)
        CherryActivity.Waiting->2.3f*cos(2.1f*t)
        CherryActivity.Tool->1.55f*sin(2.8f*t)
        else->.4f*sin(.98f*t)
    }
    val smile=when(state){
        CherryActivity.Waiting,CherryActivity.Connecting,CherryActivity.Tool,CherryActivity.Stopped->0f
        CherryActivity.Typing->.82f
        CherryActivity.Failed->-2.8f
        CherryActivity.Streaming->2.6f+1.25f*sin(11f*t)
        else->if(celebrating)5.2f else 2.6f
    }
    val eyes=when{
        state==CherryActivity.Stopped&&t<1.0f->0f
        state==CherryActivity.Failed->.66f
        state==CherryActivity.Typing->.83f
        else->1f
    }
    return CherryPose(eyes*(1-blink),tilt+1.26f*drift,gaze,smile,celebrating,
        pulse,-1.26f*drift+3.35f*nod,2.55f*sin(t*1.97f)-3.6f*nod,nod,glance)
}

private fun CherryPose.from(old:CherryPose,amount:Float):CherryPose {
    if(amount>=1f)return this
    val f=amount*amount*(3f-2f*amount)
    fun mix(a:Float,b:Float)=a+(b-a)*f
    return copy(tilt=mix(old.tilt,tilt),gaze=mix(old.gaze,gaze),curve=mix(old.curve,curve),
        glance=mix(old.glance,glance),sway=mix(old.sway,sway),bob=mix(old.bob,bob))
}

private class DrawnExpression(var pose:CherryPose)

@Composable internal fun CherryFruit(activity:CherryActivity,modifier:Modifier,motion:Boolean) {
    val art=LocalCherryArt.current?.value
    val target=modifier.semantics{contentDescription=activity.label}
    if(art==null){
        CherryEntryIcon(target)
        return
    }
    val elapsed=remember(activity){mutableFloatStateOf(0f)}
    val previous=remember{DrawnExpression(cherryPose(activity,0f,false))}
    val startPose=remember(activity,motion){previous.pose}
    LaunchedEffect(activity,motion){
        if(!motion)return@LaunchedEffect
        val offset=elapsed.floatValue
        val start=withFrameNanos{it}
        while(true){
            // Time is read only during draw. The list and input don't recompose per frame.
            elapsed.floatValue=offset+(withFrameNanos{it}-start)/1_000_000_000f
            delay(if(activity==CherryActivity.Idle||elapsed.floatValue>2f&&
                (activity==CherryActivity.Done||activity==CherryActivity.Stopped))34L else 16L)
        }
    }
    Spacer(target.drawWithCache{
        val unit=size.minDimension/100f
        val compact=size.minDimension<64.dp.toPx()
        val ice=when(activity){
            CherryActivity.Failed->Color(0xffffc7a3)
            CherryActivity.Tool,CherryActivity.Waiting->Color(0xffe5dfff)
            else->Color(0xffe5f4ff)
        }
        val shadow=Brush.radialGradient(listOf(Color(0x60501b20),Color.Transparent),Offset(46f,96f),31f)
        val glow=Brush.radialGradient(listOf(ice.copy(.45f),Color(0x42669fff),Color.Transparent),Offset.Zero,6f)
        val eyeStroke=Stroke(if(compact)2.8f else 1.86f,cap=StrokeCap.Round)
        val lipStroke=Stroke(if(compact)1.6f else .72f,cap=StrokeCap.Round)
        val soft=Stroke(1.75f,cap=StrokeCap.Round)
        val curve=Path()
        val beacon=Brush.radialGradient(listOf(Color(0xffffb179),Color.Transparent),Offset.Zero,7f)
        fun DrawScope.layer(bitmap:ImageBitmap,x:Int,y:Int,w:Int,h:Int){
            drawImage(image=bitmap,dstOffset=IntOffset(x,y),dstSize=IntSize(w,h),filterQuality=FilterQuality.Low)
        }
        fun DrawScope.eye(x:Float,pose:CherryPose){
            translate(x+pose.glance,59f+pose.gaze){
                scale(1f,1.23f,Offset.Zero){drawCircle(glow,6f,Offset.Zero,alpha=.81f+pose.glow*.19f)}
                if(pose.smileEyes||pose.open<.18f){
                    curve.reset()
                    curve.moveTo(-2.85f,.5f)
                    curve.quadraticTo(0f,if(pose.smileEyes)-4.2f else 1.8f,2.85f,.5f)
                    drawPath(curve,ice,style=eyeStroke)
                }else{
                    val extent=3f*pose.open
                    val top=Offset(0f,-extent)
                    val bottom=Offset(0f,extent)
                    val width=if(compact)3.9f else 2.64f
                    drawLine(Color(0x556bacff),top,bottom,width+1.12f,StrokeCap.Round)
                    drawLine(ice,top,bottom,width,StrokeCap.Round)
                    drawLine(Color(0xfff6fbff),top,bottom,width*.66f,StrokeCap.Round)
                }
            }
        }
        onDrawBehind{
            if(unit<=0f)return@onDrawBehind
            val t=if(motion)elapsed.floatValue else 0f
            val pose=cherryPose(activity,t,motion).from(startPose,if(motion)t/.22f else 1f)
            previous.pose=pose
            scale(unit,unit,Offset.Zero){
                if(!compact)scale(1f,.11f,Offset(46f,96f)){drawCircle(shadow,31f,Offset(46f,96f))}
                translate(-2f,2.35f+pose.bob){
                    rotate(pose.tilt,Offset(52f,55f)){
                        rotate(.62f*pose.sway,Offset(76f,45f)){layer(art.small,55,38,43,45)}
                        layer(art.main,6,27,67,65)
                        layer(art.stem,30,9,52,40)
                        rotate(pose.sway,Offset(50.5f,11.2f)){layer(art.leaf,7,0,46,22)}
                        scale(1f+.14f*pose.bloom,Offset(67.1f,17.1f)){layer(art.bloom,60,10,14,14)}
                        eye(28.24f,pose)
                        eye(49.76f,pose)
                        val y=66.85f+pose.gaze*.43f
                        val half=if(pose.curve<1f)3.1f else 3.9f
                        val x=39f+pose.glance
                        curve.reset()
                        curve.moveTo(x-half,y)
                        curve.quadraticTo(x,y+pose.curve,x+half,y)
                        drawPath(curve,Color(0x55ff9963),style=soft)
                        drawPath(curve,Color(0xfffff3e9),style=lipStroke)
                        if(!compact&&(activity==CherryActivity.Tool||activity==CherryActivity.Connecting)){
                            val dx=16f*sin(3.8f*t)
                            translate(39f+dx,75.3f-.000022f*dx*dx*dx*dx){
                                scale(1f,.28f,Offset.Zero){drawCircle(beacon,7f,Offset.Zero,alpha=.73f)}
                            }
                        }
                    }
                }
            }
        }
    })
}
