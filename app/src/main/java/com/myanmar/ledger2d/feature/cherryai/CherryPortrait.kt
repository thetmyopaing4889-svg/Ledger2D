package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.R
import kotlinx.coroutines.delay
import kotlin.math.*

/** The request reducer owns activity. Only the facial pose and decorative motion use time. */
internal data class CherryPose(val open:Float,val tilt:Float,val gaze:Float,val curve:Float,
    val smileEyes:Boolean,val glow:Float,val bob:Float,val sway:Float,val bloom:Float)

internal fun cherryPose(state:CherryActivity,elapsed:Float,moving:Boolean):CherryPose {
    val t=if(moving)elapsed.coerceAtLeast(0f) else 0f
    val drift=sin(1.63f*t)
    val pulse=if(moving)(1-cos(t*4.1f))/2 else 0f
    val lost=state==CherryActivity.Failed
    val celebrating=state==CherryActivity.Done&&t<1.65f
    val nod=if(celebrating)sin(min(1f,t/.58f)*PI.toFloat()) else 0f
    val blink=if(moving)(1f-abs(t%4.8f-3.61f)/.127f).coerceIn(0f,1f) else 0f
    val tilt=when(state){
        CherryActivity.Typing->-5.5f
        CherryActivity.Waiting->4f
        CherryActivity.Failed->-3.8f
        else->0f
    }
    val gaze=when(state){
        CherryActivity.Typing->2f
        CherryActivity.Waiting->-2.2f
        CherryActivity.Tool->-1f
        else->0f
    }
    val smile=when(state){
        CherryActivity.Waiting,CherryActivity.Connecting,CherryActivity.Tool->.8f
        CherryActivity.Stopped->0f
        CherryActivity.Failed->-2.8f
        CherryActivity.Streaming->5.8f+1.6f*sin(8.5f*t)
        else->6.3f
    }
    val eyes=when{
        state==CherryActivity.Stopped&&t<1.0f->0f
        lost->.66f
        else->1f
    }
    return CherryPose(eyes*(1-blink),tilt+.6f*drift,gaze,smile,celebrating,
        pulse,-1.24f*drift+2.1f*nod,2.6f*sin(t*1.97f),nod)
}

