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
internal data class ReviewedAgentTotal(
    val id: Long, val name: String, val stake: Long, val commission: Long
)
internal data class CherryDigitSheet(
    val description:String,
    val digits:List<AgentDigitLine>,
    val focus:String?,
    val groups:List<ReviewedAgentTotal>
){
    companion object {
        fun from(r:JSONObject,description:String):CherryDigitSheet?=runCatching{
            if(r.optString("scope")!="dashboard_detail"||r.optString("status")!="ok"||description.isBlank())return null
            val action=r.getJSONObject("action")
            if(action.optString("view") !in setOf("AGENT_DIGIT_LEDGER","AGENT_DIGIT_GROUPS")||
                !CherryDashboardInventory.valid(action))return null
            val focus=if(action.has("digit"))action.getString("digit") else null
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
            require(focus==null||digits.all{it.digit==focus})
            val agents=r.getJSONArray("agents")
            require(agents.length()<=20)
            val groups=List(agents.length()){i->
                val row=agents.getJSONObject(i)
                val id=row.getString("id").toLong()
                val name=row.getString("name")
                val stake=row.getString("stake").toLong()
                val commission=row.getString("allocatedCommission").toLong()
                require(id>0 && name.isNotBlank() && commission in 0L..stake)
                ReviewedAgentTotal(id,name,stake,commission)
            }
            require(groups.zipWithNext().all{(left,right)->left.id<right.id})
            if(action.has("agentId"))require(groups.single().id.toString()==action.getString("agentId"))
            require(groups.fold(0L){sum,row->Math.addExact(sum,row.stake)}==r.getString("stake").toLong())
            require(groups.fold(0L){sum,row->Math.addExact(sum,row.commission)}==r.getString("allocatedCommission").toLong())
            CherryDigitSheet(description,digits,focus,groups)
        }.getOrNull()
    }
}

@Composable internal fun ReviewedDigitButtons(sheets:List<CherryDigitSheet>){
    var current by remember(sheets){mutableStateOf<CherryDigitSheet?>(null)}
    sheets.forEachIndexed{i,s->
        val label=if(s.focus==null)"ရှာရန် / စီရန်" else "${s.focus} · ဒိုင်အလိုက်"
        TextButton({current=s}){Text("ဒိုင်ဂဏန်းဇယား "+(i+1)+" · "+label)}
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
                        Text("အဖြေထုတ်ချိန်က စာရင်းပါ။",style=MaterialTheme.typography.bodySmall)
                        if(sheet.focus==null)AgentDigitGrid(sheet.digits)
                        if(sheet.groups.size>1||sheet.focus!=null){
                            val formatter=remember{java.text.NumberFormat.getIntegerInstance(java.util.Locale.US)}
                            Text(sheet.focus?.let{"ဂဏန်း $it · ဒိုင်အလိုက်"}?:"ဂဏန်းအားလုံး · ဒိုင်အလိုက်",
                                style=MaterialTheme.typography.titleSmall)
                            if(sheet.groups.isEmpty())Text("လက်ရှိဒိုင် မရှိပါ။")
                            sheet.groups.forEach{group->
                                HorizontalDivider()
                                Text("${group.name} (#${group.id})",style=MaterialTheme.typography.labelLarge)
                                Text("ထိုးငွေ ${formatter.format(group.stake)} ကျပ် · ကော်မရှင် ${formatter.format(group.commission)} ကျပ်")
                            }
                        }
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
    onSettings:()->Unit, onUsage:()->Unit, onImport:()->Unit, importEnabled:Boolean, onOpen:(CherryScreenDestination)->Unit
){
    ModalDrawerSheet(Modifier.widthIn(max=340.dp)){
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)){
            Text("Cherry AI",style=MaterialTheme.typography.headlineSmall,modifier=Modifier.padding(vertical=12.dp))
            Button(onNew,enabled=canChange,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){
                Text("စကားဝိုင်းအသစ်")
            }
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().cherryGlass(18).padding(horizontal=6.dp)){
                TextButton(onHistory,enabled=canChange,modifier=Modifier.fillMaxWidth()){
                    Text("စကားဝိုင်းမှတ်တမ်း",Modifier.weight(1f),color=LocalContentColor.current)
                }
                HorizontalDivider(Modifier.padding(horizontal=10.dp))
                TextButton(onImport,enabled=importEnabled,modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.weight(1f)){
                        Text("Smart Import")
                        Text("Viber / Messenger",style=MaterialTheme.typography.bodySmall,
                            color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            var showPages by remember { mutableStateOf(false) }
            TextButton({showPages=!showPages},modifier=Modifier.fillMaxWidth()){
                Text("မူလစာမျက်နှာများ",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                Text(if(showPages)"−" else "+",style=MaterialTheme.typography.titleLarge)
            }
            if(showPages){
            Text("ဒိုင်၊ ထိုးသား၊ ရက်နဲ့ ပွဲကို မူလစာမျက်နှာမှာ ပြန်စစ်ပါ။ ဖွင့်ရုံနဲ့ စာရင်းမပြောင်းပါ။",
                style=MaterialTheme.typography.bodySmall)
            cherryManualViews.forEach{(destination,label)->
                TextButton({onOpen(destination)},enabled=canOpen,modifier=Modifier.fillMaxWidth()){
                    Text(label,Modifier.weight(1f),color=if(canOpen)MaterialTheme.colorScheme.onSurface else LocalContentColor.current)
                }
            }
            }
        }
        HorizontalDivider()
        Box(Modifier.padding(horizontal=16.dp)){UsageLink(onUsage)}
        TextButton(onSettings,modifier=Modifier.fillMaxWidth().padding(8.dp)){Text("Cherry AI ဆက်တင်")}
    }
}
