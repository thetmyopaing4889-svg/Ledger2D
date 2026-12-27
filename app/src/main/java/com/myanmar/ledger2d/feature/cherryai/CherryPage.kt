package com.myanmar.ledger2d.feature.cherryai

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate

internal enum class CherryScreen(val label:String){
    Ledger("ယနေ့စာရင်း"), Agents("ဒိုင်မီနူး"), Customers("ထိုးသားမီနူး"),
    AgentList("ဒိုင်စာရင်း"), CustomerList("ထိုးသားစာရင်း"),
    Agent("ဒိုင်အချက်အလက်"), Customer("ထိုးသားအချက်အလက်"),
    Total("အကွက်စုစုပေါင်း"), Statement("ဒိုင်စာရင်းရှင်းတမ်း"),
    Report("ထိုးသားအစီရင်ခံစာ"), Analysis("အမြန်သုံးသပ်ချက်"),
    History("သွင်းထားသောစာရင်း"), Digits("အကွက်စာရင်း"),
    Commission("ကော်မရှင်"), Closed("ပိတ်ဂဏန်း"), Limit("ကန့်သတ်ပမာဏ")
}

/** A transient, typed selection. No raw routes, profile text, ledger amounts or form drafts. */
class CherryPage internal constructor(
    internal val screen:CherryScreen,
    internal val agent:Long?=null,
    internal val customer:Long?=null,
    internal val date:LocalDate?=null,
    internal val session:DrawSession?=null,
    internal val end:LocalDate?=date
){
    internal fun valid():Boolean{
        fun selected(id:Long?)=id!=null&&(id>0L||id== -1L)
        if(customer!=null&&(agent==null||agent<=0L||!selected(customer)))return false
        if(agent!=null&&!selected(agent))return false
        val period=date!=null&&end!=null&&!end.isBefore(date)&&date.year in 1..9999&&end.year in 1..9999
        val draw=period&&date==end&&session!=null
        val noDate=date==null&&end==null&&session==null
        return when(screen){
            CherryScreen.Agents,CherryScreen.Customers,CherryScreen.AgentList->agent==null&&noDate
            CherryScreen.Agent,CherryScreen.CustomerList->agent!=null&&agent>0&&customer==null&&noDate
            CherryScreen.Customer->customer!=null&&customer>0&&noDate
            CherryScreen.Ledger->agent==null&&draw
            CherryScreen.Total,CherryScreen.Closed,CherryScreen.Limit->selected(agent)&&customer==null&&draw
            CherryScreen.Statement->selected(agent)&&customer==null&&period
            CherryScreen.Report->selected(customer)&&period
            CherryScreen.Analysis,CherryScreen.History,CherryScreen.Digits,CherryScreen.Commission->selected(customer)&&draw
        }
    }

    internal fun description():String=buildList{
        add(screen.label)
        agent?.let{add(if(it== -1L)"ဒိုင်အားလုံး" else "ဒိုင် #$it")}
        customer?.let{add(if(it== -1L)"ထိုးသားအားလုံး" else "ထိုးသား #$it")}
        if(date!=null){
            add(if(date==end)date.toString() else "$date မှ $end အထိ")
            add(when(session){DrawSession.MORNING->"မနက်ပွဲ";DrawSession.EVENING->"ညနေပွဲ";null->"နှစ်ပွဲလုံး"})
        }
    }.joinToString(" · ")

    internal fun matches(currentAgent:Long?,currentCustomer:Long?,parent:Long?):Boolean =
        valid() && (agent==null||agent== -1L||currentAgent==agent) &&
            (customer==null||customer== -1L||(currentCustomer==customer&&parent==agent))
}

internal fun cherryQuestion(text:String,page:CherryPage?):String {
    val q=text.trim()
    if(q.isEmpty()||page==null)return q
    require(page.valid())
    return q+"\n\nရွေးထားသော စာမျက်နှာ · "+page.description()
}

@Composable internal fun CherryPageEntry(page:CherryPage){
    val open=LocalCherryAiAction.current?:return
    val origin=LocalCherryOrigin.current?:return
    if(WindowInsets.ime.getBottom(LocalDensity.current)>0)return
    val view=LocalView.current
    var anchor by remember{mutableStateOf<Offset?>(null)}
    IconButton({
        if(!origin.opening){
            origin.entry=anchor
            origin.entryDp=42
            origin.opening=true
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            origin.page=page
            open()
        }
    },Modifier.size(48.dp).onGloballyPositioned{
        anchor=it.positionInRoot()+Offset(it.size.width/2f,it.size.height/2f)
    }){
        CherryEntryIcon(Modifier.size(42.dp).clearAndSetSemantics{
            contentDescription="Cherry AI · "+page.screen.label
        })
    }
}

@Composable internal fun CherryPageCue(page:CherryPage,selected:Boolean,enabled:Boolean,
    choose:(Boolean)->Unit,dismiss:()->Unit){
    var show by remember(page){mutableStateOf(false)}
    Row(Modifier.fillMaxWidth().padding(top=6.dp).cherryGlass(17),
        verticalAlignment=Alignment.CenterVertically){
        Row(Modifier.weight(1f).heightIn(min=48.dp).clickable(enabled){show=true}.padding(horizontal=12.dp),
            verticalAlignment=Alignment.CenterVertically){
            Text(if(selected)"✓  ထည့်ပို့မည်" else "မူလစာမျက်နှာ",color=MaterialTheme.colorScheme.secondary,
                style=MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(8.dp))
            Text(if(page.valid())page.description() else page.screen.label,Modifier.weight(1f),
                maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium)
        }
        TextButton({show=true},enabled=enabled){Text("ကြည့်မယ်")}
    }
    if(show)AlertDialog(onDismissRequest={show=false},title={Text("မူလစာမျက်နှာ")},
        text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text(if(page.valid())page.description() else page.screen.label,style=MaterialTheme.typography.titleMedium)
            Text(if(page.valid())"နောက်တစ်ကြိမ် မေးခွန်းပို့တဲ့အခါ အပေါ်က အချက်တွေပါ ထည့်ပို့ပြီး စကားဝိုင်းမှာ သိမ်းပါမယ်။ စာရင်းဖတ်ဖို့ ထပ်မံအတည်ပြုရပါမယ်။"
                else "ရွေးထားတဲ့ အချက်တွေ မစုံသေးပါ။ မူလစာမျက်နှာမှာ ပြန်ရွေးပေးပါ။")
            TextButton({dismiss();show=false},enabled=enabled){Text("စာမျက်နှာကို ဖယ်မယ်")}
        }},
        confirmButton={if(page.valid())TextButton({choose(!selected);show=false},enabled=enabled){
            Text(if(selected)"မထည့်တော့ပါ" else "မေးခွန်းနဲ့ ထည့်ပို့မယ်")
        }},
        dismissButton={TextButton({show=false}){Text("ပိတ်မယ်")}})
}

// A next-page shortcut never includes an unrelated draft implicitly.
internal fun cherryNextPageQuestion(text:String,sendDraft:Boolean):String =
    if(sendDraft&&text.isNotBlank())text.trim()
    else "အရင်ဖတ်ထားတဲ့ စာရင်းရဲ့ နောက်စာမျက်နှာကို ပြပေးပါ။"
