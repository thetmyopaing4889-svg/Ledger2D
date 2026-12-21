package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable internal fun CherryDatesPanel(dates:CherryDates?,busy:Boolean,error:Boolean,
    save:(CherryDates)->Unit){
    var editing by remember(dates){mutableStateOf(false)}
    var confirming by remember(dates){mutableStateOf<CherryDates?>(null)}
    CherryPanel("မိသားစု အထူးရက်များ"){
        Text("ဖုန်းထဲမှာပဲ သိမ်းပြီး စကားဝိုင်းအစမှာ သတိပေးနိုင်ပါတယ်။ AI ဆီ မပို့ပါ။",
            style=MaterialTheme.typography.bodyMedium)
        if(dates==null)Text("အထူးရက်တွေကို ဖတ်မရသေးပါ။",color=MaterialTheme.colorScheme.error)
        else TextButton({editing=true},enabled=!busy){
            Text(if(dates.days.isEmpty())"အထူးရက် ထည့်မယ်" else "အထူးရက်နဲ့ သတိပေးချက် ပြင်မယ်")
        }
    }
    if(!editing||dates==null)return
    val days=remember(dates){mutableStateMapOf<CherryOccasion,String>().also{m->
        dates.days.forEach{(k,d)->m[k]="${d.dayOfMonth}/${d.monthValue}"}
    }}
    var enabled by remember(dates){mutableStateOf(dates.enabled)}
    val ready=days.filterValues{it.isNotBlank()}
    val valid=ready.values.all{cherryDay(it)!=null}
    val next=if(valid)CherryDates(ready.mapValues{checkNotNull(cherryDay(it.value))},enabled&&ready.isNotEmpty())else null
    AlertDialog(onDismissRequest={if(!busy)editing=false},title={Text("အထူးရက်များ")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("ရက်/လ ပုံစံနဲ့ ထည့်ပါ။ ဥပမာ ၂၅/၁၂ ။ ဖျက်လိုတဲ့အကွက်ကို ရှင်းထားပါ။",style=MaterialTheme.typography.bodyMedium)
            CherryOccasion.entries.forEach{kind->
                val value=days[kind].orEmpty()
                OutlinedTextField(value,{days[kind]=it},Modifier.fillMaxWidth(),singleLine=true,enabled=!busy,
                    label={Text(kind.label)},isError=value.isNotBlank()&&cherryDay(value)==null)
            }
            if(!valid)Text("ရက်နဲ့လကို ပြန်စစ်ပါ။",color=MaterialTheme.colorScheme.error)
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("၃ ရက်ကြိုတင် သတိပေးမယ်",Modifier.weight(1f))
                Switch(enabled&&ready.isNotEmpty(),{enabled=it},enabled=!busy&&ready.isNotEmpty())
            }
            Text("ဖွင့်ထားရင် ဒီဖုန်းသုံးသူတွေက နှုတ်ဆက်စကားမှာ အထူးရက်အမျိုးအစားကို မြင်နိုင်ပါတယ်။",
                style=MaterialTheme.typography.bodySmall)
            if(error)Text("မသိမ်းနိုင်ပါ။ ရက်တွေကို ပြန်စစ်ပြီး ထပ်စမ်းပါ။",color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={TextButton({
        if(next!=null){
            if(dates.days.keys.any{it !in next.days})confirming=next else save(next)
        }
    },enabled=!busy&&next!=null&&next!=dates){Text("သိမ်းမယ်")}},
        dismissButton={TextButton({editing=false},enabled=!busy){Text("ပိတ်မယ်")}})
    confirming?.let{pending->
        AlertDialog(onDismissRequest={confirming=null},title={Text("အထူးရက် ဖျက်မလား")},
            text={Text((dates.days.keys-pending.days.keys).joinToString("၊ "){it.label})},
            confirmButton={TextButton({confirming=null;save(pending)},enabled=!busy){Text("ဖျက်ပြီး သိမ်းမယ်")}},
            dismissButton={TextButton({confirming=null}){Text("မဖျက်ပါ")}})
    }
}
