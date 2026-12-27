package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import android.util.AtomicFile
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class CherryFamilyMember(val name:String,val relation:String){
    fun valid()=name.isNotBlank()&&relation.isNotBlank()&&listOf(name,relation).all {
        it==it.trim()&&it.length<=60&&it.none(Char::isISOControl)
    }
}

// This profile never enters prompts, chat backups or speaker identification.
internal object CherryFamilyProfile {
    const val alias="cherry_private_family_v1"
    private fun checkRows(items:List<CherryFamilyMember>){
        require(items.size in 1..12&&items.all{it.valid()}&&items.distinct().size==items.size)
    }
    fun seal(key:SecretKey,items:List<CherryFamilyMember>):ByteArray{
        checkRows(items)
        val rows=JSONArray()
        for(m in items)rows.put(JSONObject().put("name",m.name).put("relation",m.relation))
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key)
        cipher.updateAAD(alias.toByteArray())
        return cipher.iv+cipher.doFinal(rows.toString().toByteArray())
    }
    fun open(key:SecretKey,bytes:ByteArray):List<CherryFamilyMember>{
        require(bytes.size in 29..16384)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,bytes,0,12))
        cipher.updateAAD(alias.toByteArray())
        val rows=JSONArray(String(cipher.doFinal(bytes,12,bytes.size-12),Charsets.UTF_8))
        require(rows.length() in 1..12)
        return List(rows.length()){i->
            val m=rows.getJSONObject(i)
            CherryFamilyMember(m.get("name") as String,m.get("relation") as String)
        }.also(::checkRows)
    }
    private fun file(context:Context)=AtomicFile(File(context.applicationContext.noBackupFilesDir,alias))
    @Synchronized fun load(context:Context):List<CherryFamilyMember>{
        val f=file(context)
        if(!f.baseFile.exists()&&!File(f.baseFile.path+".bak").exists())return emptyList()
        return open(cherryLocalKey(alias,false),f.readFully())
    }
    @Synchronized fun replace(context:Context,before:List<CherryFamilyMember>,after:List<CherryFamilyMember>){
        check(load(context)==before)
        val f=file(context)
        if(after.isEmpty())f.delete() else {
            val bytes=seal(cherryLocalKey(alias,true),after)
            val output=f.startWrite()
            try{output.write(bytes);f.finishWrite(output)}
            catch(e:Exception){f.failWrite(output);throw e}
        }
        check(load(context)==after)
    }
}

@Composable internal fun CherryFamilyPanel(){
    var edit by remember{mutableStateOf(false)}
    CherryPanel("မိသားစု"){
        Text("အမည်နဲ့ တော်စပ်ပုံကို ဒီဖုန်းထဲမှာပဲ သိမ်းပါတယ်။ AI ဆီ မပို့ပါ။ ဘယ်သူမေးနေတယ်ဆိုတာ အလိုအလျောက် မခန့်မှန်းပါ။",style=MaterialTheme.typography.bodyMedium)
        TextButton({edit=true}){Text("မိသားစုစာရင်း ကြည့်ရန် / ပြင်ရန်")}
    }
    if(!edit)return
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var original by remember{mutableStateOf<List<CherryFamilyMember>?>(null)}
    var rows by remember{mutableStateOf(listOf<CherryFamilyMember>())}
    var saving by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf(false)}
    LaunchedEffect(context){
        try{
            rows=withContext(Dispatchers.IO){CherryFamilyProfile.load(context)}
            original=rows
        }catch(e:CancellationException){throw e}
        catch(_:Exception){error=true}
    }
    val cleaned=rows.map{CherryFamilyMember(it.name.trim(),it.relation.trim())}
    val before=original
    val valid=before!=null&&cleaned!=before&&cleaned.all{it.valid()}&&cleaned.distinct().size==cleaned.size
    fun cancel(){if(!saving){if(confirm)confirm=false else edit=false}}
    AlertDialog(onDismissRequest={cancel()},properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn),
        title={Text(if(confirm)"ပြောင်းလဲမှု အတည်ပြုရန်" else "မိသားစုစာရင်း")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                if(error)Text("မိသားစုစာရင်း ဖတ်ရန် သို့မဟုတ် သိမ်းရန် မအောင်မြင်ပါ။",color=MaterialTheme.colorScheme.error)
                if(saving||before==null&&!error)CircularProgressIndicator()
                if(before!=null){
                    if(confirm){
                        if(cleaned.isEmpty())Text("မိသားစုစာရင်း အားလုံးကို ဒီဖုန်းမှ ဖယ်ရှားမယ်။")
                        else {
                            Text("အောက်က "+cleaned.size+" ဦးကိုသာ သိမ်းမယ်။ မပါတဲ့ အမည်တွေကို ဖယ်ရှားမယ်။")
                            cleaned.forEach{Text(it.name+" · "+it.relation)}
                        }
                    }else{
                        Text("သဘောတူထားသူတွေကိုသာ ထည့်ပါ။ တစ်ကွက် စာလုံး ၆၀ အထိ ရေးနိုင်ပါတယ်။")
                        rows.forEachIndexed{i,m->
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text("အဖွဲ့ဝင် "+(i+1),Modifier.weight(1f))
                                IconButton({rows=rows.toMutableList().also{it.removeAt(i)}}){
                                    Icon(Icons.Outlined.Close,"အဖွဲ့ဝင် "+(i+1)+" ဖယ်ရန်")
                                }
                            }
                            OutlinedTextField(m.name,{v->if(v.length<=60)rows=rows.toMutableList().also{it[i]=m.copy(name=v)}},label={Text("အမည်")},singleLine=true)
                            OutlinedTextField(m.relation,{v->if(v.length<=60)rows=rows.toMutableList().also{it[i]=m.copy(relation=v)}},label={Text("တော်စပ်ပုံ")},singleLine=true)
                        }
                        if(rows.size<12)TextButton({rows=rows+CherryFamilyMember("","")}){Text("အဖွဲ့ဝင် ထည့်မယ်")}
                        if(cleaned.distinct().size!=cleaned.size)Text("အမည်နဲ့ တော်စပ်ပုံ ထပ်နေပါတယ်။",color=MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        dismissButton={TextButton({cancel()},enabled=!saving){Text(if(confirm)"ပြန်ပြင်မယ်" else "ပိတ်မယ်")}},
        confirmButton={Button({
            if(!confirm)confirm=true
            else if(before!=null&&!saving){
                saving=true
                scope.launch{
                    try{
                        withContext(Dispatchers.IO){CherryFamilyProfile.replace(context,before,cleaned)}
                        edit=false
                    }catch(e:CancellationException){throw e}
                    catch(_:Exception){error=true}
                    finally{saving=false}
                }
            }
        },enabled=valid&&!saving){Text(if(confirm)"အတည်ပြုမယ်" else "ပြန်စစ်မယ်")}})
}
