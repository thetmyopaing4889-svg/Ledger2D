package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable internal fun CherryHistoryDialog(archive:CherryChatArchive,active:String,onClose:()->Unit){
    val scope=rememberCoroutineScope()
    var chats by remember{mutableStateOf(emptyList<CherryArchivedChat>())}
    var selected by remember{mutableStateOf<CherryArchivedChat?>(null)}
    var query by remember{mutableStateOf("")}
    var hits by remember{mutableStateOf<List<CherryHistoryHit>?>(null)}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    var deletion by remember{mutableStateOf<CherryArchivedChat?>(null)}
    fun reload(search:Boolean=false){
        if(busy)return
        busy=true;error=""
        scope.launch{
            try {
                chats=withContext(Dispatchers.IO){archive.chats()}
                hits=if(search&&query.isNotBlank())withContext(Dispatchers.IO){archive.search(query,20)}else null
            }catch(e:CancellationException){throw e}
            catch(_:Exception){error="မှတ်တမ်း ဖတ်၍မရပါ။"}
            finally{busy=false}
        }
    }
    LaunchedEffect(Unit){reload()}
    AlertDialog(onDismissRequest=onClose,title={Text(selected?.title?:"စကားဝိုင်းမှတ်တမ်း")},text={
        Column(Modifier.heightIn(max=480.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            val chat=selected
            if(chat!=null){
                LazyColumn(Modifier.weight(1f,fill=false),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    items(chat.messages){m->
                        Text(if(m.role=="user")"သင်" else "Cherry AI",style=MaterialTheme.typography.labelMedium)
                        Text(m.content,style=MaterialTheme.typography.bodyMedium)
                    }
                }
                Row{
                    TextButton({selected=null}){Text("မှတ်တမ်းသို့")}
                    if(chat.id!=active)TextButton({deletion=chat},enabled=!busy){Text("ဖျက်မည်")}
                }
            }else{
                OutlinedTextField(query,{query=it},singleLine=true,label={Text("စကားဝိုင်း ရှာရန်")},modifier=Modifier.fillMaxWidth())
                TextButton({reload(true)},enabled=!busy&&query.isNotBlank()&&query.toByteArray().size<=720){Text("ရှာမယ်")}
                val result=hits
                LazyColumn(Modifier.weight(1f,fill=false)){
                    if(result==null){
                        items(chats){c->TextButton({selected=c},modifier=Modifier.fillMaxWidth()){Text(c.title)}}
                        if(chats.isEmpty()&&!busy)item{Text("စကားဝိုင်းမှတ်တမ်း မရှိသေးပါ။")}
                    }else{
                        items(result){h->
                            TextButton({selected=chats.firstOrNull{it.id==h.chatId}},modifier=Modifier.fillMaxWidth()){
                                Text(h.text, maxLines=4)
                            }
                        }
                        if(result.isEmpty())item{Text("ကိုက်ညီတဲ့ စကားဝိုင်း မတွေ့ပါ။")}
                    }
                }
                if(result!=null)TextButton({hits=null;query=""}){Text("အားလုံးပြမယ်")}
            }
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={TextButton(onClose){Text("ပိတ်မည်")}})
    val target=deletion
    if(target!=null)AlertDialog(onDismissRequest={deletion=null},title={Text("စကားဝိုင်း ဖျက်မလား?")},
        text={Text("ဒီစကားဝိုင်းရဲ့ မူရင်းစာတွေကို ပြန်ရနိုင်တော့မှာ မဟုတ်ပါ။ ကိုယ်တိုင်သိမ်းထားတဲ့ AI မှတ်ဉာဏ်တွေက သီးခြားဖြစ်ပါတယ်။")},
        confirmButton={TextButton({
            deletion=null;busy=true
            scope.launch{
                try{withContext(Dispatchers.IO){archive.deleteChat(target.id)};selected=null;chats=chats.filterNot{it.id==target.id};hits=null}
                catch(e:CancellationException){throw e}
                catch(_:Exception){error="ဖျက်၍မရပါ။"}
                finally{busy=false}
            }
        }){Text("ဖျက်မည်")}},dismissButton={TextButton({deletion=null}){Text("မဖျက်ပါ")}})
}

@Composable internal fun CherryMemoryDialog(state:CherryChatState,onClose:()->Unit,
    onSave:(String?,String,(Boolean)->Unit)->Unit,onRemove:(String)->Unit,onConfigure:(Int,Boolean)->Unit,busy:Boolean){
    var text by remember{mutableStateOf("")}
    var editing by remember{mutableStateOf<String?>(null)}
    var deleting by remember{mutableStateOf<String?>(null)}
    var saveNotice by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("AI မှတ်ဉာဏ်")},text={
        Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("မှတ်ထားစေချင်တဲ့ အချက်တွေကို ဒီမှာ သိမ်းနိုင်ပါတယ်။ ဖွင့်ထားရင် ချိတ်ဆက်ထားတဲ့ AI ဆီ မှတ်ထားတဲ့ အချက်တွေ ပို့ပေးပါမယ်။")
            Text("သိမ်းထားသော အချက် ${state.memories.size} ခု")
            Row{Checkbox(state.memoryEnabled,{onConfigure(state.budget,it)},enabled=!busy);Text("မှတ်ဉာဏ်ကို သုံးမယ်",Modifier.padding(top=12.dp))}
            state.memories.forEach{m->
                Text(m.text)
                Row{
                    TextButton({editing=m.id;text=m.text},enabled=!busy){Text("ပြင်မယ်")}
                    TextButton({deleting=m.id},enabled=!busy){Text("ဖျက်မယ်")}
                }
            }
            OutlinedTextField(text,{text=it;saveNotice=""},label={Text(if(editing==null)"မှတ်ရန်" else "ပြင်ဆင်ရန်")},modifier=Modifier.fillMaxWidth(),enabled=!busy,maxLines=4)
            if(saveNotice.isNotBlank())Text(saveNotice,style=MaterialTheme.typography.bodySmall)
            Row{
                TextButton({saveNotice="";onSave(editing,text){saved->
                    if(saved){editing=null;text="";saveNotice="သိမ်းပြီးပါပြီ။"}
                    else saveNotice="မသိမ်းနိုင်သေးပါ။ စာမပျောက်ပါဘူး။ ထပ်စမ်းနိုင်ပါတယ်။"
                }},enabled=!busy&&text.isNotBlank()&&text.toByteArray().size<=360&&(editing!=null||state.memories.size<8)){Text("သိမ်းမယ်")}
                if(editing!=null)TextButton({editing=null;text="";saveNotice=""},enabled=!busy){Text("မပြင်တော့ပါ")}
            }
            Text("စကားဝိုင်း Token Limit (ခန့်မှန်း)",style=MaterialTheme.typography.titleMedium)
            Text("စမ်းသပ်သတ်မှတ်ချက်: ${state.budget}။ AI က တကယ်အသုံးပြုတဲ့ token အရေအတွက် မဟုတ်ပါ။")
            Row{
                TextButton({onConfigure((state.budget-1000).coerceAtLeast(CherryContextBudget.MIN),state.memoryEnabled)},enabled=!busy&&state.budget>CherryContextBudget.MIN){Text("လျှော့မယ်")}
                TextButton({onConfigure((state.budget+1000).coerceAtMost(CherryContextBudget.MAX),state.memoryEnabled)},enabled=!busy&&state.budget<CherryContextBudget.MAX){Text("တိုးမယ်")}
            }
        }
    },confirmButton={TextButton(onClose,enabled=!busy){Text("ပိတ်မည်")}})
    deleting?.let{id->AlertDialog(onDismissRequest={deleting=null},title={Text("မှတ်ဉာဏ် ဖျက်မလား?")},
        confirmButton={TextButton({deleting=null;onRemove(id)}){Text("ဖျက်မည်")}},
        dismissButton={TextButton({deleting=null}){Text("မဖျက်ပါ")}})}
}
