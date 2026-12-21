package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.myanmar.ledger2d.core.domain.AgentDigitLine
import com.myanmar.ledger2d.feature.main.AgentDigitGrid
import org.json.JSONObject

/** Session-only render data, never a tool grant. Copy fields out of the reviewed
 * native response without keeping a reference to its mutable JSON. */
internal data class CherryDigitSheet(val description:String,val digits:List<AgentDigitLine>){
    companion object {
        fun from(r:JSONObject,description:String):CherryDigitSheet?=runCatching{
            if(r.optString("scope")!="dashboard_detail"||r.optString("status")!="ok"||description.isBlank())return null
            val action=r.getJSONObject("action")
            if(action.optString("view")!="AGENT_DIGIT_LEDGER"||!CherryDashboardInventory.valid(action))return null
            val rows=r.getJSONArray("digits")
            require(rows.length()<=100)
            val digits=List(rows.length()){index->
                val row=rows.getJSONObject(index)
                val digit=row.getString("digit")
                val stake=row.getString("amount").toLong()
                val commission=row.getString("allocatedCommission").toLong()
                require(digit.matches(Regex("[0-9]{2}")) && commission in 0L..stake)
                AgentDigitLine(digit,stake,commission)
            }
            require(digits.zipWithNext().all{(a,b)->a.digit<b.digit})
            require(digits.fold(0L){n,d->Math.addExact(n,d.stake)}==r.getString("stake").toLong())
            require(digits.fold(0L){n,d->Math.addExact(n,d.netCommission)}==r.getString("allocatedCommission").toLong())
            CherryDigitSheet(description,digits)
        }.getOrNull()
    }
}

@Composable internal fun ReviewedDigitButtons(sheets:List<CherryDigitSheet>){
    var current by remember(sheets){mutableStateOf<CherryDigitSheet?>(null)}
    sheets.forEachIndexed{i,s->
        TextButton({current=s}){Text("ဒိုင်ဂဏန်းဇယား "+(i+1)+" · ရှာရန် / စီရန်")}
    }
    current?.let{sheet->
        Dialog(onDismissRequest={current=null},properties=DialogProperties(usePlatformDefaultWidth=false)){
            Surface(Modifier.fillMaxWidth().fillMaxHeight(.92f),shape=MaterialTheme.shapes.large){
                Column(Modifier.padding(14.dp)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                        Text("စစ်ထားသော ဒိုင်ဂဏန်းဇယား",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                        TextButton({current=null}){Text("ပိတ်မည်")}
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                        Text(sheet.description,style=MaterialTheme.typography.bodyMedium)
                        Text("အဖြေထုတ်ချိန်က စာရင်းပါ။ ရှာခြင်း၊ စီခြင်းတို့အတွက် AI ကို ထပ်မခေါ်ပါ။",style=MaterialTheme.typography.bodySmall)
                        AgentDigitGrid(sheet.digits)
                    }
                }
            }
        }
    }
}

// Fixed native screens only. Opening a screen never transfers a model ID,
// a pending approval, the ledger selection, or permission to change anything.
internal val cherryManualViews=listOf(
    CherryScreenDestination.CUSTOMER_REVIEW to "အမြန်သုံးသပ်ချက် · မူလဒိုင်နဲ့ လက်ရှိဒိုင် စစ်ရန်",
    CherryScreenDestination.AGENT_TOTAL to "ဒိုင်ဂဏန်းဇယား · ဒိုင်အလိုက် ကြည့်ရန်",
    CherryScreenDestination.AGENT_LIST to "ဒိုင်အချက်အလက်",
    CherryScreenDestination.CUSTOMER_LIST to "ထိုးသားအချက်အလက်",
    CherryScreenDestination.LIVE to "တိုက်ရိုက်ရလဒ်",
    CherryScreenDestination.WINNING to "ပေါက်ဂဏန်း",
    CherryScreenDestination.HISTORY to "ယခင်ရလဒ် · သုံးသပ်ချက်နှင့် သုတေသန",
    CherryScreenDestination.BETTER_DATA to "Better Data · စည်းမျဉ်းနှင့် မှတ်တမ်း"
)

@Composable internal fun CherryMenu(
    canChange:Boolean, canOpen:Boolean, onNew:()->Unit, onHistory:()->Unit,
    onSettings:()->Unit, onOpen:(CherryScreenDestination)->Unit
){
    ModalDrawerSheet(Modifier.widthIn(max=340.dp)){
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)){
            Text("Cherry AI",style=MaterialTheme.typography.headlineSmall)
            TextButton(onNew,enabled=canChange){Text("စကားဝိုင်းအသစ်")}
            TextButton(onHistory,enabled=canChange){Text("စကားဝိုင်းမှတ်တမ်း")}
            HorizontalDivider()
            Spacer(Modifier.height(14.dp))
            Text("မူလစာမျက်နှာများ",style=MaterialTheme.typography.titleMedium)
            Text("ဒိုင်၊ ထိုးသား၊ ရက်နဲ့ ပွဲကို မူလစာမျက်နှာမှာ ပြန်စစ်ပါ။ ဖွင့်ရုံနဲ့ စာရင်းမပြောင်းပါ။",
                style=MaterialTheme.typography.bodySmall)
            cherryManualViews.forEach{(destination,label)->
                TextButton({onOpen(destination)},enabled=canOpen){Text(label)}
            }
        }
        HorizontalDivider()
        TextButton(onSettings,modifier=Modifier.fillMaxWidth().padding(8.dp)){Text("Cherry AI ဆက်တင်")}
    }
}
