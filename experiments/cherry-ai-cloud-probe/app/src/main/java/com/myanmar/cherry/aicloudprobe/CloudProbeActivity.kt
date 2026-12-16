package com.myanmar.cherry.aicloudprobe

import com.myanmar.cherry.knowledgeprobe.LocalKnowledgeLibrary
import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import java.net.HttpURLConnection
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Isolated cloud transport probe. Synthetic and pinned Knowledge only; no ledger or production integration. */
class CloudProbeActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)
    private val canceled = AtomicBoolean(false)
    private val api = GatewayApi()
    // Immutable verified Knowledge; accessed only on the single worker thread.
    private var contextLibrary: LocalKnowledgeLibrary? = null
    private lateinit var credentialStore: EncryptedCredentialStore
    private lateinit var endpoint: EditText
    private lateinit var pairing: EditText
    private lateinit var prompt: EditText
    private lateinit var allowGroq: CheckBox
    private lateinit var quality: Spinner
    private lateinit var knowledgeConsent: CheckBox
    private lateinit var knowledgeButton: Button
    private lateinit var evidence: TextView
    private val knowledgePrefs by lazy { getSharedPreferences("knowledge-consent-v2", MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var receipt: TextView
    private lateinit var output: TextView
    private lateinit var pairButton: Button
    private lateinit var sendButton: Button
    private lateinit var cancelButton: Button
    private lateinit var clearButton: Button
    private lateinit var syntheticTaskButton: Button
    private lateinit var collaborationButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        credentialStore = EncryptedCredentialStore(this)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 32)
        }
        fun label(value: String) {
            column.addView(TextView(this).apply {
                text = value
                textSize = 14f
                setPadding(0, 12, 0, 6)
            })
        }
        fun edit(hintText: String, lines: Int = 1): EditText =
            EditText(this).apply {
                hint = hintText
                minLines = lines
                maxLines = lines
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                column.addView(this)
            }
        fun button(text: String, action: () -> Unit): Button =
            Button(this).apply {
                this.text = text
                setOnClickListener { action() }
                column.addView(this)
            }

        label("Cherry AI • Cloud Probe C2")
        label("Isolated technical test: synthetic prompts or questions about Build 2205 Knowledge. Do not enter ledger, customer or private data.")
        endpoint = edit("HTTPS Cloud Gateway origin, e.g. https://your-worker.example")
        pairing = edit("One-time device pairing code").apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSaveEnabled = false
            importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO
        }
        pairButton = button("Pair this device securely") { enrollDevice() }
        allowGroq = CheckBox(this).apply {
            text = "Allow Groq to receive this synthetic prompt for direct task work or fallback"
            isChecked = false
            column.addView(this)
        }
        label("Development mode (Auto uses server-managed quality)")
        quality = Spinner(this).apply {
            adapter = ArrayAdapter(this@CloudProbeActivity, android.R.layout.simple_spinner_dropdown_item,
                QualityProfile.entries.map { it.label })
            setSelection(QualityProfile.STANDARD.ordinal)
            column.addView(this)
        }
        label("Deep uses Cloudflare only within the current Groq minute budget. Fallback may be unavailable; no silent shortening. Select Short for the fixed fallback diagnostic. Auto v2 requires a separately enabled gateway; current v1 diagnostics remain available.")
        prompt = edit("Synthetic test or app Knowledge question", 3).apply {
            setText("မင်္ဂလာပါ ချယ်ရီ။ စမ်းသပ်မေးခွန်းကို မြန်မာလို အတိုချုံးဖြေပါ။")
        }
        syntheticTaskButton = button("Fill synthetic Groq task (does not send)") {
            quality.setSelection(QualityProfile.AUTO.ordinal)
            prompt.setText("ဒီစာရင်းကို စစ်ပေးပါ။ Synthetic records: A=120, B=80, reported total=210. Calculate actual total and identify the difference. Give a brief result.")
            // Consent is never granted by the fixture helper.
        }
        sendButton = button("Send synthetic test • stream answer") { sendPrompt() }
        knowledgeConsent = CheckBox(this).apply {
            text = "Allow relevant Build 2205 Knowledge and my question to Gemma or Groq (saved; revoke here)"
            isChecked = knowledgePrefs.getBoolean("allowed", false)
            setOnCheckedChangeListener { _, checked ->
                knowledgePrefs.edit().putBoolean("allowed", checked).apply()
                if (::knowledgeButton.isInitialized) setBusy(false)
            }
            column.addView(this)
        }
        knowledgeButton = button("Ask Cherry • app Knowledge (Auto)") { sendPrompt(contextual = true) }
        evidence = TextView(this).apply {
            textSize = 13f
            setTextIsSelectable(true)
            column.addView(this)
        }
        collaborationButton = button("Test v25 • Groq + Gemma (synthetic only)") { testCollaboration() }
        cancelButton = button("Cancel request") { cancelRequest() }.apply { isEnabled = false }
        clearButton = button("Clear paired device") { clearDevice() }
        status = TextView(this).apply { text = "Not connected."; textSize = 14f; setPadding(0, 16, 0, 8); column.addView(this) }
        label("Last request receipt")
        receipt = TextView(this).apply {
            text = "No request receipt yet."
            textSize = 13f
            setTextIsSelectable(true)
            setPadding(0, 8, 0, 16)
            column.addView(this)
        }
        output = TextView(this).apply { textSize = 16f; setTextIsSelectable(true); column.addView(this) }
        try {
            credentialStore.load()?.let {
                endpoint.setText(it.origin)
                status.text = "Device paired. Ready for a diagnostic."
            }
        } catch (_: Exception) {
            status.text = "Stored pairing cannot be read. Clear and pair again."
        }
        setBusy(false)
        setContentView(ScrollView(this).apply { addView(column) })
    }

    private fun hasPairedDevice(): Boolean = try { credentialStore.load() != null } catch (_: Exception) { false }

    private fun setBusy(busy: Boolean) {
        val stored = credentialStore.hasStored()
        pairButton.isEnabled = !busy && !stored
        sendButton.isEnabled = !busy && hasPairedDevice()
        collaborationButton.isEnabled = !busy && hasPairedDevice()
        knowledgeButton.isEnabled = !busy && hasPairedDevice() && knowledgeConsent.isChecked
        knowledgeConsent.isEnabled = !busy && hasPairedDevice()
        clearButton.isEnabled = !busy
        endpoint.isEnabled = !busy && !stored
        pairing.isEnabled = !busy && !stored
        prompt.isEnabled = !busy
        allowGroq.isEnabled = !busy
        quality.isEnabled = !busy
        syntheticTaskButton.isEnabled = !busy
        cancelButton.isEnabled = busy
    }

    private fun enrollDevice() {
        if (credentialStore.hasStored()) return
        val code = pairing.text.toString().trim()
        val base = try { EndpointPolicy.normalize(endpoint.text.toString()) } catch (e: Exception) {
            status.text = e.message ?: "Invalid HTTPS gateway address."
            return
        }
        if (!code.matches(Regex("^[0-9a-f]{64}$"))) {
            status.text = "Paste the one-time pairing code from the owner."
            return
        }
        canceled.set(false)
        setBusy(true)
        status.text = "Pairing securely..."
        worker.execute {
            try {
                val credentials = api.enroll(base, code) {
                    activeConnection.set(it)
                    if (canceled.get() && it != null) {
                        it.disconnect()
                        throw java.io.IOException("canceled")
                    }
                }
                credentialStore.save(PairedDevice(base, credentials))
                runOnUiThread {
                    pairing.text.clear()
                    endpoint.setText(base)
                    status.text = "Device paired. Credential encrypted with Android Keystore."
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = safeError(e) }
            } finally {
                activeConnection.set(null)
                runOnUiThread { setBusy(false) }
            }
        }
    }

    private fun sendPrompt(contextual: Boolean = false) {
        val base = endpoint.text.toString()
        val text = prompt.text.toString()
        val paired = try { credentialStore.load() } catch (e: Exception) {
            status.text = safeError(e); return
        }
        if (paired == null) {
            status.text = "Pair this device first."
            return
        }
        try { paired.requireOrigin(base) } catch (e: Exception) {
            status.text = e.message ?: "Invalid HTTPS gateway address."
            return
        }
        if (contextual && !knowledgeConsent.isChecked) {
            status.text = "Enable saved Knowledge consent first."
            return
        }
        if (contextual && (text.isBlank() || text.length > 320 || text.toByteArray(Charsets.UTF_8).size > 1200 || '\u0000' in text)) {
            status.text = "Ask an app question up to 320 characters / 1,200 UTF-8 bytes."
            return
        }
        if (!contextual && (text.isBlank() || text.toByteArray(Charsets.UTF_8).size > 4000)) {
            status.text = "Use a synthetic prompt up to 4,000 UTF-8 bytes."
            return
        }
        val groqConsent = allowGroq.isChecked
        val selectedQuality = QualityProfile.entries[quality.selectedItemPosition]
        canceled.set(false)
        output.text = ""
        evidence.text = ""
        receipt.text = "Preparing request receipt..."
        setBusy(true)
        status.text = if (contextual) "Finding relevant Knowledge locally..." else "Connecting to Cloudflare..."
        worker.execute {
            var requestReceipt = ProbeReceipt()
            try {
                val connect: (HttpURLConnection?) -> Unit = {
                        activeConnection.set(it)
                        if (canceled.get() && it != null) {
                        it.disconnect()
                        throw java.io.IOException("canceled")
                    }
                }
                val receive: (ChatEvent) -> Unit = { event ->
                        requestReceipt = when (event) {
                            is ChatEvent.RequestCreated -> requestReceipt.accept(
                                ProbeReceiptEvent.RequestCreated(event.requestId, event.taskId)
                            )
                            is ChatEvent.ProviderSelected -> requestReceipt.accept(
                                ProbeReceiptEvent.ProviderSelected(event.provider, event.model, event.requestId, event.taskId)
                            )
                            is ChatEvent.Usage -> requestReceipt.accept(
                                ProbeReceiptEvent.Usage(event.status, event.inputTokens, event.outputTokens)
                            )
                            is ChatEvent.Finished -> requestReceipt.accept(
                                ProbeReceiptEvent.Finished(event.status, event.reason)
                            )
                            is ChatEvent.Failed -> requestReceipt.accept(
                                ProbeReceiptEvent.Failed(event.code, event.partial)
                            )
                            ChatEvent.Canceled -> requestReceipt.accept(ProbeReceiptEvent.Canceled)
                            is ChatEvent.Text -> requestReceipt.accept(ProbeReceiptEvent.TextReceived)
                        }
                        val snapshot = requestReceipt.render()
                        when (event) {
                            is ChatEvent.RequestCreated -> runOnUiThread { status.text = "Request created; connecting..." }
                            is ChatEvent.ProviderSelected -> runOnUiThread { status.text = "Gateway route: ${event.provider} / ${event.model}" }
                            is ChatEvent.Text -> {
                                if (contextual && requestReceipt.identityMatch != true) throw java.io.IOException("unverified_route")
                                runOnUiThread { output.append(event.value) }
                            }
                            is ChatEvent.Usage -> Unit
                            is ChatEvent.Finished -> {
                                val trusted = requestReceipt.identityMatch == true
                                runOnUiThread {
                                    if (contextual && trusted && event.status == "complete") {
                                        val raw = output.text.toString()
                                        val plain = KnowledgeText.display(raw)
                                        if (plain != raw) output.text = plain
                                    }
                                    status.text = if (contextual && !trusted) "Completion not verified; see receipt."
                                        else if (event.status == "complete") "Completed." else "Incomplete: ${event.reason}"
                                }
                            }
                            is ChatEvent.Failed -> runOnUiThread {
                                status.text = if (event.code == "groq_budget_too_large")
                                    if (contextual) "Free quota cannot fit this Knowledge request. Narrow the question or try later; no automatic retry."
                                    else "Groq cannot fit the requested quality in its minute budget. Choose a smaller profile explicitly or retry with Cloudflare."
                                else "AI request failed: ${event.code} (partial=${event.partial})"
                            }
                            ChatEvent.Canceled -> runOnUiThread { status.text = "Gateway reported cancellation." }
                        }
                        runOnUiThread { receipt.text = snapshot }
                }
                if (contextual) {
                    val request = try {
                        ContextualProbe.prepare(text, knowledgePrefs.getBoolean("allowed", false),
                            canceled::get) {
                            contextLibrary ?: LocalKnowledgeLibrary.openContextOnly(assets, LocalKnowledgeLibrary.BASE_BUILD,
                                LocalKnowledgeLibrary.PRODUCT, LocalKnowledgeLibrary.KNOWLEDGE).also { contextLibrary = it }
                        }
                    } catch (_: Exception) {
                        runOnUiThread {
                            status.text = if (canceled.get()) "Canceled before sending." else "Local Knowledge verification failed."
                            receipt.text = "No request sent."
                        }
                        return@execute
                    }
                    if (request == null || canceled.get()) {
                        runOnUiThread {
                            status.text = if (canceled.get()) "Canceled before sending." else "No relevant Knowledge found locally."
                            receipt.text = "No request sent."
                        }
                        return@execute
                    }
                    val references = request.evidenceReferences().joinToString("\n") {
                        "${it["path"]}:${it["startLine"]}–${it["endLine"]} (${it["review"]})"
                    }
                    runOnUiThread { evidence.text = "Selected Knowledge evidence (Build 2205):\n$references" }
                    api.streamContextualChat(base, paired, request, connect, receive)
                } else {
                    api.streamSyntheticChat(base, paired, text, groqConsent, selectedQuality, connect, receive)
                }
            } catch (e: Exception) {
                requestReceipt = if (e is GatewayApiException) {
                    requestReceipt.markRejected(e.code)
                } else {
                    requestReceipt.markUnknown(
                        if (canceled.get()) "Local cancellation requested; remote completion was not verified."
                        else "Transport or client failure; remote completion was not verified."
                    )
                }
                val snapshot = requestReceipt.render()
                runOnUiThread {
                    status.text = if (canceled.get()) "Canceled locally; remote completion unknown." else safeError(e)
                    receipt.text = snapshot
                }
            } finally {
                activeConnection.set(null)
                runOnUiThread { setBusy(false) }
            }
        }
    }

    private fun testCollaboration() {
        val paired = try { credentialStore.load() } catch (e: Exception) {
            status.text = safeError(e); return
        } ?: run { status.text = "Pair this device first."; return }
        val base = try { paired.requireOrigin(endpoint.text.toString()) } catch (e: Exception) {
            status.text = safeError(e); return
        }
        if (!allowGroq.isChecked) {
            status.text = "Check Allow Groq first to consent to this synthetic collaboration test."
            return
        }
        canceled.set(false)
        output.text = ""
        evidence.text = ""
        receipt.text = "Preparing structured test receipt..."
        setBusy(true)
        status.text = "Testing v25 collaboration with fixed synthetic facts..."
        worker.execute {
            try {
                val result = api.testStructuredCollaboration(base, paired) {
                    activeConnection.set(it)
                    if (canceled.get() && it != null) {
                        it.disconnect()
                        throw java.io.IOException("canceled")
                    }
                }
                runOnUiThread {
                    receipt.text = result
                    status.text = "Structured response received. See the verified receipt."
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = if (canceled.get()) "Canceled locally; remote completion unknown." else safeError(e)
                    receipt.text = "Structured receipt not verified. Do not automatically retry."
                }
            } finally {
                activeConnection.set(null)
                runOnUiThread { setBusy(false) }
            }
        }
    }

    private fun cancelRequest() {
        canceled.set(true)
        status.text = "Cancel requested..."
        activeConnection.getAndSet(null)?.disconnect()
    }

    private fun clearDevice() {
        try {
            credentialStore.clear()
            knowledgeConsent.isChecked = false
            knowledgePrefs.edit().remove("allowed").apply()
            status.text = "Local credential cleared. Owner must revoke the old device on the gateway."
            setBusy(false)
        } catch (e: Exception) {
            status.text = safeError(e)
        }
    }

    private fun safeError(error: Exception): String = when (error) {
        is GatewayApiException -> when (error.code) {
            "disabled" -> "Selected gateway mode is not enabled. Auto/Knowledge requires the approved Dev rollout."
            "groq_budget_too_large", "budget_insufficient", "quota_exhausted" -> "Free capacity is insufficient for this request. Narrow the scope or try later; no automatic retry."
            "analytics_unavailable" -> "Cloudflare quota cannot be verified. No automatic retry."
            else -> "Gateway rejected request: HTTP ${error.httpStatus} / ${error.code}"
        }
        else -> "Network or security error. Completion may be unknown; do not automatically retry. Check connection and pairing."
    }

    override fun onDestroy() {
        canceled.set(true)
        activeConnection.getAndSet(null)?.disconnect()
        worker.shutdownNow()
        super.onDestroy()
    }
}
