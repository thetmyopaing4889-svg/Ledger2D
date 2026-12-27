package com.myanmar.ledger2d.feature.cherryai

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable internal fun CherryBackupPanel(archive:CherryChatArchive,state:CherryChatState?,enabled:Boolean,restored:(CherryChatState)->Unit){
    var mode by remember{mutableStateOf<Boolean?>(null)}
    CherryPanel("AI အရန်သိမ်းခြင်း"){
        Text("စကားဝိုင်းနဲ့ ရွေးချယ်ထားတဲ့ မှတ်စုတွေကို စကားဝှက်နဲ့ သီးသန့်သိမ်းပါ။ စာရင်းဒေတာ၊ ချိတ်ဆက်ခွင့်၊ မိသားစုနဲ့ အထူးရက်တွေ မပါပါ။",
            style=MaterialTheme.typography.bodyMedium)
        TextButton({mode=true},enabled=enabled&&state!=null){Text("အရန်ဖိုင်အသစ် သိမ်းရန်")}
        TextButton({mode=false},enabled=enabled&&state!=null){Text("အရန်ဖိုင်မှ ပြန်ယူရန်")}
    }
    val export=mode?:return
    if(state==null||!enabled)return
    val resolver=LocalContext.current.contentResolver
    val scope=rememberCoroutineScope()
    var password by remember{mutableStateOf("")}
    var repeat by remember{mutableStateOf("")}
    var notes by remember{mutableStateOf(false)}
    var working by remember{mutableStateOf(false)}
    var preview by remember{mutableStateOf<CherryPortableArchive?>(null)}
    var incoming by remember{mutableIntStateOf(0)}
    var summary by remember{mutableStateOf("")}
    var error by remember{mutableStateOf("")}
    fun clear(){password="";repeat=""}
    fun close(){if(!working){clear();mode=null}}
    fun fileChosen(uri:Uri?){
        if(uri==null||password.length<8||working)return
        working=true
        error=""
        val secret=password.toCharArray()
        clear()
        scope.launch{
            try{
                if(export){
                    val count=withContext(Dispatchers.IO){
                        val data=archive.portable(notes)
                        checkNotNull(resolver.openOutputStream(uri,"wt")).use { CherryPortableCodec.save(data,secret,it) }
                        data.chats.size
                    }
                    summary="စကားဝိုင်း "+count+" ခုပါဝင်တဲ့ အရန်ဖိုင် သိမ်းပြီးပါပြီ။"
                }else{
                    val (data,count)=withContext(Dispatchers.IO){
                        val data=checkNotNull(resolver.openInputStream(uri)).use { CherryPortableCodec.open(it,secret) }
                        data to archive.additions(data).size
                    }
                    notes=false
                    incoming=count
                    preview=data
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){
                error=if(export)"သိမ်းလို့ မရပါ။ မှတ်တမ်းရှိမရှိ၊ ဖိုင်အရွယ်နဲ့ သိမ်းခွင့်ကို စစ်ပါ။"
                    else "ဖိုင်ကို စစ်လို့ မရပါ။ AI အရန်ဖိုင်နဲ့ စကားဝှက်ကို စစ်ပါ။"
            }finally{secret.fill(' ');working=false}
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){fileChosen(it)}
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){fileChosen(it)}
    val data=preview
    AlertDialog(onDismissRequest={close()},properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn),
        title={Text(if(export)"AI အရန်ဖိုင်" else "မှတ်တမ်း ပြန်ယူရန်")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                when{
                    working->CircularProgressIndicator()
                    summary.isNotEmpty()->Text(summary)
                    data!=null->{
                        Text("စကားဝိုင်း "+data.chats.size+" ခုအနက် "+incoming+" ခုကို မှတ်တမ်းထဲ ထည့်ပါမယ်။ ရှိပြီးသား ID တွေကို ကျော်ပြီး လက်ရှိစကားဝိုင်းကို မပြောင်းပါ။")
                        Text("အဟောင်းရှာခိုင်းရင် ပြန်ယူထားတဲ့ စာသားအချို့ကို AI ဆီ ပို့နိုင်ပါတယ်။ ယုံကြည်ရတဲ့ ကိုယ်ပိုင်ဖိုင်ကိုပဲ ပြန်ယူပါ။")
                        if(data.notes.isNotEmpty()){
                            if(state.memories.isEmpty()){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Checkbox(notes,{notes=it})
                                    Text("မှတ်စု "+data.notes.size+" ခုပါ ပြန်ယူမယ်")
                                }
                                Text("ပြန်ယူပြီးရင် မှတ်ဉာဏ် အသုံးပြုမှု ပိတ်ထားပါမယ်။ ပြန်မဖွင့်ခင် စစ်ပေးပါ။")
                                if(notes)data.notes.forEach{Text(it.text,style=MaterialTheme.typography.bodyMedium)}
                            }else Text("လက်ရှိ မှတ်စုတွေရှိလို့ ဖိုင်ထဲက မှတ်စုတွေ ကျော်ပါမယ်။")
                        }
                    }
                    else->{
                        Text(if(export)"စာလုံး ၈ လုံးနဲ့အထက် စကားဝှက် သီးသန့်ပေးပါ။ မေ့သွားရင် ပြန်ယူလို့ မရပါ။ ကိုယ်ပိုင်နေရာမှာ သိမ်းပါ။"
                            else "စကားဝှက်ထည့်ပြီး ဖိုင်ရွေးပါ။ ပြန်မယူခင် အရင်စစ်ပြပါမယ်။")
                        Text("အများဆုံး 8 MiB · စကားဝိုင်း 500 ခု · စာ 24,000 စောင်",style=MaterialTheme.typography.bodySmall)
                        OutlinedTextField(password,{password=it},label={Text("စကားဝှက်")},singleLine=true,
                            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),visualTransformation=PasswordVisualTransformation())
                        if(export){
                            OutlinedTextField(repeat,{repeat=it},label={Text("ပြန်ရိုက်ပါ")},singleLine=true,
                                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),visualTransformation=PasswordVisualTransformation())
                            if(state.memories.isNotEmpty())Row(verticalAlignment=Alignment.CenterVertically){
                                Checkbox(notes,{notes=it})
                                Text("ကိုယ်ပိုင်မှတ်စုတွေပါ သိမ်းမယ်")
                            }
                        }
                    }
                }
                if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
            }
        },
        dismissButton={TextButton({close()},enabled=!working){Text("ပိတ်မယ်")}},
        confirmButton={
            if(summary.isEmpty()&&!working){
                if(data==null)Button({
                    try{
                        if(export)save.launch("Cherry-AI-"+System.currentTimeMillis()+".cherryai")
                        else open.launch(arrayOf("*/*"))
                    }catch(_:Exception){error="ဖိုင်ရွေးလို့ မရပါ။"}
                },enabled=password.length>=8&&(!export||password==repeat)){Text(if(export)"သိမ်းမည့်နေရာ" else "ဖိုင်ရွေးမယ်")}
                else Button({
                    working=true
                    error=""
                    scope.launch{
                        try{
                            val next=withContext(Dispatchers.IO){archive.merge(data,state,notes)}
                            restored(next)
                            preview=null
                            summary="မှတ်တမ်း ပြန်ယူပြီးပါပြီ။"
                        }catch(e:CancellationException){throw e}
                        catch(_:Exception){error="အပြည့်အဝ ပြန်ယူလို့ မရပါ။ မှတ်တမ်းကို စစ်ပြီး ထပ်ကြိုးစားပါ။";preview=null;notes=false}
                        finally{working=false}
                    }
                },enabled=incoming>0||notes){Text("အတည်ပြု ပြန်ယူမယ်")}
            }
        })
}
