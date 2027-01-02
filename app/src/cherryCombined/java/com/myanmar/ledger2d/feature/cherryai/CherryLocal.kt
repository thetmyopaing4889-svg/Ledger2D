package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.cherryai.pilot.CombinedV9
import kotlinx.coroutines.*

internal fun observeCherryProfile(context: Context, scope: CoroutineScope, attempts: CherryAttemptHistory,
    key: Long, customer: Boolean) {
    attempts.localComparison(key,"pending")
    scope.launch {
        val detail = try {
            runInterruptible(Dispatchers.IO) {
                val local = CombinedV9(context.noBackupFilesDir)
                if (!local.installed()) "model or suite missing / skipped"
                else local.observe(customer) { !scope.isActive || Thread.currentThread().isInterrupted }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            "local runtime unavailable"
        } catch (_: LinkageError) {
            "local runtime incompatible"
        }
        attempts.localComparison(key,detail)
    }
}

@Composable
internal fun CherryLocalSettings(enabled: Boolean) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(-1) }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    suspend fun refresh() {
        state = withContext(Dispatchers.IO) {
            val local = CombinedV9(context.noBackupFilesDir)
            when {
                local.installed() -> 2
                local.hasSuite() -> 1
                else -> 0
            }
        }
    }
    LaunchedEffect(Unit) { refresh() }
    fun change(uri: Uri?, model: Boolean) {
        if (working || !enabled) return
        working = true
        message = ""
        scope.launch {
            try {
                runInterruptible(Dispatchers.IO) {
                    val local = CombinedV9(context.noBackupFilesDir)
                    if (uri == null) local.remove()
                    else checkNotNull(context.contentResolver.openInputStream(uri)).use { source ->
                        local.install(source,model) { !scope.isActive || Thread.currentThread().isInterrupted }
                    }
                }
                message = if (uri == null) "စမ်းသပ်ဖိုင်တွေ ဖယ်ပြီးပါပြီ။" else "ဖိုင်ကို စစ်ပြီးပါပြီ။"
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { message = "ဖိုင်မမှန်တာ ဒါမှမဟုတ် စမ်းသပ်နေဆဲ ဖြစ်နိုင်ပါတယ်။" }
            finally { working = false }
            refresh()
        }
    }
    val suite = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { uri -> change(uri,false) } }
    val model = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { uri -> change(uri,true) } }
    Text("Local AI V9 · ဒိုင်ပေါက်ကြေးနဲ့ ထိုးသားကော်မရှင် စစ်တဲ့အခါ ရလဒ်ကို Diagnostics မှာ ယှဉ်ပြမယ်။ V9 က စာရင်းကို မပြင်ပါ။")
    if (working) Text("ဖိုင်ကို စစ်နေပါတယ်…")
    else when (state) {
        0 -> TextButton({ suite.launch(arrayOf("*/*")) },enabled=enabled) { Text("cherry-v9a.suite ရွေးမယ်") }
        1 -> TextButton({ model.launch(arrayOf("*/*")) },enabled=enabled) { Text("V9 model.litertlm ရွေးမယ်") }
        2 -> Text("V9 ဖိုင်တွေ ထည့်ထားပြီးပါပြီ။")
    }
    if (message.isNotEmpty()) Text(message)
    if (state > 0) TextButton({ change(null,false) },enabled=enabled && !working) { Text("စမ်းသပ်ဖိုင်တွေကို ဒီ App ထဲက ဖယ်မယ်") }
}
