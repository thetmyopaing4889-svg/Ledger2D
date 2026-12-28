package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Last question only. No prompts, account identifiers, content, credentials or model calls. */
internal data class CherryTokens(val input:Long,val output:Long,val cached:Long?)
internal data class CherryUsage(
    val attempts:Map<Pair<Int,Int>,CherryTokens?> = emptyMap(),
    val observedAt:Long?=null,
    val limited:Boolean=false,
    val retryMs:Long?=null,
    val limitAt:Long?=null,
    val incomplete:Boolean=false
){
    val known get()=attempts.values.filterNotNull()
    val unknown get()=incomplete||attempts.values.any{it==null}
    fun update(provider:String,e:CherryEvent,time:Long):CherryUsage{
        val source=if(e.type=="route"&&e.from.isNotBlank())e.from else e.provider
        if(source!=provider||cherryProviderModel(provider,55)==null)return this
        if((e.type=="route"||e.type=="error")&&e.reason in setOf("rate_limited","quota_exhausted")){
            return copy(limited=true,limitAt=time,observedAt=time,retryMs=e.retryMs?.takeIf{it in 1..86_400_000L})
        }
        if(e.type=="error")return copy(incomplete=true,observedAt=time)
        if(e.type!="usage"&&(e.type!="route"||e.routePhase=="fallback"||e.from.isNotBlank()))return this
        val attempt=e.attempt
        if(e.segment<=0||attempt==null||attempt !in 1..16)return copy(incomplete=true,observedAt=time)
        val id=e.segment to attempt
        if(id !in attempts&&attempts.size>=256)return copy(incomplete=true,observedAt=time)
        if(e.type=="route"&&id in attempts)return this
        val input=e.inputTokens
        val output=e.outputTokens
        val sample=if(e.type=="usage"&&e.usageStatus=="actual"&&input!=null&&output!=null&&
            input in 0..1_000_000_000L&&output in 0..1_000_000_000L)
            CherryTokens(input,output,e.cachedInputTokens?.takeIf{provider=="groq"&&it in 0L..input}) else null
        return copy(attempts=attempts+(id to sample),observedAt=time)
    }
}

internal data class CherryUsageView(
    val gemma:CherryUsage=CherryUsage(),val groq:CherryUsage=CherryUsage(),val running:Boolean=false,
    val interrupted:Boolean=false, val sandbase:CherryUsage=CherryUsage()
){
    fun observe(event:CherryEvent,time:Long):CherryUsageView{
        if(event.type!="route"&&event.type!="usage"&&event.type!="error")return this
        return copy(gemma=gemma.update("cloudflare",event,time),groq=groq.update("groq",event,time),
            sandbase=sandbase.update("sandbase",event,time))
    }
}

private fun localStamp(ms:Long)=DateTimeFormatter.ofPattern("dd MMM · HH:mm:ss z",Locale.ENGLISH)
    .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(ms))

@Composable private fun UsageNumber(label:String,value:Long?,modifier:Modifier){
    Column(modifier){
        Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value?.let{String.format(Locale.US,"%,d",it)}?:"—",style=MaterialTheme.typography.titleLarge,
            fontWeight=FontWeight.SemiBold)
    }
}

@Composable private fun ProviderCard(provider:String,data:CherryUsage){
    val groq=provider=="groq"
    val colors=MaterialTheme.colorScheme
    val reports=data.known
    CherryPanel(when(provider){
        "groq" -> "Groq  ·  GPT-OSS"
        "sandbase" -> "SandBase  ·  DeepSeek V4.1 Flash"
        else -> "Cloudflare  ·  Gemma"
    }){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            UsageNumber("အဝင် Token",reports.takeIf{it.isNotEmpty()}?.sumOf{it.input},Modifier.weight(1f))
            UsageNumber("အထွက် Token",reports.takeIf{it.isNotEmpty()}?.sumOf{it.output},Modifier.weight(1f))
        }
        if(provider=="cloudflare") estimateGemmaNeurons(reports)?.let { value ->
            Text("ခန့်မှန်းသုံးစွဲမှု · "+String.format(Locale.US,"%,.2f Neurons",value),
                style=MaterialTheme.typography.titleSmall)
            Text("ရရှိတဲ့ Gemma Token တွေနဲ့ တွက်ထားပါတယ်။ အကောင့်လက်ကျန်ကို မဖော်ပြပါ။",
                style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
        }
        if(groq&&reports.isNotEmpty()){
            val cache=if(reports.all{it.cached!=null})reports.sumOf{it.cached?:0L}.toString() else "မသိရသေးပါ"
            Text("အဝင်ထဲက Cache · $cache",style=MaterialTheme.typography.bodySmall)
        }
        Text(when{
            data.observedAt==null->"ဒီမေးခွန်းအတွက် အသုံးပြုမှု မရသေးပါ။"
            data.unknown->"တချို့အကြိမ်အတွက် အချက်အလက် မစုံပါ။ ရရှိသမျှသာ ပြထားပါတယ်။"
            else->"ဝန်ဆောင်မှုပေးသူက ဖော်ပြတဲ့ အသုံးပြုမှု · ${reports.size} ကြိမ်"
        },style=MaterialTheme.typography.bodySmall)
        data.observedAt?.let{Text("နောက်ဆုံးရရှိချိန် · "+localStamp(it),style=MaterialTheme.typography.labelMedium)}
        if(data.limited){
            Text("နောက်ဆုံးမေးချိန်မှာ အသုံးပြုခွင့် ပြည့်ခဲ့ပါတယ်။",color=colors.error)
            val wait=data.retryMs
            val at=data.limitAt
            if(wait!=null&&at!=null)Text("ပြန်စမ်းရန် အကြံပြုချိန် · "+localStamp(at+wait))
        }
        HorizontalDivider(color=colors.onSurface.copy(.12f))
        if(groq){
            Text("Token · တစ်မိနစ် / တစ်ရက်")
            Text("တောင်းဆိုမှု · တစ်မိနစ် / တစ်ရက်")
        }else if(provider=="sandbase") Text("တောင်းဆိုမှု · တစ်မိနစ် / တစ်ရက်")
        else Text("Neurons · တစ်ရက်")
        Text("အကောင့်အသုံးပြုပြီး၊ လက်ကျန်၊ ကန့်သတ်ချက်နဲ့ ပြန်ပြည့်ချိန်ကို မရရှိသေးပါ။",
            style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
    }
}

@Composable internal fun CherryUsageDashboard(data:CherryUsageView){
    Text("နောက်ဆုံးမေးခွန်း",style=MaterialTheme.typography.titleLarge)
    Text(when{
        data.running->"မေးခွန်း ဖြေနေဆဲပါ။ အချက်အလက် ထပ်ရနိုင်ပါတယ်။"
        data.interrupted->"မေးခွန်း မပြီးဆုံးခဲ့လို့ အသုံးပြုမှု မစုံနိုင်ပါ။"
        else->"ဒီစကားဝိုင်း ဖွင့်ထားစဉ် နောက်ဆုံးမေးခဲ့တဲ့ မေးခွန်းအတွက်သာ ပြထားပါတယ်။"
    })
    ProviderCard("cloudflare",data.gemma)
    ProviderCard("groq",data.groq)
    if(data.sandbase.observedAt!=null) ProviderCard("sandbase",data.sandbase)
    Text("—  အချက်အလက် မရှိသေးပါ။ လက်ရှိ အသုံးပြုနိုင်မှုနဲ့ ဆာဗာဘက်က သီးခြားသတ်မှတ်ချက်တွေကို မသိရသေးပါ။",
        style=MaterialTheme.typography.bodySmall)
}
