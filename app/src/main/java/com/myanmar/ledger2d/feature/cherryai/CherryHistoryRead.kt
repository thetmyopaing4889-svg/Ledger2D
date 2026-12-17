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
            val query = action.getString("query")
            val index = if (action.has("index")) action.getInt("index") else null
            val hits = archive.olderEvidence(active, query, id, index, maxHits) ?: return unavailable
            // An index is an explicit source lookup, independent of the optional search string.
            packBatch(hits, maxBytes) { hit, snippet ->
                index != null || archive.retainsMatch(hit.text, snippet, query)
            }
        }catch(_:Exception){unavailable}
    }

    /** Share a single byte allowance across sources. No archive mutation, extra inference or full chat upload.
     * Reduce source count if even identity plus a useful snippet cannot fit. */
    private fun packBatch(
        hits: List<CherryHistoryHit>, maxBytes: Int, useful: (CherryHistoryHit, String) -> Boolean
    ): JSONObject {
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
                if(snippet.isBlank()||low<minOf(codePoints,12)||!useful(h,snippet)){accepted=false;break}
                items.put(item(snippet))
            }
            if(accepted&&envelope(items).toString().toByteArray().size<=maxBytes)return envelope(items)
        }
        return JSONObject().put("scope","history").put("status","unavailable")
    }
}
