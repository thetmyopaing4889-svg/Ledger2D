package com.myanmar.ledger2d.feature.cherryai

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val LocalCherryAiAction = compositionLocalOf<(() -> Unit)?> { null }

@Composable internal fun CherryAiHomeEntry(modifier: Modifier = Modifier) {
    val open=LocalCherryAiAction.current ?: return
    IconButton(open,modifier.size(48.dp).semantics { contentDescription="Cherry AI" }) {
        Image(painterResource(com.myanmar.ledger2d.R.drawable.btn_cherry_orb),contentDescription=null,modifier=Modifier.size(38.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun CherryAiScreen(nativeRead: CherryNativeRead, onBack:()->Unit) {
    val context=LocalContext.current
    val access=remember(context){CherryAccess(context)}
    val scope=rememberCoroutineScope()
    var token by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(false) }
    LaunchedEffect(access){token=withContext(Dispatchers.IO){access.load()};loaded=true}
    var setup by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    val history=remember { mutableStateListOf<CherryMessage>() }
    var runningQuestion by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var client by remember { mutableStateOf<CherryAiClient?>(null) }
    var preference by remember { mutableStateOf("auto") }
    var deep by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var diagnostics by remember { mutableStateOf(false) }
    var lastReceipt by remember { mutableStateOf("") }
    val clipboard=LocalClipboardManager.current
    val list=rememberLazyListState()
    fun stop(){client?.cancel();job?.cancel()}
    DisposableEffect(Unit){onDispose {client?.cancel();job?.cancel()}}
    fun start(){
        val key=token ?: return
        val q=prompt.trim()
        if(busy||q.isBlank())return
        if(q.toByteArray().size>8000){status="မေးခွန်းကို အပိုင်းခွဲပြီး မေးပေးပါနော်။";return}
        val session=CherryAiClient();client=session;busy=true;prompt="";runningQuestion=q;answer="";status="Cherry စဉ်းစားနေပါတယ်…"
        val trace=CherryDiagnostic(SystemClock.elapsedRealtime(),preference,deep)
        var terminal="failed"
        var diagnosticError=""
        job=scope.launch {
            try {
                session.ask(key,history.toList(),q,preference,deep,nativeRead::directoryCount){ event ->
                    withContext(Dispatchers.Main.immediate){
                        trace.observe(event,SystemClock.elapsedRealtime())
                        when(event.type){
                            "search"->status="လိုအပ်တဲ့ အချက်အလက်တွေ ရှာနေပါတယ်…"
                            "native_read"->status="App ထဲက စာရင်းတွေ စစ်နေပါတယ်…"
                            "route"->status="Cherry စဉ်းစားနေပါတယ်…"
                            "text"->{answer+=event.text;status=""}
                        }
                    }
                }
                if(answer.isBlank())throw CherryFailure("incomplete")
                history.add(CherryMessage("user",q));history.add(CherryMessage("assistant",answer))
                runningQuestion="";answer="";status="";terminal="complete"
            }catch(e:CancellationException){
                terminal="canceled";diagnosticError="client_canceled"
                status="ရပ်ထားပါတယ်။ ထပ်မေးနိုင်ပါတယ်။";prompt=q
            }catch(e:Exception){
                diagnosticError=(e as? CherryFailure)?.code ?: "transport_or_client_error"
                if(diagnosticError=="canceled")terminal="canceled"
                status=when((e as? CherryFailure)?.code){
                    "unauthorized"->"ချိတ်ဆက်စကားဝှက် မှားနေပါတယ်။ ဆက်တင်မှာ ပြန်ထည့်ပါ။"
                    "disabled"->"Cherry AI ကို Server မှာ ဖွင့်ပေးဖို့ လိုသေးပါတယ်။"
                    "rate_limited","quota_exhausted"->"AI အသုံးပြုခွင့် ခဏပြည့်နေပါတယ်။ နောက်မှ ထပ်မေးပါနော်။"
                    "canceled"->"ရပ်ထားပါတယ်။"
                    else->"ဆက်သွယ်မှု အဆင်မပြေသေးပါ။ ထပ်မေးကြည့်ပါနော်။"
                }
                prompt=q
            }finally{
                lastReceipt=trace.receipt(terminal,SystemClock.elapsedRealtime(),diagnosticError)
                busy=false;client=null;job=null
            }
        }
    }
    LaunchedEffect(history.size,answer.length,runningQuestion){
        val last=list.layoutInfo.totalItemsCount-1
        if(last>=0)list.scrollToItem(last)
    }
    Scaffold(
        topBar={TopAppBar(title={Row(verticalAlignment=Alignment.CenterVertically){
            Image(painterResource(com.myanmar.ledger2d.R.drawable.btn_cherry_orb),contentDescription=null,modifier=Modifier.size(32.dp))
            Spacer(Modifier.width(8.dp));Text("Cherry AI")
        }},navigationIcon={
            TextButton({stop();onBack()}){Text("နောက်သို့")}
        },actions={TextButton({settings=true},enabled=!busy&&token!=null){Text("ဆက်တင်")}})},
        containerColor=MaterialTheme.colorScheme.background
    ){ padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().padding(horizontal=16.dp)) {
            if(!loaded){CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally));return@Column}
            if(token==null){
                Spacer(Modifier.height(28.dp))
                Text("Cherry AI ချိတ်ဆက်ရန်",style=MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                Text("ကိုယ်ပိုင်ချိတ်ဆက်စကားဝှက်ကို တစ်ကြိမ် ထည့်ပေးပါ။")
                OutlinedTextField(setup,{setup=it.trim()},label={Text("ချိတ်ဆက်စကားဝှက်")},
                    visualTransformation=PasswordVisualTransformation(),singleLine=true,enabled=!connecting,modifier=Modifier.fillMaxWidth().padding(vertical=12.dp))
                Button({scope.launch{
                    connecting=true
                    val entered=setup
                    try{
                        CherryAiClient.verify(entered)
                        withContext(Dispatchers.IO){access.save(entered)}
                        token=entered;setup="";status=""
                    }catch(e:CancellationException){throw e}
                    catch(e:Exception){
                        status=when((e as? CherryFailure)?.code){
                            "unauthorized"->"ချိတ်ဆက်စကားဝှက် မှားနေပါတယ်။"
                            "disabled"->"Cherry AI ကို Server မှာ ဖွင့်ပေးဖို့ လိုသေးပါတယ်။"
                            else->"ချိတ်ဆက်၍ မရသေးပါ။ ပြန်စမ်းကြည့်ပါ။"
                        }
                    }finally{connecting=false}
                }},enabled=!connecting&&tokenPattern.matches(setup),modifier=Modifier.fillMaxWidth()){Text(if(connecting)"ချိတ်ဆက်နေပါတယ်…" else "ချိတ်ဆက်မည်")}
                if(status.isNotEmpty())Text(status,color=MaterialTheme.colorScheme.error)
            }else{
                LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=list,verticalArrangement=Arrangement.spacedBy(10.dp),
                    contentPadding=PaddingValues(vertical=14.dp)) {
                    if(history.isEmpty()&&runningQuestion.isBlank())item{
                        Bubble(CherryMessage("assistant","မင်္ဂလာပါရှင့်။ Cherry သုံးနည်းနဲ့ ပတ်သက်ပြီး သိချင်တာ မေးလို့ရပါတယ်နော်။"))
                    }
                    items(history){Bubble(it)}
                    if(runningQuestion.isNotBlank())item{Bubble(CherryMessage("user",runningQuestion))}
                    if(answer.isNotBlank())item{Bubble(CherryMessage("assistant",answer))}
                }
                if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(vertical=6.dp))
                Row(Modifier.fillMaxWidth().padding(bottom=10.dp),verticalAlignment=Alignment.CenterVertically){
                    OutlinedTextField(prompt,{prompt=it},placeholder={Text("Cherry ကို မေးပါ…")},modifier=Modifier.weight(1f),maxLines=4,enabled=!busy)
                    Spacer(Modifier.width(8.dp))
                    Button(if(busy)({stop()})else({start()}),enabled=busy||prompt.isNotBlank()){Text(if(busy)"ရပ်မယ်" else "ပို့မယ်")}
                }
            }
        }
    }
    if(settings)AlertDialog(onDismissRequest={settings=false},title={Text("Cherry AI ဆက်တင်")},text={
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
            listOf("auto" to "အလိုအလျောက်","gemma" to "Gemma","groq" to "GPT-OSS").forEach{(v,label)->
                Row(verticalAlignment=Alignment.CenterVertically){RadioButton(preference==v,{preference=v});Text(label)}
            }
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(deep,{deep=it});Text("အသေးစိတ် စဉ်းစားမယ်")}
            TextButton({settings=false;diagnostics=true},enabled=lastReceipt.isNotBlank()){Text("နောက်ဆုံး AI စမ်းသပ်ချက် (Diagnostics)")}
            TextButton({history.clear();runningQuestion="";answer="";status="";lastReceipt="";settings=false}){Text("စကားဝိုင်းအသစ်")}
            TextButton({scope.launch{
                try{withContext(Dispatchers.IO){access.clear()};token=null;history.clear();runningQuestion="";answer="";prompt="";status="";lastReceipt=""}
                catch(_:Exception){status="ချိတ်ဆက်မှု ရှင်း၍မရပါ။"}
                settings=false
            }}){Text("ချိတ်ဆက်မှု ဖြုတ်မည်")}
        }
    },confirmButton={TextButton({settings=false}){Text("ပြီးပြီ")}})
    if(diagnostics)AlertDialog(onDismissRequest={diagnostics=false},title={Text("AI စမ်းသပ်ချက်")},text={
        Column(Modifier.heightIn(max=500.dp).verticalScroll(rememberScrollState())){
            Text(lastReceipt,style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton({clipboard.setText(AnnotatedString(lastReceipt))}){Text("ကူးယူမည်")}},
        dismissButton={TextButton({diagnostics=false}){Text("ပိတ်မည်")}})
}

@Composable private fun Bubble(message: CherryMessage) {
    val mine=message.role=="user"
    Box(Modifier.fillMaxWidth(),contentAlignment=if(mine) Alignment.CenterEnd else Alignment.CenterStart){
        Surface(shape=RoundedCornerShape(20.dp),color=if(mine)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            tonalElevation=if(mine)0.dp else 1.dp,modifier=Modifier.widthIn(max=340.dp)){
            Text(message.content,Modifier.padding(14.dp),color=if(mine)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
        }
    }
}
