package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myanmar.cherrydirectcapture.DirectImportPlatform
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.feature.cherryai.*
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

@Composable internal fun SmartEntryScreen(container:AppContainer, vm:LedgerViewModel, initial:ImportTarget?, onBack:()->Unit){
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val scope=rememberCoroutineScope()
    var started by remember { mutableStateOf(runCatching{!SmartSession.free(DirectEntryJournal.load(context))}.getOrDefault(true)) }
    if(started){DirectQuickEntryScreen(vm,onBack);return}

    var agent by remember{mutableStateOf(initial?.agent?:0L)}
    var customer by remember{mutableStateOf(initial?.customer?:0L)}
    var day by remember{mutableStateOf(initial?.date?.toString().orEmpty())}
    var session by remember{mutableStateOf(initial?.session)}
    var source by remember{mutableStateOf(initial?.source.orEmpty())}
    var chat by remember{mutableStateOf(initial?.chat.orEmpty())}
    var busy by remember{mutableStateOf(false)}
    val agents by vm.agents.collectAsStateWithLifecycle()
    val customers by remember(agent){vm.customers(agent)}.collectAsStateWithLifecycle(initialValue=emptyList())
    val parent=agents.find{it.id==agent}
    val children=customers.filter{it.agentId==agent}
    val person=children.find{it.id==customer}
    val date=remember(day){runCatching{
        if('.' in day)LocalDate.parse(day,DateTimeFormatter.ofPattern("d.M.uuuu").withResolverStyle(ResolverStyle.STRICT))
        else LocalDate.parse(day)
    }.getOrNull()}
    val missing=listOfNotNull("ဒိုင်".takeIf{parent==null},"ထိုးသား".takeIf{person==null},
        "ရက်စွဲ".takeIf{date==null},"အကြိမ်".takeIf{session==null},"App".takeIf{source.isBlank()},
        "Chat အမည်".takeIf{chat.isBlank()})
    val target=if(missing.isEmpty())ImportTarget(agent,customer,checkNotNull(date),checkNotNull(session),source,chat.trim()) else null
    var snapshot by remember(target){mutableStateOf<ImportSnapshot?>(null)}
    var error by remember(target){mutableStateOf("")}
    LaunchedEffect(target){
        if(target!=null)try{snapshot=withContext(Dispatchers.IO){target.snapshot(container)}}
        catch(e:CancellationException){throw e}
        catch(_:Exception){error="ဒိုင်၊ ထိုးသား၊ ဖွင့်ရက်နဲ့ Chat အမည်ကို ပြန်စစ်ပါ။"}
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)){
        TextButton(onBack,enabled=!busy){Text("‹ Cherry AI")}
        Text("Smart Import",style=MaterialTheme.typography.headlineSmall)
        PremiumScopeDropdown("ဒိုင်",parent?.name?:"ရွေးပါ",agents.map{it.id to (it.name+" (#"+it.id+")")},agent,
            Modifier.fillMaxWidth(),enabled=!busy){agent=it;customer=0L}
        PremiumScopeDropdown("ထိုးသား",person?.name?:"ရွေးပါ",children.map{it.id to (it.name+" (#"+it.id+")")},customer,
            Modifier.fillMaxWidth(),enabled=!busy&&parent!=null){customer=it}
        OutlinedTextField(day,{day=it},label={Text("ရက်စွဲ (1.1.2026 / 2026-01-01)")},singleLine=true,enabled=!busy)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            DrawSession.entries.forEach{value->
                FilterChip(session==value,{session=value},{Text(if(value==DrawSession.MORNING)"မနက်" else "ညနေ")},enabled=!busy)
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            listOf("VIBER","MESSENGER").forEach{app->
                FilterChip(source==app,{if(source!=app){source=app;chat=""}},{Text(app)},enabled=!busy)
            }
        }
        OutlinedTextField(chat,{chat=it},label={Text("Chat ခေါင်းစဉ် အတိအကျ")},singleLine=true,enabled=!busy)
        if(missing.isNotEmpty())Text(missing.joinToString("၊ ")+" ဖြည့်ပေးပါ။")
        if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
        snapshot?.let{shown->
            val t=shown.target
            Text(shown.names+"\n"+t.label+"\nသွင်းပြီးသား "+shown.entries.size+" စောင်")
            Text("၁။ App ထဲမှာ Search အကွက် အလွတ်ကို ရွေးပြီး ရှာ ကိုနှိပ်ပါ။ ရလဒ်မှန်ရင် ဖွင့် ကိုနှိပ်ပါ။ နာမည်တူရင် ကိုယ်တိုင်ရွေးပါ။")
            Text("၂။ လူမှန်ကြောင်းစစ်ပြီး နောက်ဆုံးစာဘက်က စပါ။ ပွဲစစ် တစ်ချက်နှိပ်တိုင်း မြင်ရတဲ့စာထဲက ရွေးထားတဲ့အကြိမ်ကို အမှန်ခြစ်ပြီး တစ်မျက်နှာအထိ ရွှေ့ပေးမယ်။ ရပ်သွားရင် စာပြည့်စုံမှုကို ပြန်စစ်ပါ။")
            Text("၃။ လိုအပ်ရင် ကိုယ်တိုင်ရွှေ့ပြီး 🍒 နဲ့ ဖမ်းပါ။ Stop နှိပ်ပြီး Preview မှာ စစ်ပါ။ ၁၅ မိနစ်အတွင်း အတည်ပြုပါ။ ဖုန်းလော့ခ်ကျရင် ပြန်စရပါမယ်။")
            Button(enabled=!busy,onClick={
                error=""
                when{
                    !DirectImportPlatform.installed(context,t.pkg)->error="ရွေးထားတဲ့ App ကို ဖွင့်မရပါ။"
                    !DirectImportPlatform.snapshot(context).canReveal->error="Accessibility မှာ Capture ဖွင့်ပြီး ပြန်နှိပ်ပါ။"
                    else->{
                        busy=true
                        scope.launch {
                            try{
                                val fresh=withContext(Dispatchers.IO){t.snapshot(container)}
                                if(fresh!=shown){snapshot=fresh;error="စာရင်းပြောင်းသွားလို့ ပြန်စစ်ပါ။";return@launch}
                                if(lifecycle.currentState!=Lifecycle.State.RESUMED)return@launch
                                SmartSession.begin(context,fresh)
                                if(DirectImportPlatform.startSource(context,t.pkg))started=true
                                else {DirectEntryJournal.cancelCapture(context);error="Capture စတင်လို့မရပါ။"}
                            }catch(e:CancellationException){throw e}
                            catch(_:Exception){error="လက်ကျန်စာရင်းနဲ့ ဖွင့်ရက် ပြန်စစ်ပါ။"}
                            finally{busy=false}
                        }
                    }
                }
            }){Text(t.source+" ဖွင့်မည်")}
            TextButton({DirectImportPlatform.settings(context)},enabled=!busy){Text("Accessibility ဆက်တင်")}
        }
    }
}
