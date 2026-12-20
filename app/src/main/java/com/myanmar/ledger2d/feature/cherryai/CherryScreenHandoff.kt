package com.myanmar.ledger2d.feature.cherryai

import org.json.JSONObject

/** Only compile-time destinations; no model-supplied route, URI, identifier or save action. */
internal enum class CherryScreenDestination(val route:String,val label:String) {
    HOME("home","ပင်မစာမျက်နှာ"),
    TODAY_LEDGER("todayLedger","ယနေ့စာရင်း"),
    QUICK_ENTRY("quickEntry","အမြန်စာရင်းသွင်း"),
    AGENT_LIST("agentList","ဒိုင်စာရင်း / ပေါက်ကြေးနှုန်း"),
    AGENT_TOTAL("agentWorkspace/total","ဒိုင်ဂဏန်းစုစုပေါင်း"),
    AGENT_REPORT("agentWorkspace/report","ဒိုင်အစီရင်ခံစာ"),
    AGENT_CLOSED("agentWorkspace/closed","ဒိုင်ပိတ်ဂဏန်း"),
    AGENT_LIMIT("agentWorkspace/limit","ဒိုင်ကန့်သတ်ပမာဏ"),
    CUSTOMER_LIST("customerList","ထိုးသားစာရင်း"),
    CUSTOMER_HISTORY("customerWorkspace/history","သွင်းထားသောစာရင်း"),
    CUSTOMER_REPORT("customerWorkspace/report","ထိုးသားအစီရင်ခံစာ"),
    CUSTOMER_REVIEW("customerWorkspace/analysis","အမြန်သုံးသပ်ချက်"),
    CUSTOMER_DIGITS("customerWorkspace/digits","ထိုးသားဂဏန်းစာရင်း"),
    CUSTOMER_COMMISSION("customerWorkspace/commission","ထိုးသားကော်မရှင်"),
    COMMISSION_REVIEW("commissionReview","ကော်မရှင်သုံးသပ်ချက်"),
    LIVE("live","တိုက်ရိုက်ရလဒ်"),
    WINNING("winning","ပေါက်ဂဏန်း"),
    CLOSED_DAYS("closedDays","ပိတ်ရက်"),
    HISTORY("historical2d","2D Analysis / Research / Rules"),
    BETTER_DATA("betterData","Better Data / Formula"),
    FORMAT_GUIDE("format","စာရင်းသွင်းပုံ လမ်းညွှန်"),
    SETTINGS("settings","ဆက်တင် / History / Backup");

    companion object {
        fun fromAction(a:JSONObject):CherryScreenDestination? {
            if(a.keys().asSequence().toSet()!=setOf("view","destination")||a.opt("view")!="SCREEN_HANDOFF")return null
            return entries.singleOrNull{it.name==a.opt("destination")}
        }
    }
}

internal object CherryScreenHandoff {
    const val view="SCREEN_HANDOFF"
    fun describe(a:JSONObject):String?=CherryScreenDestination.fromAction(a)?.let{
        "${it.label} ဖွင့်ရန် · မူရင်းစာမျက်နှာတွင် ကိုယ်တိုင်ရွေးချယ်၊ အတည်ပြုရမည်။ စာရင်းမပြောင်းပါ။"
    }
    fun ready(a:JSONObject):JSONObject {
        val destination=checkNotNull(CherryScreenDestination.fromAction(a))
        return JSONObject().put("scope","dashboard_detail").put("status","ok").put("action",a)
            .put("observedAt",System.currentTimeMillis()).put("handoff",destination.name)
    }
}
