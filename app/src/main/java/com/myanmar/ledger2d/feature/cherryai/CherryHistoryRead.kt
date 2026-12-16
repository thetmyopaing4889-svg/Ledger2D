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
    fun read(archive:CherryChatArchive,active:String,action:JSONObject,maxBytes:Int):JSONObject {
        require(validAction(action)&&maxBytes in 160..1800)
        val unavailable=JSONObject().put("scope","history").put("status","unavailable")
        return try{
            val id=action.opt("chatId") as? String
            val hits=when {
                id==active->emptyList()
                action.has("index")->listOfNotNull(archive.readSource(id!!,action.getInt("index")))
                else->archive.search(action.getString("query"),2,exclude=active,onlyChat=id)
            }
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
}
