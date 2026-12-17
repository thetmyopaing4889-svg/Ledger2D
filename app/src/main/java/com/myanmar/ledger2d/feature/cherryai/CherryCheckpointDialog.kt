package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun CherryCheckpointDialog(
    archive: CherryChatArchive, composer: String, close: () -> Unit, prepare: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var records by remember { mutableStateOf<List<CherryCheckpoint>?>(null) }
    var editing by remember { mutableStateOf<CherryCheckpoint?>(null) }
    var deleting by remember { mutableStateOf<CherryCheckpoint?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun runRequest(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = ""
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "မှတ်စုကို ဖတ်ယူတာ၊ ပြောင်းလဲတာ မအောင်မြင်ပါ။ ပိတ်ပြီး ပြန်စစ်ပါ။"
            } finally {
                busy = false
            }
        }
    }
    fun save(before: CherryCheckpoint?, after: CherryCheckpoint?) = runRequest {
        records = withContext(Dispatchers.IO) { archive.updateCheckpoint(before, after) }
        editing = null
    }
    LaunchedEffect(archive) {
        runRequest { records = withContext(Dispatchers.IO) { archive.checkpoints() } }
    }
    val draft = editing
    val list = records
    AlertDialog(
        onDismissRequest = { if (!busy) { if (draft == null) close() else editing = null } },
        title = { Text(draft?.kind?.label ?: "လုပ်လက်စနဲ့ ဆုံးဖြတ်ချက်များ") },
        text = {
            key(draft?.id) {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ဒီမှတ်စုတွေကို ဖုန်းထဲမှာပဲ သီးခြားသိမ်းမယ်။ မေးခွန်းထဲ ထည့်ပြီး ပို့မှသာ ရွေးထားတဲ့စာကို AI ဆီ ပို့မယ်။",
                        style = MaterialTheme.typography.bodySmall)
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                    if (draft != null) {
                        val task = draft.kind == CherryCheckpointKind.TASK
                        @Composable fun field(label: String, value: String, set: (String) -> Unit) {
                            val bytes = value.toByteArray().size
                            OutlinedTextField(value, set, label = { Text(label) }, enabled = !busy,
                                modifier = Modifier.fillMaxWidth(), maxLines = 5,
                                isError = bytes > CherryCheckpoint.FIELD_BYTES,
                                supportingText = { Text("$bytes / ${CherryCheckpoint.FIELD_BYTES} bytes") })
                        }
                        field(if (task) "လုပ်ချင်တာ" else "ဆုံးဖြတ်ထားတာ", draft.goal) {
                            editing = draft.copy(goal = it)
                        }
                        if (task) {
                            field("ပြီးထားတာ (ရှိရင်)", draft.progress) { editing = draft.copy(progress = it) }
                            field("ဆက်လုပ်ရန်", draft.nextStep) { editing = draft.copy(nextStep = it) }
                        }
                    } else if (list != null) {
                        for (kind in listOf(CherryCheckpointKind.TASK, CherryCheckpointKind.DECISION)) {
                            OutlinedButton(onClick = {
                                editing = CherryCheckpoint(UUID.randomUUID().toString(), kind, "")
                            }, enabled = !busy && list.size < CherryCheckpoint.MAX_COUNT) {
                                Text(kind.label + " အသစ်မှတ်မယ်")
                            }
                        }
                        if (list.size >= CherryCheckpoint.MAX_COUNT) Text("မှတ်စု ပြည့်နေပါပြီ။")
                        if (composer.isNotBlank()) Text("မပို့ရသေးတဲ့ မေးခွန်းရှိလို့ မှတ်စုကို အစားမထိုးပါဘူး။")
                        for (note in list) {
                            HorizontalDivider()
                            Text(if (note.done) "ပြီးပြီ" else note.kind.label, style = MaterialTheme.typography.labelLarge)
                            Text(note.goal)
                            if (note.progress.isNotBlank()) Text("ပြီးထားတာ — " + note.progress)
                            if (note.nextStep.isNotBlank()) Text("ဆက်လုပ်ရန် — " + note.nextStep)
                            if (!note.done) TextButton(onClick = {
                                runRequest {
                                    val text = withContext(Dispatchers.IO) { archive.checkpointDraft(note, composer) }
                                    prepare(text)
                                }
                            }, enabled = !busy && composer.isBlank()) { Text("မေးခွန်းထဲ ထည့်မယ်") }
                            if (note.kind == CherryCheckpointKind.TASK) TextButton(onClick = {
                                save(note, note.copy(done = !note.done))
                            }, enabled = !busy) { Text(if (note.done) "ပြန်ဖွင့်မယ်" else "ပြီးပြီလို့ မှတ်မယ်") }
                            Row {
                                TextButton({ editing = note }, enabled = !busy) { Text("ပြင်မယ်") }
                                TextButton({ deleting = note }, enabled = !busy) { Text("ဖျက်မယ်") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (draft == null) TextButton(close, enabled = !busy) { Text("ပိတ်မယ်") }
            else {
                val item = draft.copy(goal = draft.goal.trim(), progress = draft.progress.trim(),
                    nextStep = draft.nextStep.trim())
                TextButton({ save(list?.find { it.id == item.id }, item) },
                    enabled = !busy && item.goal.isNotEmpty() &&
                        (item.kind != CherryCheckpointKind.TASK || item.nextStep.isNotEmpty()) &&
                        listOf(draft.goal, draft.progress, draft.nextStep).all {
                            it.toByteArray().size <= CherryCheckpoint.FIELD_BYTES
                        }) { Text("သိမ်းမယ်") }
            }
        },
        dismissButton = {
            if (draft != null) TextButton({ editing = null }, enabled = !busy) { Text("မပြင်တော့ပါ") }
        }
    )
    deleting?.let { note ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("ဒီမှတ်စုကို ဖျက်မလား?") },
            text = { Text("ပို့ပြီးသား စကားဝိုင်းထဲက စာတွေ ကျန်နေပါမယ်။") },
            confirmButton = { TextButton({ deleting = null; save(note, null) }) { Text("ဖျက်မယ်") } },
            dismissButton = { TextButton({ deleting = null }) { Text("မဖျက်ပါ") } })
    }
}
