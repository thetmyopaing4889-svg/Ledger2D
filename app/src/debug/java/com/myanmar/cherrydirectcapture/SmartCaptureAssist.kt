package com.myanmar.cherrydirectcapture

import android.app.Activity
import android.content.Context
import android.widget.Toast
import com.myanmar.ledger2d.LedgerApplication
import com.myanmar.ledger2d.feature.cherryai.*
import com.myanmar.ledger2d.feature.main.DirectEntryJournal
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import kotlinx.coroutines.*
import org.json.*

/** Evidence for a suggested selection. A message body is never a date header. */
internal object SessionEvidence {
    enum class Timing { INSIDE, OUTSIDE, UNKNOWN }
    private val clock=Regex("""(\d{1,2}):(\d{2})(?::(\d{2}))?\s*([AP]M)?""")
    private fun digits(text:String)=text.trim().map{if(it in '၀'..'၉')'0'+(it-'၀') else it}.joinToString("")
    fun time(text:String):LocalTime?=runCatching{
        val match=checkNotNull(clock.matchEntire(digits(text).uppercase(Locale.ROOT)))
        val (h,m,s,mark)=match.destructured
        val hour=if(mark.isEmpty())h.toInt() else {
            require(h.toInt() in 1..12)
            h.toInt()%12+if(mark=="PM")12 else 0
        }
        LocalTime.of(hour,m.toInt(),s.ifEmpty{"0"}.toInt())
    }.getOrNull()
    fun day(text:String,stamp:Long):LocalDate?=runCatching{
        val value=digits(text).lowercase(Locale.ROOT)
        when(value){
            "today","ဒီနေ့","yesterday","မနေ့က"->{
                require(stamp>0)
                Instant.ofEpochMilli(stamp).atZone(ZoneId.systemDefault()).toLocalDate()
                    .minusDays(if(value=="today"||value=="ဒီနေ့")0L else 1L)
            }
            else->if('.' in value)LocalDate.parse(value,DateTimeFormatter.ofPattern("d.M.uuuu").withResolverStyle(ResolverStyle.STRICT))
                else LocalDate.parse(value)
        }
    }.getOrNull()
    fun classify(t:ImportTarget,date:LocalDate?,at:LocalTime?):Timing=when {
        date!=null&&date!=t.date || at!=null&&(at<t.start||at>=t.end)->Timing.OUTSIDE
        date==null||at==null->Timing.UNKNOWN
        else->Timing.INSIDE
    }
    private val dates=setOf("date_header","dateHeader","date_separator","dateDivider","dateView")
    fun dateHeader(node:JSONObject,pkg:String)=node.resource(pkg) in dates
    private val times=setOf("message_timestamp","timestampView","message_time")
    @JvmStatic fun marker(id:String?,text:String,desc:String):String? {
        if(id==null||!id.startsWith("com.facebook.orca:id/")||text.length>40||desc.length>40)return null
        if(text.isNotBlank()&&desc.isNotBlank()&&text.trim()!=desc.trim())return null
        val value=text.ifBlank{desc}.trim()
        return when(id.substringAfter(":id/")){
            in dates->value.takeIf{day(it,1)!=null}
            in times->value.takeIf{time(it)!=null}
            else->null
        }
    }
    private fun JSONArray.items()=(0 until length()).mapNotNull{optJSONObject(it)}
    private fun JSONObject.label()=optString("text").ifEmpty{optString("label")}
    private fun JSONObject.y(i:Int)=optJSONArray("bounds")?.takeIf{it.length()==4}?.optInt(i)
    private fun JSONObject.resource(pkg:String)=optString("view_id").takeIf{it.startsWith(pkg+":id/")}?.substringAfter(":id/")
    fun index(t:ImportTarget,raw:JSONArray):Map<String,Pair<LocalDate?,LocalTime?>> = buildMap {
        for(frame in raw.items()){
            val nodes=frame.getJSONArray("nodes").items()
            val diagnostic=frame.optJSONObject("diagnostic")
            if(diagnostic?.optBoolean("node_dump_truncated")==true||diagnostic?.optBoolean("node_metadata_incomplete")==true)continue
            val metadata=if(t.source=="VIBER")nodes else diagnostic?.optJSONArray("session_markers")?.items().orEmpty()
            val frequencies=nodes.groupingBy{it.optString("path").substringBeforeLast('/',"")}.eachCount()
            val headers=metadata.filter{it.resource(t.pkg) in dates&&it.y(3)!=null}.sortedBy{it.y(3)}
            val stamps=metadata.filter{it.resource(t.pkg) in times}.groupBy{it.optString("path").substringBeforeLast('/',"")}
            nodes.forEachIndexed{i,node->
                val top=node.y(1)?:return@forEachIndexed
                val header=headers.lastOrNull{checkNotNull(it.y(3))<=top}
                val date=header?.let{day(it.label(),frame.optLong("captured_ms"))}
                val parent=node.optString("path").substringBeforeLast('/',"")
                val stamp=if(t.source=="MESSENGER"&&parent.count{it=='/'}>=3&&
                    frequencies[parent]==1)
                    stamps[parent]?.singleOrNull()?.let{time(it.label())} else null
                put(frame.getLong("capture").toString()+":"+(i+1),date to stamp)
            }
        }
    }
}

