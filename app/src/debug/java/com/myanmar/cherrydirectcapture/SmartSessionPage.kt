package com.myanmar.cherrydirectcapture

import android.content.Context
import com.myanmar.ledger2d.feature.cherryai.ImportTarget
import com.myanmar.ledger2d.feature.cherryai.SmartSession
import com.myanmar.ledger2d.feature.main.DirectEntryJournal
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime

/** One foreground gesture, at most one move. The phone never infers a day from the capture clock. */
internal class SmartSessionPage {
    enum class Move { OLDER, NEWER, STOP }
    data class Message(val index:Int,val at:LocalDateTime)
    data class Decision(val move:Move,val indices:List<Int>,val reason:String)
    private var previous:List<LocalDateTime>?=null
    private var direction:Move?=null
    private var steps=0

    fun decide(target:ImportTarget,messages:List<Message>):Decision {
        fun pause(reason:String)=Decision(Move.STOP,emptyList(),reason)
        if(steps>=30||direction==Move.STOP)return pause("ရပ်ထားပါတယ်။ Stop နှိပ်ပြီး ပြန်စစ်ပါ။")
        if(messages.isEmpty()||messages.map{it.index}.distinct().size!=messages.size)
            return pause("စာစောင် မသေချာပါ။")
        val times=messages.map{it.at}
        if(times.zipWithNext().any{(a,b)->a>b})return pause("အချိန်အစဉ် မမှန်ပါ။")
        val start=target.date.atTime(target.start)
        val end=target.date.atTime(target.end)
        val toward=direction?:if(times.last()<start)Move.NEWER else Move.OLDER
        previous?.let{last->
            val advanced=if(toward==Move.OLDER)times.first()<last.first()&&times.last()<=last.last()
                else times.last()>last.last()&&times.first()>=last.first()
            if(!advanced)return pause("စာမျက်နှာ ပြောင်းတာ မသေချာလို့ မဖမ်းပါ။")
        }
        val chosen=messages.filter{it.at>=start&&it.at<end}.map{it.index}
        val reached=if(toward==Move.OLDER)times.first()<start else times.last()>=end
        return when{
            reached->Decision(Move.STOP,chosen,"အချိန်နယ်နိမိတ် ကျော်ပါပြီ။ ပြန်စစ်ပါ။")
            toward==Move.OLDER->Decision(toward,chosen,"အရင်စာတွေဘက် ရွှေ့မယ်။")
            else->Decision(toward,chosen,"နောက်စာတွေဘက် ရွှေ့မယ်။")
        }
    }

    data class Page(val decision:Decision,val messages:List<Message>,val pane:String)
    fun commit(page:Page) {
        previous=page.messages.map{it.at}
        direction=page.decision.move
        steps++
    }

    fun inspect(c:Context,pkg:String,title:String,nodes:JSONArray,diagnostic:JSONObject):Page?{
        val t=SmartSession.current(DirectEntryJournal.captureToken(c))?.snapshot?.target?:return null
        if(!SmartCompare.allows(c,pkg,title))return null
        return analyze(t,nodes,diagnostic,System.currentTimeMillis())
    }

    fun analyze(t:ImportTarget,nodes:JSONArray,diagnostic:JSONObject,now:Long):Page?{
        val viber=t.source=="VIBER"
        val snap=JSONObject().put("nodes",nodes).put("capture",1).put("captured_ms",now)
            .put("package",t.pkg).put("diagnostic",diagnostic)
        val raw=JSONArray().put(snap)
        val screen=if(viber)ViberReview.screen(snap) else null
        if((screen?.title?:MessengerStructure.title(raw))!=t.chat)return null
        val indices=screen?.messages?.map{it.node.index}?:List(nodes.length()){it}
        if(indices.isEmpty())return null
        val metadata=diagnostic.optJSONArray(if(viber)"node_metadata" else "node_dump")?:return null
        val paths=indices.map{nodes.getJSONObject(it).getString("path")}
        val pane=(0 until metadata.length()).map{metadata.getJSONObject(it)}.filter{node->
            val path=node.optString("path")
            path.startsWith("0/")&&node.optBoolean("scrollable")&&paths.all{it.startsWith(path+"/")}&&
                (if(viber)node.optString("view_id")==ViberStructure.ID+"conversation_recycler_view"
                 else node.optBoolean("visible")&&!node.optBoolean("editable")&&
                     node.optString("class").substringAfterLast('.') in setOf("RecyclerView","ListView"))
        }.singleOrNull()?:return null
        val panePath=pane.getString("path")
        val paneBounds=pane.getJSONArray("bounds")
        if(paneBounds.length()!=4)return null
        val markers=if(viber)nodes else diagnostic.optJSONArray("session_markers")?:return null
        // Reject floating or unrelated date markers and clipped message evidence.
        val dates=(0 until markers.length()).map{markers.getJSONObject(it)}.filter{SessionEvidence.dateHeader(it,t.pkg)}
        if(dates.isEmpty()||dates.any{!it.optString("path").startsWith(panePath+"/")||
            SessionEvidence.day(it.optString("text"),now)==null})return null
        if(dates.map{it.getJSONArray("bounds").getInt(3)}.distinct().size!=dates.size)return null
        val evidence=SessionEvidence.index(t,raw)
        val messages=indices.mapIndexed{position,index->
            val node=nodes.getJSONObject(index)
            val b=node.getJSONArray("bounds")
            if(b.length()!=4||b.getInt(1)<paneBounds.getInt(1)||b.getInt(3)>paneBounds.getInt(3)||
                b.getInt(0)<paneBounds.getInt(0)||b.getInt(2)>paneBounds.getInt(2)||
                b.getInt(3)<=b.getInt(1)||b.getInt(2)<=b.getInt(0))return null
            val (date,hint)=evidence["1:"+(index+1)]?:return null
            val time=if(screen==null)hint else SessionEvidence.time(screen.messages[position].time)
            if(date==null||time==null)return null
            if(!viber&&markers.noneUnder(panePath,node.getString("path")))return null
            Message(index+1,date.atTime(time))
        }
        return Page(decide(t,messages),messages,panePath)
    }

    private fun JSONArray.noneUnder(pane:String,message:String):Boolean {
        val parent=message.substringBeforeLast('/')
        return !parent.startsWith(pane+"/")||(0 until length()).none{
            getJSONObject(it).optString("path").substringBeforeLast('/',"")==parent
        }
    }

    companion object {
        /** Apply the explicit session-only choice once on a new preview. Preserve overlap, media and manual edits. */
        @JvmStatic fun narrowInitialSelection(raw:JSONArray,rows:JSONArray){
            val filters=mutableMapOf<String,Set<String>>()
            for(i in 0 until raw.length()){
                val frame=raw.getJSONObject(i)
                val selected=frame.optJSONObject("diagnostic")?.optJSONArray("session_indices")?:continue
                val id=frame.getLong("capture").toString()
                filters[id]=(0 until selected.length()).map{id+":"+selected.getInt(it)}.toSet()
            }
            if(filters.isEmpty())return
            for(i in 0 until rows.length()){
                val row=rows.getJSONObject(i)
                val key=row.optString("source")
                val allowed=filters[key.substringBefore(':')]?:continue
                if(key !in allowed&&row.optBoolean("include"))row.put("include",false).put("outside_session",true)
            }
        }
    }
}
