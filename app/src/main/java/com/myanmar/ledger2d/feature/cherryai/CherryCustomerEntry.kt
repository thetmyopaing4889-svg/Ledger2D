package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate

/** No saved state or implicit session. Cancel, restart and Back discard unsubmitted text. */
@Composable
internal fun CherryCustomerEntry(
    attempt: CherryProfileAttempt,
    busy: Boolean,
    error: String,
    onClose: () -> Unit,
    onPreview: (LocalDate, DrawSession, String) -> Unit,
) {
    var date by remember(attempt) { mutableStateOf("") }
    var session by remember(attempt) { mutableStateOf<DrawSession?>(null) }
    var raw by remember(attempt) { mutableStateOf("") }
    val parsed = remember(date) {
        val ascii = date.trim().map { if (it in '၀'..'၉') '0' + (it - '၀') else it }.joinToString("")
        runCatching { LocalDate.parse(ascii) }.getOrNull()?.takeIf { it.year in 1..9999 }
    }
    val selected = session
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("စာရင်းဆက်သွင်းရန်") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ဒိုင် ${attempt.review.parentName} · ထိုးသား ${attempt.review.name} (#${attempt.savedId})")
                OutlinedTextField(date, { date = it }, enabled = !busy, singleLine = true,
                    label = { Text("ရက်စွဲ (YYYY-MM-DD)") }, isError = date.isNotBlank() && parsed == null)
                TextButton({ date = CherryConversation.captureCalendarDay() }, enabled = !busy) { Text("ဒီနေ့") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected == DrawSession.MORNING, { session = DrawSession.MORNING },
                        label = { Text("မနက်ပွဲ") }, enabled = !busy)
                    FilterChip(selected == DrawSession.EVENING, { session = DrawSession.EVENING },
                        label = { Text("ညနေပွဲ") }, enabled = !busy)
                }
                OutlinedTextField(raw, { raw = it }, enabled = !busy, minLines = 2, maxLines = 5,
                    label = { Text("စာရင်းစာသား") })
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({
                if (parsed != null && selected != null) onPreview(parsed, selected, raw)
            }, enabled = !busy && parsed != null && selected != null && raw.isNotBlank()) {
                Text(if (busy) "စစ်နေပါတယ်…" else "အကြိုစစ်မည်")
            }
        },
        dismissButton = { TextButton(onClose, enabled = !busy) { Text("ပိတ်မည်") } },
    )
}