@Composable internal fun CherryFruit(activity:CherryActivity,modifier:Modifier,motion:Boolean,entrance:Float=1f) {
    val main=ImageBitmap.imageResource(R.drawable.living_cherry_main)
    val small=ImageBitmap.imageResource(R.drawable.living_cherry_small)
    val stem=ImageBitmap.imageResource(R.drawable.living_cherry_stem)
    val leaf=ImageBitmap.imageResource(R.drawable.living_cherry_leaf)
    val bloom=ImageBitmap.imageResource(R.drawable.living_cherry_bloom)
    val elapsed=remember(activity){mutableFloatStateOf(0f)}
    LaunchedEffect(activity,motion){
        if(!motion)return@LaunchedEffect
        val offset=elapsed.floatValue
        val start=withFrameNanos{it}
        while(true){
            // Read in draw only. Leave the composer, list and chat state out of the animation loop.
            elapsed.floatValue=offset+(withFrameNanos{it}-start)/1_000_000_000f
            delay(if(activity==CherryActivity.Idle)34L else 20L)
        }
    }
    val arrival by rememberUpdatedState(entrance)
    Spacer(modifier.semantics{contentDescription=activity.label}.drawWithCache{
        val unit=size.minDimension/100f
        val compact=size.minDimension<64.dp.toPx()
        val center=Offset(50f,50f)
        val rose=Color(0xffff477f)
        val ice=when(activity){
            CherryActivity.Failed->Color(0xffffb583)
            CherryActivity.Tool->Color(0xffb59aff)
            CherryActivity.Done->Color(0xff98f8d8)
            else->Color(0xff76dfff)
        }
        val halo=Brush.radialGradient(listOf(rose.copy(.18f),Color.Transparent),Offset(49f,56f),47f)
        val shadow=Brush.radialGradient(listOf(Color(0x425b0e37),Color.Transparent),Offset(41f,95.8f),30f)
        val iris=Brush.verticalGradient(listOf(Color.White,ice),56f,66f)
        val left=Offset(24.5f,61.3f)
        val right=Offset(48f,61.3f)
        val cheeks=Brush.radialGradient(listOf(Color(0x96ff477e),Color.Transparent),Offset.Zero,6f)
        val glow=Brush.radialGradient(listOf(ice.copy(.36f),Color.Transparent),Offset.Zero,10f)
        val ring=Brush.sweepGradient(listOf(Color.Transparent,ice.copy(.94f),Color.White),center)
        val stroke=Stroke(if(compact)3f else 2.25f,cap=StrokeCap.Round)
        val soft=Stroke(4f,cap=StrokeCap.Round)
        val curve=Path()
        fun DrawScope.layer(bitmap:ImageBitmap,x:Int,y:Int,w:Int,h:Int){
            drawImage(image=bitmap,dstOffset=IntOffset(x,y),dstSize=IntSize(w,h),filterQuality=FilterQuality.Medium)
        }
        fun DrawScope.eye(eye:Offset,sign:Float,pose:CherryPose){
            if(!compact)translate(eye.x+3.3f*sign,68.4f){
                scale(1f,.47f,Offset.Zero){drawCircle(cheeks,6f,Offset.Zero)}
            }
            translate(eye.x,eye.y+pose.gaze){
                drawCircle(glow,10f,Offset.Zero,alpha=.75f+pose.glow*.25f)
                if(pose.smileEyes||pose.open<.18f){
                    curve.reset()
                    curve.moveTo(-4f,.7f)
                    curve.quadraticTo(0f,if(pose.smileEyes)-5.3f else 3.3f,4f,.7f)
                    drawPath(curve,if(pose.smileEyes)ice else Color(0xffffd3e7),style=stroke)
                }else{
                    val radius=if(compact)3.3f else 2.95f
                    val height=(2.75f+radius)*pose.open
                    scale(1f,pose.open,Offset.Zero){
                        drawLine(ice,Offset(0f,-2.75f),Offset(0f,2.75f),radius*2+2.5f,StrokeCap.Round,alpha=.23f)
                        translate(-eye.x,-eye.y){
                            drawLine(iris,eye-Offset(0f,2.75f),eye+Offset(0f,2.75f),radius*2,StrokeCap.Round)
                            drawLine(Color.White.copy(.55f),eye-Offset(0f,2.75f),eye+Offset(0f,2.75f),radius*1.12f,StrokeCap.Round)
                        }
                    }
                    if(!compact)drawCircle(Color.White,1.18f*pose.open,Offset(-.88f,-height*.56f))
                }
            }
        }
        onDrawBehind{
            if(unit<=0f)return@onDrawBehind
            val t=if(motion)elapsed.floatValue else 0f
            val pose=cherryPose(activity,t,motion)
            scale(unit,unit,Offset.Zero){
                drawCircle(halo,47f,Offset(49f,56f))
                if(!compact)scale(1f,.12f,Offset(41f,95.8f)){drawCircle(shadow,30f,Offset(41f,95.8f))}
                if(!compact&&(activity==CherryActivity.Tool||activity==CherryActivity.Connecting)){
                    rotate(t*105f,center){
                        drawArc(ring,215f,142f,false,Offset(2f,2f),Size(96f,96f),alpha=.57f,style=Stroke(1f,cap=StrokeCap.Round))
                    }
                }
                if(arrival<1f){
                    val a=arrival.coerceIn(0f,1f)
                    repeat(16){i->
                        val angle=i*.3926991f+.6f*a
                        val distance=66f-46f*a
                        val petal=center+Offset(cos(angle),sin(angle))*distance
                        rotate(i*37f+100f*a,petal){
                            drawOval(if(i%2==0)Color(0xfffa82b2) else Color(0xffc19bff),
                                petal-Offset(1.65f,2.9f),Size(3.3f,5.8f),alpha=1-a)
                        }
                    }
                }
                translate(0f,pose.bob){
                    rotate(pose.tilt,Offset(45f,59f)){
                        layer(small,52,32,47,48)
                        layer(main,2,28,70,69)
                        layer(stem,31,3,51,44)
                        rotate(pose.sway,Offset(56f,13f)){layer(leaf,12,1,48,23)}
                        scale(1f+.14f*pose.bloom,Offset(59.6f,14.7f)){layer(bloom,48,2,29,25)}
                        eye(left,-1f,pose)
                        eye(right,1f,pose)
                        val y=if(pose.curve<1f)69f else 67.2f
                        val half=if(pose.curve<1f)3.3f else 4.75f
                        curve.reset()
                        curve.moveTo(36.25f-half,y)
                        curve.quadraticTo(36.25f,y+pose.curve,36.25f+half,y)
                        drawPath(curve,Color(0x33ff5eaa),style=soft)
                        drawPath(curve,Color(0xffffd7ed),style=stroke)
                    }
                }
            }
        }
    })
}
