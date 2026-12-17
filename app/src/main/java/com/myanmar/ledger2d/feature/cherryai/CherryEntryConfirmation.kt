package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.math.BigDecimal

@Composable internal fun CherryEntryConfirmation(
    review:CherryEntryReview,confirming:Boolean,recovering:Boolean,error:String,
    onConfirm:()->Unit,onDismiss:()->Unit,
){
    val t=review.terms;val s=review.target
    AlertDialog(
        onDismissRequest={if(!confirming)onDismiss()},
        title={Text(if(recovering)"စာရင်းသွင်းရလဒ် ပြန်စစ်ရန်" else if(review.drafts.size>1)"စာရင်း ${review.drafts.size} ခု အတည်ပြုပါ" else "စာရင်းသွင်းရန် အတည်ပြုပါ")},
        text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(recovering)"ယခင်အတည်ပြုချက်အတိုင်း ပြန်စစ်မည်။ ထပ်မံသိမ်းဆည်းပြီးသားဖြစ်လျှင် မူလရလဒ်ကိုသာ ပြန်ပြမည်။" else "အောက်ပါစာရင်းကို မသိမ်းရသေးပါ။ အတည်ပြုမှသာ သိမ်းပါမည်။")
            Text("ဒိုင် • ${t.agentName} (#${s.agentId})")
            Text("ထိုးသား • ${t.customerName} (#${s.customerId})")
            Text("ရက်စွဲ • ${s.date} · ${s.session.label}")
            if(review.additionalDrafts.isEmpty())Text("ပုံစံ • ${if(review.draft.format.name=="MANUAL")"အထူး" else review.draft.format.label}")
            Text("ပေါက်ကြေးနှုန်း • ${t.payoutRate}")
            Text("ကော်မရှင်နှုန်း • ${BigDecimal.valueOf(t.commissionRateBasisPoints.toLong(),2).stripTrailingZeros().toPlainString()}%")
            HorizontalDivider()
            if(review.additionalDrafts.isEmpty())Text(review.draft.body) else {
                review.drafts.forEachIndexed{i,d->
                    Text("စာရင်း ${i+1} • ${if(d.format.name=="MANUAL")"အထူး" else d.format.label}",fontWeight=FontWeight.Bold)
                    Text(d.body)
                    val group=t.individualBets[i]
                    group.forEach{bet->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(bet.digit);Text("${bet.amount} ကျပ်")}}
                    Text("စုစုပေါင်း ${group.sumOf{it.amount}} ကျပ်")
                    HorizontalDivider()
                }
                Text("စာရင်းအားလုံး ပေါင်းစုပြီး",fontWeight=FontWeight.Bold)
            }
            HorizontalDivider()
            t.bets.forEach{bet->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text(bet.digit);Text("${bet.amount} ကျပ်")
                }
            }
            HorizontalDivider()
            Text("စုစုပေါင်း ${t.total} ကျပ်",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        }},
        confirmButton={Button(onConfirm,enabled=!confirming){Text(if(confirming)"သိမ်းဆည်းမှု စစ်နေသည်…" else if(recovering)"ရလဒ် ပြန်စစ်မယ်" else "အတည်ပြုပြီး သိမ်းမည်")}},
        dismissButton={TextButton(onDismiss,enabled=!confirming){Text(if(recovering)"ခဏပိတ်မည်" else "မသိမ်းသေးပါ")}},
    )
}
