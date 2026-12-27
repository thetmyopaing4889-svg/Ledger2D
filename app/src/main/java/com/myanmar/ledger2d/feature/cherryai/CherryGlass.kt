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

// Bend a decorative, soft-focus light field at the composer rim. The
// shader receives no screen texture. Text, IME and ledger pixels stay sharp.
@RequiresApi(33)
private fun composerLens():(android.graphics.Canvas,Float,Float,Float,Boolean)->Unit {
    val shader=RuntimeShader("""
        uniform float2 sizePx;
        uniform float radius;
        uniform float dark;
        half4 main(float2 p) {
            float2 h = 0.5 * sizePx;
            float2 q = p - h;
            float2 core = max(h - radius, float2(0.0));
            float2 v = q - clamp(q, -core, core);
            float edge = length(v) / max(radius, 1.0);
            float curve = smoothstep(0.52, 1.0, edge);
            float2 n = v / max(length(v), 1.0);
            float2 uv = (p - n * curve * radius * 0.36) / sizePx;
            float soft = 1.0 - smoothstep(0.0, 0.58, abs(uv.x - 0.15 - uv.y * 0.19));
            float shine = pow(max(0.0, dot(n, float2(-0.6,-0.8))), 4.0);
            float a = soft * 0.095 + curve * (0.025 + shine * 0.16);
            float3 rose = mix(float3(0.89,0.34,0.54),float3(1.0,0.68,0.82),dark);
            return half4(mix(rose,float3(1.0),shine) * a,a);
        }
    """.trimIndent())
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.shader=shader}
    return { canvas,w,h,r,dark->
        shader.setFloatUniform("sizePx",w,h)
        shader.setFloatUniform("radius",r)
        shader.setFloatUniform("dark",if(dark)1f else 0f)
        canvas.drawRoundRect(0f,0f,w,h,r,r,paint)
    }
}

