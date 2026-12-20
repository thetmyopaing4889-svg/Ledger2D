package com.myanmar.ledger2d.feature.cherryai

import org.json.JSONArray
import org.json.JSONObject

/** Opaque negotiated capability. Stored only with the in-memory reviewed page;
 * never persisted in conversation, diagnostics, preferences or model input. */
internal class CherryPageTicket private constructor(private val action:JSONObject,val token:String) {
    fun matches(a:JSONObject):Boolean=action.keys().asSequence().toSet()==a.keys().asSequence().toSet()&&
        action.keys().asSequence().all{action.get(it)==a.get(it)}
    companion object {
        private val views=setOf("HISTORY_RESEARCH_EVIDENCE","CUSTOMER_LIMIT_WARNING_PAGE","AGENT_ENTRY_HISTORY","AGENT_DRAW_REPORT","COMMISSION_DETAIL","AGENT_PERIOD","CUSTOMER_PERIOD")
        fun parse(a:JSONArray?):List<CherryPageTicket> {
            if(a==null||a.length()>4)return emptyList()
            return (0 until a.length()).mapNotNull{i->runCatching{
                val row=a.getJSONObject(i)
                require(row.keys().asSequence().toSet()==setOf("action","token"))
                val action=row.getJSONObject("action")
                val token=row.getString("token")
                require(token.length<=4096&&token.matches(Regex("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")))
                require(action.optString("view") in views&&action.optInt("offset",0)>0&&CherryDashboardRead.validAction(action))
                CherryPageTicket(JSONObject(action.toString()),token)
            }.getOrNull()}
        }
    }
}
