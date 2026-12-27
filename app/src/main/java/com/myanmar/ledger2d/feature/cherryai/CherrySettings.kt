package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable internal fun CherryPanel(title:String,body:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().cherryGlass(23).padding(horizontal=18.dp,vertical=16.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(title,Modifier.semantics{heading()},style=MaterialTheme.typography.titleMedium,
            color=MaterialTheme.colorScheme.secondary,fontWeight=FontWeight.SemiBold)
        body()
    }
}

@Composable internal fun UsageLink(action:()->Unit){
    TextButton(action,modifier=Modifier.fillMaxWidth()){
        Icon(Icons.Outlined.Insights,null)
        Spacer(Modifier.width(10.dp))
        Text("AI အသုံးပြုမှု",Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null)
    }
}

@Composable internal fun CherryModelOptions(current:String,enabled:Boolean,change:(String)->Unit){
    Column(Modifier.selectableGroup()){
        listOf("auto" to "အလိုအလျောက်","gemma" to "Gemma · Cloudflare","groq" to "GPT-OSS · Groq").forEach{(v,label)->
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).selectable(current==v,enabled,Role.RadioButton){change(v)},
                verticalAlignment=Alignment.CenterVertically){
                RadioButton(current==v,null,enabled=enabled)
                Spacer(Modifier.width(14.dp))
                Text(label)
            }
        }
    }
}

@Composable internal fun CherrySettings(
    usage:CherryUsageView,usageFirst:Boolean,close:()->Unit,model:@Composable ()->Unit,
    appearance:@Composable ()->Unit,conversations:@Composable ()->Unit,diagnostics:@Composable ()->Unit,
    family:@Composable ()->Unit,version:String,canDisconnect:Boolean,disconnect:()->Unit
){
    var detail by remember{mutableStateOf(usageFirst)}
    var check by remember{mutableStateOf(false)}
    val scroll=rememberScrollState()
    val usageScroll=rememberScrollState()
    fun back(){if(detail&&!usageFirst)detail=false else close()}
    Dialog(onDismissRequest={back()},properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background,
            contentColor=MaterialTheme.colorScheme.onBackground){
            Column(Modifier.safeDrawingPadding().widthIn(max=580.dp).fillMaxHeight().padding(horizontal=16.dp)){
                Row(Modifier.fillMaxWidth().heightIn(min=62.dp),verticalAlignment=Alignment.CenterVertically){
                    if(detail&&!usageFirst)IconButton({back()}){Icon(Icons.AutoMirrored.Outlined.ArrowBack,"နောက်သို့")}
                    else CherryEntryIcon(Modifier.size(44.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(if(detail)"AI အသုံးပြုမှု" else "Cherry AI ဆက်တင်",
                        Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    IconButton(close){Icon(Icons.Outlined.Close,"ပိတ်မယ်")}
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(if(detail)usageScroll else scroll)
                    .padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                    if(detail)CherryUsageDashboard(usage) else {
                        CherryPanel("မော်ဒယ်"){
                            model()
                            HorizontalDivider()
                            UsageLink{detail=true}
                        }
                        CherryPanel("မျက်နှာပြင်"){appearance()}
                        CherryPanel("စကားဝိုင်းနဲ့ မှတ်ဉာဏ်"){conversations()}
                        family()
                        CherryPanel("ကိုယ်ရေးအချက်အလက်"){
                            Text("မေးခွန်းဖြေဖို့ လိုအပ်တဲ့ စာသား၊ ဖွင့်ထားတဲ့ မှတ်ဉာဏ်နဲ့ ဖုန်းထဲက စစ်ဆေးရလဒ်တွေကို Cloudflare သို့မဟုတ် Groq ဆီ ပို့နိုင်ပါတယ်။",
                                style=MaterialTheme.typography.bodyMedium)
                            Text("တောင်းထားတဲ့ စာရင်းကို ဖတ်ပေးနိုင်ပါတယ်။ စာရင်းပြောင်းလဲမှုကို ဖုန်းမှာ အတည်ပြုပြီးမှ သိမ်းပါမယ်။",
                                style=MaterialTheme.typography.bodyMedium)
                            Text("မူလစာမျက်နှာက ရွေးထားတဲ့ အချက်တွေကို ထည့်ပို့ဖို့ ရွေးမှသာ မေးခွန်းနဲ့ ပို့ပါမယ်။",
                                style=MaterialTheme.typography.bodyMedium)
                            Text("ချိတ်ဆက်မှု ဖြုတ်ရင်လည်း ဖုန်းထဲက စကားဝိုင်းမှတ်တမ်းနဲ့ စာရင်းတွေ မပျက်ပါ။",
                                style=MaterialTheme.typography.bodyMedium)
                            TextButton({check=true},enabled=canDisconnect){Text("ချိတ်ဆက်မှု ဖြုတ်မယ်")}
                        }
                        CherryPanel("ဗားရှင်းနဲ့ စမ်းသပ်ချက်"){
                            Text(version,style=MaterialTheme.typography.bodySmall)
                            diagnostics()
                        }
                    }
                }
            }
        }
    }
    if(check)AlertDialog(onDismissRequest={check=false},title={Text("ချိတ်ဆက်မှု ဖြုတ်မလား")},
        text={Text("မပို့ရသေးတဲ့ စာမူ ပျောက်ပါမယ်။ Cherry ကို ပြန်သုံးဖို့ ချိတ်ဆက်ဖိုင် လိုပါမယ်။")},
        confirmButton={TextButton({check=false;disconnect()},enabled=canDisconnect){Text("ဖြုတ်မယ်")}},
        dismissButton={TextButton({check=false}){Text("မဖြုတ်ပါ")}})
}