@Composable internal fun Modifier.cherryGlass(radius:Int=22):Modifier {
    val colors=MaterialTheme.colorScheme
    val night=colors.background.luminance()<.4f
    val shape=RoundedCornerShape(radius.dp)
    val surface=if(night)Color(0xff312335) else Color.White
    val tint=if(night)Color(0xff241b2a) else Color(0xfffff1f6)
    val rim=if(night)Color(0x56ffcaec) else Color(0x50c46592)
    return clip(shape).drawWithCache{
        val body=Brush.linearGradient(listOf(surface.copy(.96f),tint.copy(.88f)))
        val light=Brush.radialGradient(listOf(Color.White.copy(if(night).085f else .8f),Color.Transparent),
            androidx.compose.ui.geometry.Offset(size.width*.15f,0f),size.width.coerceAtLeast(1f)*.68f)
        val lip=Brush.verticalGradient(listOf(rim.copy(alpha=if(night).25f else .17f),Color.Transparent),endY=4.dp.toPx())
        onDrawBehind { drawRect(body);drawRect(light);drawRect(lip) }
    }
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
    val keyboard=WindowInsets.ime.getBottom(density)
    val window=androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    val short=(if(window>0)(window-keyboard)/density.density else configuration.screenHeightDp.toFloat())<480f || density.fontScale>1.4f
    val typing=keyboard>0
    val night=MaterialTheme.colorScheme.background.luminance()<.4f
    val lens=remember{if(Build.VERSION.SDK_INT>=33)runCatching{composerLens()}.getOrNull() else null}
    OutlinedTextField(value,update,shape=RoundedCornerShape(26.dp),placeholder={Text("Cherry ကို မေးပါ…")},
        modifier=Modifier.weight(1f).cherryGlass(26).drawWithCache{
            val r=minOf(26.dp.toPx(),size.minDimension/2f)
            onDrawBehind {
                if(lens!=null&&r>0f)drawIntoCanvas { c->
                    if(c.nativeCanvas.isHardwareAccelerated)lens(c.nativeCanvas,size.width,size.height,r,night)
                }
            }
        },enabled=enabled,maxLines=if(short&&typing)2 else 4,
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
internal data class CherryDrawSplit(val completed:Int,val pending:Int){
    init { require(completed>=0&&pending>=0&&completed.toLong()+pending>0) }
    val fraction:Float get()=completed.toFloat()/(completed.toLong()+pending).toFloat()
}

internal data class CherryReportCard(val scope:String,val totals:List<Pair<String,String>>,
    val details:List<Pair<String,String>>,val split:CherryDrawSplit?=null){
    companion object {
        fun from(r:JSONObject,description:String):CherryReportCard?=runCatching {
            require(r.optString("status")=="ok"&&description.isNotBlank()&&r.getLong("observedAt")>0)
            val a=r.getJSONObject("action")
            fun count(key:String)=(r.get(key) as Int).also{require(it>=0)}.toString()
            fun money(key:String):String {
                val number=r.get(key)
                if(number===JSONObject.NULL)return "—"
                require(number is String)
                val amount=number.toLong()
                return java.lang.String.format(java.util.Locale.US,"%,d",amount)+" ကျပ်"
            }
            fun drawSplit():CherryDrawSplit {
                val done=count("completed").toInt()
                val pending=count("pending").toInt()
                require(done.toLong()+pending==count("draws").toLong())
                return CherryDrawSplit(done,pending)
            }
            fun empty()=CherryReportCard(description,listOf("စာရင်း" to "မရှိသေးပါ"),emptyList())
            fun percent(key:String):String{
                if(r.get(key)===JSONObject.NULL)return "—"
                val bp=(r.get(key) as Int).also{require(it in 0..10000)}
                return java.math.BigDecimal.valueOf(bp.toLong(),2).stripTrailingZeros().toPlainString()+"%"
            }
            fun rate(key:String):String {
                if(r.get(key)===JSONObject.NULL)return "—"
                val value=r.get(key) as String
                require(value.toLong()>=0)
                return value
            }
            when(r.getString("scope")){
                CherryCustomerStatement.scope->{
                    require(CherryCustomerStatement.validAction(a,366))
                    if(count("draws")=="0")return@runCatching empty()
                    return@runCatching CherryReportCard(description,
                        listOf("ထိုးငွေ" to money("stake"),"ထိုးသား အမြတ်အရှုံး" to money("customerWinLoss")),
                        listOf("ပြီးဆုံးပွဲ ထိုးငွေ" to money("completedStake"),"ပေါက်သည့် ထိုးငွေ" to money("winningStake"),
                            "ပေါက်ကြေး" to money("payout")),drawSplit())
                }
                CherryDashboardRead.scope->{
                    require(CherryDashboardRead.validAction(a))
                    return@runCatching when(a.getString("view")){
                        "AGENT_PROFILE"->CherryReportCard(description,
                            listOf("မူလပေါက်ကြေးနှုန်း" to rate("profileRate"),"ပွဲပေါက်ကြေးနှုန်း" to rate("payoutRate")),
                            listOf("ထိုးသား" to count("customerCount")))
                        "CUSTOMER_PROFILE"->CherryReportCard(description,
                            listOf("မူလကော်မရှင်" to percent("profileBps"),"ပွဲကော်မရှင်" to percent("commissionBps")),emptyList())
                        "CUSTOMER_LIST","AGENT_LIST"->CherryReportCard(description,
                            listOf((if(a.getString("view")=="CUSTOMER_LIST")"ထိုးသားစုစုပေါင်း" else "ဒိုင်စုစုပေါင်း") to count("totalCount")),emptyList())
                        "TOTALS"->CherryReportCard(description,listOf("စုစုပေါင်း ထိုးငွေ" to money("stake")),emptyList())
                        else->null
                    }
                }
                CherryAgentReport.scope->require(CherryAgentReport.validAction(a))
                else->return@runCatching null
            }
            if(count(if(a.getString("view")=="REPORT")"draws" else "rows")=="0")return@runCatching empty()
            if(a.getString("view")=="REPORT"){
                CherryReportCard(description,
                    listOf("ထိုးငွေ" to money("stake"),"ကော်မရှင်" to money("commission")),
                    listOf("ပြီးဆုံးပွဲ" to count("completed"),"ရလဒ်စောင့်ပွဲ" to count("pending"),
                        "ပြီးဆုံးပွဲ ပေါက်ကြေး" to money("payout"),"ရရန်" to money("userReceives"),"ပေးရန်" to money("userPays")),drawSplit())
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
    val density=androidx.compose.ui.platform.LocalDensity.current
    val vertical=density.fontScale>=1.35f||androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width/density.density<360f
    val color=MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().cherryGlass().padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
        Text("ဖုန်းမှ စစ်ထားသောစာရင်း",color=color.secondary,style=MaterialTheme.typography.labelLarge)
        Text(report.scope,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold)
        HorizontalDivider(color=color.onSurface.copy(.1f))
        val rows=if(expanded)report.totals+report.details else report.totals
        for((label,value) in rows){
            if(vertical){
                Column{
                    Text(label,style=MaterialTheme.typography.labelLarge,color=color.onSurfaceVariant)
                    Text(value,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                }
            }else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Text(label,Modifier.weight(.47f),style=MaterialTheme.typography.bodyMedium,color=color.onSurfaceVariant)
                Text(value,Modifier.weight(.53f),style=MaterialTheme.typography.bodyLarge,
                    textAlign=androidx.compose.ui.text.style.TextAlign.End,fontWeight=FontWeight.SemiBold)
            }
        }
        report.split?.let { split->
            val label="ပြီးဆုံးပွဲ "+split.completed+"   ·   ရလဒ်စောင့်ပွဲ "+split.pending
            Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text(label,style=MaterialTheme.typography.labelLarge,color=color.onSurfaceVariant)
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(color.surfaceVariant)){
                    if(split.completed>0)Box(Modifier.fillMaxWidth(split.fraction).fillMaxHeight().background(
                        Brush.horizontalGradient(listOf(color.primary,color.tertiary))))
                }
            }
        }
        if(rows.any{it.second=="—"})Text("—  အချက်အလက် မရသေးပါ",style=MaterialTheme.typography.bodySmall)
        if(report.details.isNotEmpty())TextButton({expanded=!expanded},Modifier.align(Alignment.End)){
            Text(if(expanded)"အကျဉ်းချုပ်" else "အသေးစိတ်ကြည့်ရန်")
        }
    }
}
