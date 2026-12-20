package com.myanmar.ledger2d.feature.cherryai

import org.json.JSONObject

/** Reviewed page, with optional read-only next-page capability. Never mutation authority. */
internal class CherryLocalPage private constructor(
    private val payload:JSONObject,
    private val snapshotKey:String,
    val description:String,
    val ticket:CherryPageTicket?=null
) {
    val action:JSONObject get()=JSONObject(payload.getJSONObject("action").toString())
    val view:String get()=action.getString("view")
    val total:Int get()=payload.getInt(if(view=="AGENT_ENTRY_HISTORY")"entryCount" else "rowCount")
    val offset:Int get()=action.optInt("offset",0)
    val rows get()=payload.getJSONArray("rows")
    val shown:Int get()=offset+rows.length()
    val next:Int? get()=if(payload.isNull("nextOffset"))null else payload.getInt("nextOffset")
    private val snapshot:String get()=payload.getString("snapshot")
    val scopeKey:String get()=action.apply{remove("offset");remove("snapshot")}.let{a->
        a.keys().asSequence().sorted().joinToString("|"){k->"$k=${a.get(k)}"}
    }
    val coverage:String get()="$description\nAI ထံ ပေးပို့ပြီးသော အတန်း $shown / $total" +
        (if(next!=null)" · ကျန်ရှိ ${total-shown} တန်းကို AI ထံ မပို့ရသေးပါ။" else " · သတ်မှတ်ထားသော အတန်းအားလုံး ပို့ပြီးပါပြီ။") +
        (if(view=="AGENT_ENTRY_HISTORY")" · စာရင်းတစ်စောင်စီမှ ဂဏန်း ၁၂ ခုအထိသာ အကြိုပြထားပါသည်။" else "")
    fun nextAction():JSONObject?=next?.let{action.put("offset",it).put("snapshot",snapshot)}
    fun withTicket(tickets:List<CherryPageTicket>):CherryLocalPage {
        val a=nextAction()?:return this
        val t=tickets.singleOrNull{it.matches(a)}?:return this
        return CherryLocalPage(payload,snapshotKey,description,t)
    }
    val turnCoverage:String get()="$description\nယခု AI ဆီ ပို့ထားသော အတန်း ${offset+1}–$shown / $total"+
        (if(next!=null)" · နောက်ထပ် ${total-shown} တန်း ကျန်ရှိပါသည်။" else " · နောက်ဆုံးစာမျက်နှာ ဖြစ်ပါသည်။")+
        "\nအရင်စာမျက်နှာများကို ယခုအဖြေတွင် ပြန်လည်မစစ်ဆေးထားပါ။"
    suspend fun readForAi(nativeRead:CherryNativeRead,a:JSONObject,desc:String):JSONObject {
        val unavailable=JSONObject().put("scope",CherryDashboardRead.scope).put("status","unavailable")
        if(ticket?.matches(a)!=true)return unavailable
        val result=nativeRead.readReviewed(CherryDashboardRead.scope,a,desc,recorded=true,snapshotKey=snapshotKey,latestExtended=true)
        return if(acceptNext(result,desc)!=null)result else unavailable
    }

    suspend fun advance(nativeRead:CherryNativeRead):CherryLocalPage? {
        val a=nextAction()?:return null
        val desc=nativeRead.describeReview(CherryDashboardRead.scope,a,recorded=true,latestExtended=true)?:return null
        val result=nativeRead.readReviewed(CherryDashboardRead.scope,a,desc,recorded=true,snapshotKey=snapshotKey,latestExtended=true)
        return acceptNext(result,desc)
    }
    fun acceptNext(result:JSONObject,desc:String):CherryLocalPage? {
        val expected=nextAction()?:return null
        val page=from(result,snapshotKey,desc)?:return null
        if(page.scopeKey!=scopeKey||page.snapshot!=snapshot||page.total!=total||page.offset!=next||
            expected.keys().asSequence().toSet()!=page.action.keys().asSequence().toSet()||
            expected.keys().asSequence().any{expected.get(it)!=page.action.get(it)})return null
        return page
    }
    companion object {
        private val sizes=mapOf("HISTORY_RESEARCH_EVIDENCE" to 25,"CUSTOMER_LIMIT_WARNING_PAGE" to 5,"AGENT_ENTRY_HISTORY" to 5,"AGENT_DRAW_REPORT" to 5,"COMMISSION_DETAIL" to 5,"AGENT_PERIOD" to 10,"CUSTOMER_PERIOD" to 10)
        fun from(result:JSONObject,key:String,description:String):CherryLocalPage?=runCatching{
            if(result.optString("scope")!="dashboard_detail"||result.optString("status")!="ok"||key.isBlank())return null
            val a=result.getJSONObject("action")
            val view=a.getString("view")
            val size=sizes[view]?:return null
            val page=CherryLocalPage(JSONObject(result.toString()),key,description)
            val total=page.total
            val offset=page.offset
            if(total !in 0..2000||offset<0||offset%size!=0||(offset>0&&offset>=total)||
                !page.snapshot.matches(Regex("[a-f0-9]{64}"))||
                (offset>0&&a.optString("snapshot")!=page.snapshot)||
                page.rows.length()!=minOf(size,total-offset)||!result.has("nextOffset")||
                page.next!=(if(offset+size<total)offset+size else null))return null
            page
        }.getOrNull()
    }
}

