package com.myanmar.ledger2d.feature.cherryai

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.cos
import kotlin.math.sin

internal enum class CherryActivity(val label:String) {
    Idle("Cherry AI"), Typing("စာရိုက်နေသည်"), Connecting("ချိတ်ဆက်နေသည်"),
    Waiting("စဉ်းစားနေသည်"), Tool("အချက်အလက် စစ်နေသည်"), Streaming("ဖြေနေသည်"),
    Done("အဖြေ သိမ်းပြီးပြီ"), Stopped("ရပ်လိုက်ပြီ"), Failed("မပြီးသေးပါ")
}

@Composable internal fun CherryFruit(activity:CherryActivity,modifier:Modifier,motion:Boolean,entrance:Float=1f) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val moving=motion && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && ValueAnimator.areAnimatorsEnabled()
    val phase=remember{Animatable(0f)}
    LaunchedEffect(moving,activity){
        phase.snapTo(0f)
        if(moving && activity in setOf(CherryActivity.Connecting,CherryActivity.Tool,CherryActivity.Streaming,CherryActivity.Waiting)){
            phase.animateTo(1f,infiniteRepeatable(tween(850),RepeatMode.Reverse))
        }
    }
    Canvas(modifier.semantics{contentDescription=activity.label}) {
        val k=size.minDimension/100f
        val wave=phase.value
        fun p(x:Float,y:Float)=Offset(x*k,(y-2*wave)*k)
        val red=Color(0xffbc1649)
        val halo=p(47f,56f)
        drawCircle(Brush.radialGradient(listOf(red.copy(alpha=.30f+wave*.13f),Color.Transparent),halo,49*k),49*k,halo)
        if(entrance<1f)repeat(12){i->
            val angle=i*0.523599f
            val r=(65f-34f*entrance)
            drawCircle(if(i%2==0)Color(0xffe778aa)else Color(0xffad8cff),k*(2.7f-entrance),p(50+r*cos(angle),50+r*sin(angle)),alpha=1-entrance)
        }
        val stems=Path().apply{
            moveTo(34*k,47*k);quadraticBezierTo(32*k,20*k,57*k,6*k)
            moveTo(57*k,6*k);quadraticBezierTo(62*k,22*k,79*k,47*k)
        }
        drawPath(stems,Color(0xff644128),style=Stroke(3.2f*k,cap=StrokeCap.Round))
        rotate(-22f,p(36f,14f)){
            drawOval(Brush.linearGradient(listOf(Color(0xffa3d462),Color(0xff356735)),p(19f,7f),p(49f,20f)),p(17f,7f),Size(36*k,14*k))
            drawLine(Color(0xff497d38),p(20f,14f),p(50f,14f),1.2f*k)
        }
        fun fruit(x:Float,y:Float,r:Float){
            val light=p(x-.35f*r,y-.54f*r)
            drawCircle(Brush.radialGradient(listOf(Color(0xffff7198),red,Color(0xff620925)),light,r*1.48f*k),r*k,p(x,y))
            drawOval(Color.White.copy(alpha=.59f),p(x-r*.52f,y-r*.79f),Size(r*.47f*k,r*.17f*k))
        }
        fruit(76f,55f,20f)
        fruit(38f,60f,34f)
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xff3b213a),Color(0xff160e24)),43*k,79*k),
            p(10f,43f),Size(56*k,36*k),androidx.compose.ui.geometry.CornerRadius(16*k))
        val eyes=when(activity){
            CherryActivity.Failed->Color(0xffffbc88)
            CherryActivity.Done->Color(0xff99f4cf)
            CherryActivity.Tool->Color(0xffa8dcff)
            else->Color(0xfffff1f7)
        }
        val gaze=when(activity){CherryActivity.Typing->3f;CherryActivity.Waiting->-2f;else->0f}
        for(x in listOf(25f,51f))drawLine(eyes,p(x+wave,55f+gaze),p(x+wave,if(activity==CherryActivity.Stopped)55.3f else 61f+gaze),4.4f*k,StrokeCap.Round)
        if(activity==CherryActivity.Failed||activity==CherryActivity.Stopped)drawLine(eyes,p(34f,69f),p(42f,69f),2*k,StrokeCap.Round)
        else drawArc(eyes,10f,160f,false,p(32f,63f),Size(12*k,(7+wave*3)*k),style=Stroke(2.2f*k,cap=StrokeCap.Round))
        for(i in 0..4)drawCircle(Color(0xffffbed0),2.6f*k,p(58f+4*cos(i*1.25664f),13f+4*sin(i*1.25664f)))
        drawCircle(Color(0xffffd05c),2*k,p(58f,13f))
    }
}

@Composable internal fun CherryHeader(
    focus:Boolean, reduced:Boolean, activity:CherryActivity, canLeave:Boolean,
    menu:()->Unit, toggle:()->Unit, back:()->Unit
) {
    val compact=focus || WindowInsets.ime.getBottom(LocalDensity.current)>0
    val animate= !reduced && ValueAnimator.areAnimatorsEnabled()
    val intro=remember{Animatable(if(animate)0f else 1f)}
    var skip by remember{mutableStateOf(false)}
    LaunchedEffect(skip,animate){
        if(skip||!animate)intro.snapTo(1f)
        else intro.animateTo(1f,tween(1250,easing=FastOutSlowInEasing))
    }
    Surface(color=MaterialTheme.colorScheme.surface){
        Column(Modifier.fillMaxWidth().statusBarsPadding()){
            Row(Modifier.fillMaxWidth().heightIn(min=56.dp).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton(menu,enabled=canLeave){Icon(Icons.Outlined.Menu,"စကားဝိုင်း မီနူး")}
                Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
                    if(compact)CherryFruit(activity,Modifier.size(35.dp),animate)
                    Text("Cherry AI",style=MaterialTheme.typography.titleMedium,maxLines=1)
                }
                IconButton(toggle){Icon(if(focus)Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
                    if(focus)"Cherry ကို အကြီးပြမည်" else "အဖြေအပြည့် ဖတ်မည်")}
                IconButton(back,enabled=canLeave){Icon(Icons.Outlined.ArrowBack,"နောက်သို့")}
            }
            if(!compact){
                val t=intro.value
                Box(Modifier.fillMaxWidth().height(90.dp),contentAlignment=Alignment.Center){
                    CherryFruit(activity,Modifier.size(86.dp).graphicsLayer{
                        val s=if(t<.6f).48f+t*1.1f else 1.14f-(t-.6f)*.35f
                        scaleX=s;scaleY=s
                        translationY=(1f-t)*22.dp.toPx()
                    }.clickable(onClickLabel=if(t<1)"ကျော်မည်" else "အဖြေအပြည့် ဖတ်မည်"){
                        if(t<1)skip=true else toggle()
                    },animate,t)
                }
            }
        }
    }
}
