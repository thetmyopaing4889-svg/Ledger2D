package com.myanmar.ledger2d.feature.cherryai

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay
import org.json.JSONObject

// A thin highlight only. Never sample, rasterize or blur any ledger or chat content.
@RequiresApi(33)
private fun edgeLight(): (android.graphics.Canvas,Float,Float,Float,Float)->Unit {
    val lamp=RuntimeShader("""
        uniform float2 extent;
        uniform float phase;
        half4 main(float2 p) {
            float2 uv = (p / extent - 0.5) * 2.0;
            float2 dir = float2(cos(phase), sin(phase));
            float k = dot(uv,dir)/max(length(uv),0.001);
            float edge = smoothstep(0.66,1.0,k);
            float prism = smoothstep(0.82,1.0,k);
            float3 tint = mix(float3(0.75,0.46,1.0),float3(1.0,0.33,0.58),prism);
            return half4(tint*edge,edge);
        }
    """.trimIndent())
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;shader=lamp}
    return {canvas,w,h,stroke,phase->
        lamp.setFloatUniform("extent",w,h)
        lamp.setFloatUniform("phase",phase)
        paint.strokeWidth=stroke
        val d=stroke/2f
        canvas.drawRoundRect(d,d,w-d,h-d,h*.5f,h*.5f,paint)
    }
}

@Composable internal fun Modifier.cherryGlass(radius:Int=22):Modifier {
    val colors=MaterialTheme.colorScheme
    val night=colors.background.luminance()<.4f
    val shape=RoundedCornerShape(radius.dp)
    val surface=if(night)Color(0xff312335) else Color.White
    val tint=if(night)Color(0xff241b2a) else Color(0xfffff1f6)
    val rim=if(night)Color(0x56ffcaec) else Color(0x50c46592)
    return clip(shape).background(Brush.linearGradient(listOf(surface.copy(.96f),tint.copy(.86f))))
        .border(1.dp,Brush.linearGradient(listOf(rim,Color.White.copy(if(night).09f else .90f),rim)),shape)
}