internal class SmartCompare(val token:String,val snapshot:ImportSnapshot,raw:JSONArray,rows:JSONArray){
    private val timing=SessionEvidence.index(snapshot.target,raw)
    private val skip=mutableSetOf<Int>()
    private val labels=mutableListOf<String>()
    private fun key(text:String)=text.replace("\r\n","\n").trim()
    init{
        val saved=snapshot.entries.groupingBy{key(it.body)}.eachCount()
        val used=mutableMapOf<String,Int>()
        for(i in 0 until rows.length()){
            val row=rows.getJSONObject(i)
            val original=row.optString("original")
            val body=key(original)
            val (day,hint)=timing[row.optString("source")]?:Pair(null,null)
            val at=if(snapshot.target.source=="VIBER")SessionEvidence.time(row.optString("sent_time")) else hint
            val state=SessionEvidence.classify(snapshot.target,day,at)
            val label=when{
                row.optBoolean("locked_excluded")||row.optString("kind") in setOf("MEDIA_EXCLUDED","SCROLL_OVERLAP","VIBER_UI")->"မူလ Preview မှ ဖယ်ထားသည်"
                original.isBlank()||original!=row.optString("body")||row.optString("kind")=="UNRECOGNIZED_NODE"->"ပြင်ထားသောစာ / မသေချာပါ"
                state==SessionEvidence.Timing.OUTSIDE->{skip.add(i);"သတ်မှတ်ချိန် ပြင်ပ"}
                else->{
                    val prior=used.getOrDefault(body,0)
                    val count=saved[body]?:0
                    val note=when{
                        state==SessionEvidence.Timing.UNKNOWN->"ရက် / အချိန် ကိုယ်တိုင်စစ်ပါ"
                        else->"သတ်မှတ်ချိန်အတွင်း"
                    }
                    if(state==SessionEvidence.Timing.INSIDE)used[body]=prior+1
                    when{
                        count>prior&&state==SessionEvidence.Timing.INSIDE->{skip.add(i);note+" · သွင်းပြီးသားနဲ့ စာတူ"}
                        count>0->note+" · စာတူရှိလို့ ထပ်စစ်ပါ"
                        else->note+" · စာတူ မတွေ့ပါ"
                    }
                }
            }
            val evidence=listOfNotNull(day?.toString(),at?.toString()).joinToString(" ")
            labels.add(if(evidence.isEmpty())label else evidence+" · "+label)
        }
    }
    fun status(i:Int)=labels[i]
    fun summary()=snapshot.names+"\n"+snapshot.target.label+"\nသွင်းပြီး "+snapshot.entries.size+" စောင် · ဖမ်းထားတဲ့ မြင်ကွင်းကိုသာ စစ်ထားပါတယ်။"
    fun exclusions()=skip.size
    fun applyTo(rows:JSONArray){for(i in skip)rows.getJSONObject(i).put("include",false)}
    private var checking=false
    fun recheck(activity:Activity,submit:Runnable){
        if(checking)return
        checking=true
        CoroutineScope(Dispatchers.Main.immediate).launch{
            try{
                val current=runCatching{withContext(Dispatchers.IO){
                    snapshot.target.snapshot((activity.application as LedgerApplication).container)
                }}.getOrNull()
                if(activity.isFinishing||activity.isDestroyed)return@launch
                if(current==snapshot&&allows(activity,snapshot.target.pkg,snapshot.target.chat)&&DirectEntryJournal.captureToken(activity)==token&&SmartSession.current(token)?.snapshot==snapshot)
                    submit.run()
                else Toast.makeText(activity,"စာရင်းပြောင်းထားနိုင်လို့ ပယ်ဖျက်ပြီး ပြန်စစ်ပါ။",Toast.LENGTH_LONG).show()
            }finally{checking=false}
        }
    }
    companion object {
        @JvmStatic fun invalidate(c:Context){
            SmartSession.forget(DirectEntryJournal.captureToken(c))
        }
        @JvmStatic fun targetTitle(c:Context,pkg:String):String{
            val token=DirectEntryJournal.captureToken(c)
            val target=SmartSession.current(token)?.snapshot?.target?:return ""
            return if(target.pkg==pkg)target.chat else ""
        }
        @JvmStatic fun allows(c:Context,pkg:String,title:String):Boolean{
            val token=DirectEntryJournal.captureToken(c)
            if(!token.startsWith("si_"))return token.isNotEmpty()
            val t=SmartSession.current(token)?.snapshot?.target?:return false
            return t.pkg==pkg&&t.chat==title&&token==c.getSharedPreferences("direct_capture_scope",Context.MODE_PRIVATE).getString("token","")
        }
        @JvmStatic fun create(c:Context,pkg:String,title:String,raw:JSONArray,rows:JSONArray):SmartCompare?{
            val token=DirectEntryJournal.captureToken(c)
            val current=SmartSession.current(token)?:return null
            if(!allows(c,pkg,title)||raw.length() !in 1..30)return null
            for(i in 0 until raw.length()){
                if(raw.optJSONObject(i)?.optString("package")!=pkg)return null
            }
            return SmartCompare(token,current.snapshot,raw,rows)
        }
    }
}

internal object SmartSearchPolicy {
    @JvmStatic fun permits(pkg:String,id:String?,hint:String):Boolean {
        if(pkg!="com.viber.voip"&&pkg!="com.facebook.orca")return false
        if(id !in setOf("android:id/search_src_text",pkg+":id/search_src_text",pkg+":id/search_input",pkg+":id/search_field"))return false
        return hint.trim().lowercase(Locale.ROOT) in setOf("search","search chats","search messenger","ရှာရန်","ရှာဖွေရန်")
    }
}
