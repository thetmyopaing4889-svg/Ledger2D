package com.myanmar.ledger2d.feature.cherryai

import org.json.JSONObject
import org.json.JSONArray

/** Bounded read-only adapter. Excerpts are prior dialogue, never verified app facts or permissions. */
internal object CherryHistoryRead {
    fun validAction(a:JSONObject):Boolean {
        val keys=a.keys().asSequence().toSet()
        val q=a.opt("query") as? String ?:return false
        val id=a.opt("chatId") as? String
        val index=a.opt("index")
        return keys.all{it in setOf("query","chatId","index")}&&q.toByteArray().size<=720&&
            (q.isNotBlank()||id!=null)&&(!a.has("chatId")||(id!=null&&chatIdPattern.matches(id)))&&
            (!a.has("index")||(id!=null&&index is Int&&index>=0))
    }
    fun read(archive:CherryChatArchive,active:String,action:JSONObject,maxBytes:Int,maxHits:Int=2):JSONObject {
        require(validAction(action)&&maxBytes in 160..1800&&maxHits in setOf(2,6))
        val unavailable=JSONObject().put("scope","history").put("status","unavailable")
        return try{
            val id=action.opt("chatId") as? String
            val hits=when {
                id==active->emptyList()
                action.has("index")->listOfNotNull(archive.readSource(id!!,action.getInt("index")))
                else->archive.search(action.getString("query"),maxHits,exclude=active,onlyChat=id,preferQuestions=maxHits==6)
            }
            if(maxHits==6)return packBatch(hits,maxBytes)
            val result=JSONObject().put("scope","history").put("status","ok")
            val items=JSONArray()
            for(h in hits){
                val item=JSONObject().put("chatId",h.chatId).put("index",h.index).put("role",h.role).put("text",h.text)
                val candidate=JSONArray(items.toString()).put(item)
                if(result.put("hits",candidate).toString().toByteArray().size<=maxBytes)items.put(item)
            }
            // Matching sources that do not fit are unavailable, not a claim no matching history exists.
            if(hits.isNotEmpty()&&items.length()==0)unavailable else result.put("hits",items)
        }catch(_:Exception){unavailable}
    }

    /** Share a single byte allowance across sources. No archive mutation, extra inference or full chat upload.
     * Reduce source count if even identity plus a useful snippet cannot fit. */
    private fun packBatch(hits:List<CherryHistoryHit>,maxBytes:Int):JSONObject {
        fun envelope(items:JSONArray)=JSONObject().put("scope","history").put("status","ok").put("hits",items)
        if(hits.isEmpty())return envelope(JSONArray())
        for(count in hits.size downTo 1){
            val items=JSONArray()
            var accepted=true
            for((i,h) in hits.take(count).withIndex()){
                val remaining=count-i
                val used=envelope(items).toString().toByteArray().size
                // Allocate fairly, including the comma and exact escaped JSON metadata.
                val allowance=(maxBytes-used)/remaining
                fun item(text:String)=JSONObject().put("chatId",h.chatId).put("index",h.index).put("role",h.role).put("text",text)
                val codePoints=h.text.codePointCount(0,h.text.length)
                var low=0;var high=codePoints
                while(low<high){
                    val mid=low+(high-low+1)/2
                    val part=h.text.substring(0,h.text.offsetByCodePoints(0,mid))
                    if(item(part).toString().toByteArray().size+1<=allowance)low=mid else high=mid-1
                }
                val snippet=h.text.substring(0,h.text.offsetByCodePoints(0,low)).trimEnd()
                if(snippet.isBlank()||low<minOf(codePoints,12)){accepted=false;break}
                items.put(item(snippet))
            }
            if(accepted&&envelope(items).toString().toByteArray().size<=maxBytes)return envelope(items)
        }
        return JSONObject().put("scope","history").put("status","unavailable")
    }
}