@Composable internal fun CherryLiveStatus(message:String,active:Boolean){
    if(message.isBlank())return
    if(!active){
        Text(message,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(vertical=6.dp))
        return
    }
    val moving=LocalCherryAnimation.current
    val lamp=remember(moving){
        if(moving&&Build.VERSION.SDK_INT>=33)runCatching{edgeLight()}.getOrNull() else null
    }
    val time=remember{mutableFloatStateOf(0f)}
    LaunchedEffect(moving){
        if(moving){
            val start=withFrameNanos{it}
            while(true){
                time.floatValue=(withFrameNanos{it}-start)/1_000_000_000f
                delay(34)
            }
        }
    }
    Row(Modifier.padding(vertical=6.dp).semantics{liveRegion=LiveRegionMode.Polite}
        .cherryGlass(100).drawWithCache {
            val line=1.45.dp.toPx()
            onDrawWithContent{
                drawContent()
                if(lamp!=null&&size.minDimension>line)drawIntoCanvas{c->
                    if(c.nativeCanvas.isHardwareAccelerated)lamp(c.nativeCanvas,size.width,size.height,line,time.floatValue*2.45f)
                }
            }
        }.padding(horizontal=14.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
        val color=MaterialTheme.colorScheme.secondary
        Canvas(Modifier.size(24.dp,14.dp)){
            repeat(3){i->
                val wave=if(moving)kotlin.math.sin(time.floatValue*5f-i*1.13f) else 0f
                drawCircle(color.copy(alpha=.72f+.25f*wave),2.05.dp.toPx(),
                    androidx.compose.ui.geometry.Offset((i+.5f)*size.width/3f,center.y-1.8.dp.toPx()*wave))
            }
        }
        Spacer(Modifier.width(9.dp))
        Text(message,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
    }
}

@Composable internal fun RowScope.CherryComposerField(value:String,enabled:Boolean,update:(String)->Unit){
    val clear=Color.Transparent
    val configuration=androidx.compose.ui.platform.LocalConfiguration.current
    val density=androidx.compose.ui.platform.LocalDensity.current
    val short=configuration.screenHeightDp<480 || density.fontScale>1.4f
    val typing=WindowInsets.ime.getBottom(density)>0
    OutlinedTextField(value,update,shape=RoundedCornerShape(26.dp),placeholder={Text("Cherry ကို မေးပါ…")},
        modifier=Modifier.weight(1f).cherryGlass(26),enabled=enabled,maxLines=if(short&&typing)2 else 4,
        colors=OutlinedTextFieldDefaults.colors(unfocusedBorderColor=clear,disabledBorderColor=clear,
            focusedBorderColor=MaterialTheme.colorScheme.secondary.copy(.48f)))
}

@Composable internal fun CherrySend(busy:Boolean,enabled:Boolean,click:()->Unit){
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val moving=LocalCherryAnimation.current
    val amount by animateFloatAsState(if(moving&&pressed).91f else 1f,tween(110),label="send")
    val wine=if(busy)Color(0xff4b2547) else Color(0xffa91549)
    val shine=if(busy)Color(0xff774d78) else Color(0xffdc315d)
    val shape=androidx.compose.foundation.shape.CircleShape
    IconButton(onClick=click,enabled=enabled,interactionSource=source,
        modifier=Modifier.size(50.dp).graphicsLayer{scaleX=amount;scaleY=amount}
            .clip(shape).background(Brush.verticalGradient(listOf(shine,wine)),alpha=if(enabled)1f else .42f)){
        Icon(if(busy)Icons.Outlined.Stop else Icons.Outlined.ArrowUpward,if(busy)"ရပ်မယ်" else "ပို့မယ်",tint=Color.White)
    }
}

/** Latest approved native result only. Never parse commands or create actions from answer text. */
internal data class CherryReportCard(val scope:String,val totals:List<Pair<String,String>>,val details:List<Pair<String,String>>){
    companion object {
        fun from(r:JSONObject,description:String):CherryReportCard?=runCatching {
            require(r.optString("scope")==CherryAgentReport.scope&&r.optString("status")=="ok"&&description.isNotBlank())
            val a=r.getJSONObject("action")
            require(CherryAgentReport.validAction(a)&&r.getLong("observedAt")>0)
            fun count(key:String)=(r.get(key) as Int).also{require(it>=0)}.toString()
            val countKey=if(a.getString("view")=="REPORT")"draws" else "rows"
            if(count(countKey)=="0"){
                return@runCatching CherryReportCard(description,listOf("စာရင်း" to "မရှိသေးပါ"),emptyList())
            }
            fun money(key:String):String {
                val number=r.get(key)
                if(number===JSONObject.NULL)return "—"
                require(number is String)
                val amount=number.toLong()
                return java.lang.String.format(java.util.Locale.US,"%,d",amount)+" ကျပ်"
            }
            if(a.getString("view")=="REPORT"){
                CherryReportCard(description,
                    listOf("ထိုးငွေ" to money("stake"),"ကော်မရှင်" to money("commission")),
                    listOf("ပြီးဆုံးပွဲ" to count("completed"),"ရလဒ်စောင့်ပွဲ" to count("pending"),
                        "ပြီးဆုံးပွဲ ပေါက်ကြေး" to money("payout"),"ရရန်" to money("userReceives"),"ပေးရန်" to money("userPays")))
            }else{
                CherryReportCard(description,
                    listOf("ကော်မရှင်" to money("gross"),"ပြန်အမ်းငွေ" to money("rebate"),"အသားတင်" to money("net")),
                    listOf("အတည်ပြုပြီး" to count("confirmed"),"ဆက်စပ်စာရင်းမရှိ" to count("orphans"),"အချက်အလက်ကွဲလွဲ" to count("conflicts")))
            }
        }.getOrNull()
    }
}

@Composable internal fun CherryInlineReport(report:CherryReportCard){
    var expanded by remember(report){mutableStateOf(false)}
    val color=MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().cherryGlass().padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
        Text("ဖုန်းမှ စစ်ထားသောစာရင်း",color=color.secondary,style=MaterialTheme.typography.labelLarge)
        Text(report.scope,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold)
        HorizontalDivider(color=color.onSurface.copy(.1f))
        val rows=if(expanded)report.totals+report.details else report.totals
        for((label,value) in rows){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Text(label,Modifier.weight(.47f),style=MaterialTheme.typography.bodyMedium)
                Text(value,Modifier.weight(.53f),style=MaterialTheme.typography.bodyMedium,
                    textAlign=androidx.compose.ui.text.style.TextAlign.End,fontWeight=FontWeight.SemiBold)
            }
        }
        if(rows.any{it.second=="—"})Text("—  အချက်အလက် မရသေးပါ",style=MaterialTheme.typography.bodySmall)
        if(report.details.isNotEmpty())TextButton({expanded=!expanded},Modifier.align(Alignment.End)){
            Text(if(expanded)"အကျဉ်းချုပ်" else "အသေးစိတ်ကြည့်ရန်")
        }
    }
}