/** Format only known local row fields; detailed digit arrays remain bounded to the native preview. */
internal fun cherryLocalRowText(row:JSONObject):String {
    val labels=mapOf("entryId" to "စာရင်း #","customerId" to "ထိုးသား #","customerName" to "အမည်",
        "currentAgentId" to "လက်ရှိဒိုင် #","id" to "နံပါတ်","name" to "အမည်","date" to "ရက်",
        "session" to "ပွဲ","stake" to "စုစုပေါင်း","rowCount" to "ဂဏန်းအရေအတွက်","slots" to "ဂဏန်းအရေအတွက်",
        "winningStake" to "ပေါက်ငွေ","payout" to "ပေးငွေ","commission" to "ကော်မရှင်","profitLoss" to "အမြတ်/အရှုံး",
        "gross" to "ကော်မရှင်စုစုပေါင်း","savedRebate" to "သိမ်းထားသောပြန်အမ်းငွေ","net" to "အသားတင်",
        "completed" to "ပြီးစီး","pending" to "မပြီးသေး","drawRows" to "ပွဲအရေအတွက်",
        "completedStake" to "ပြီးစီးပွဲငွေ","completedCommission" to "ပြီးစီးကော်မရှင်",
        "customerWinLoss" to "အမြတ်/အရှုံး","userPays" to "ပေးရန်","userReceives" to "ရရန်",
        "winner" to "ရလဒ်","conflict" to "မကိုက်ညီမှု","orphan" to "မူရင်းအချက်အလက်မရှိ")
    fun fields(o:JSONObject):List<String> = o.keys().asSequence().filter{it in labels}.map{k->
        val value=if(o.isNull(k))"မရှိ" else when(o.get(k)){"MORNING"->"မနက်ပွဲ";"EVENING"->"ညနေပွဲ";true->"ရှိ";false->"မရှိ";else->o.get(k).toString()}
        "${labels.getValue(k)}: $value"
    }.toList()
    val digits=row.optJSONArray("digits")
    val detail=if(digits==null)emptyList()else listOf("ဂဏန်းအကြိုကြည့်ချက် (${digits.length()}/${row.optInt("rowCount")}) : "+(0 until digits.length()).joinToString(" · "){i->
        val d=digits.getJSONObject(i);d.getString("digit")+" = "+d.getString("amount")
    })
    val evidence=if(row.optJSONObject("source")==null)emptyList()else {
        fun historical(o:JSONObject?)=if(o==null)"မရှိ" else o.getString("date")+" · "+
            (if(o.getString("session")=="MORNING")"မနက်" else "ညနေ")+
            (if(o.has("digit"))" · "+o.getString("digit") else "")
        listOf("မူရင်း: "+historical(row.optJSONObject("source")),"သတ်မှတ်ပွဲ: "+historical(row.optJSONObject("expected")),
            "မှတ်တမ်းရလဒ်: "+historical(row.optJSONObject("following")),"အခြေအနေ: "+row.getString("status"))
    }
    val warnings=listOf("warning" to "80–89%","near" to "90–99%","full" to "100%+").mapNotNull{(key,label)->
        row.optJSONArray(key)?.let{arr->"$label: "+(0 until arr.length()).joinToString(", "){arr.getString(it)}}
    }
    return (fields(row)+evidence+warnings+listOfNotNull(row.optJSONObject("financial"),row.optJSONObject("totals")).flatMap{fields(it)}+detail).joinToString("\n")
}
