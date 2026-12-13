package com.myanmar.cherry.aicloudprobe

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.net.HttpURLConnection
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Isolated cloud transport probe. Synthetic text only; no ledger or production app integration. */
class CloudProbeActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)
    private val canceled = AtomicBoolean(false)
    private val api = GatewayApi()
    private lateinit var credentialStore: EncryptedCredentialStore
    private lateinit var endpoint: EditText
    private lateinit var pairing: EditText
    private lateinit var prompt: EditText
    private lateinit var allowGroq: CheckBox
    private lateinit var status: TextView
    private lateinit var output: TextView
    private lateinit var pairButton: Button
    private lateinit var sendButton: Button
    private lateinit var cancelButton: Button
    private lateinit var clearButton: Button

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

        label("Cherry AI • Cloud Probe B2c")
        label("Isolated technical test only. Use synthetic prompts. Do not enter ledger, customer or private data.")
        endpoint = edit("HTTPS Cloud Gateway origin, e.g. https://your-worker.example")
        pairing = edit("One-time device pairing code")
        pairButton = button("Pair this device securely") { enrollDevice() }
        allowGroq = CheckBox(this).apply {
            text = "Allow Groq secondary fallback for this request"
            isChecked = false
            column.addView(this)
        }
        prompt = edit("Synthetic Burmese test prompt", 3).apply {
            setText("မင်္ဂလာပါ ချယ်ရီ။ စမ်းသပ်မေးခွန်းကို မြန်မာလို အတိုချုံးဖြေပါ။")
        }
        sendButton = button("Send synthetic test • stream answer") { sendPrompt() }
        cancelButton = button("Cancel request") { cancelRequest() }.apply { isEnabled = false }
        clearButton = button("Clear paired device") { clearDevice() }
        status = TextView(this).apply { text = "Not connected."; textSize = 14f; setPadding(0, 16, 0, 8); column.addView(this) }
        output = TextView(this).apply { textSize = 16f; setTextIsSelectable(true); column.addView(this) }
        sendButton.isEnabled = hasPairedDevice()
        setContentView(ScrollView(this).apply { addView(column) })
    }

    private fun hasPairedDevice(): Boolean = try { credentialStore.load() != null } catch (_: Exception) { false }

    private fun setBusy(busy: Boolean) {
        pairButton.isEnabled = !busy
        sendButton.isEnabled = !busy && hasPairedDevice()
        clearButton.isEnabled = !busy
        endpoint.isEnabled = !busy
        pairing.isEnabled = !busy
        prompt.isEnabled = !busy
        allowGroq.isEnabled = !busy
        cancelButton.isEnabled = busy
    }

    private fun enrollDevice() {
        val base = endpoint.text.toString()
        val code = pairing.text.toString().trim()
        try { EndpointPolicy.normalize(base) } catch (e: Exception) {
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
                    if (canceled.get()) it?.disconnect()
                }
                credentialStore.save(credentials)
                runOnUiThread {
                    pairing.text.clear()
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

    private fun sendPrompt() {
        val base = endpoint.text.toString()
        val text = prompt.text.toString()
        val credentials = try { credentialStore.load() } catch (e: Exception) {
            status.text = safeError(e); return
        }
        if (credentials == null) {
            status.text = "Pair this device first."
            return
        }
        try { EndpointPolicy.normalize(base) } catch (e: Exception) {
            status.text = e.message ?: "Invalid HTTPS gateway address."
            return
        }
        if (text.isBlank() || text.toByteArray(Charsets.UTF_8).size > 4000) {
            status.text = "Use a synthetic prompt up to 4,000 UTF-8 bytes."
            return
        }
        val groqConsent = allowGroq.isChecked
        canceled.set(false)
        output.text = ""
        setBusy(true)
        status.text = "Connecting to Cloudflare..."
        worker.execute {
            try {
                api.streamSyntheticChat(
                    base, credentials, text, groqConsent,
                    onConnection = {
                        activeConnection.set(it)
                        if (canceled.get()) it?.disconnect()
                    },
                    onEvent = { event ->
                        when (event) {
                            is ChatEvent.Started -> runOnUiThread { status.text = "Connected: ${event.provider}" }
                            is ChatEvent.Text -> runOnUiThread { output.append(event.value) }
                            is ChatEvent.Usage -> runOnUiThread {
                                status.text = if (event.status == "actual") {
                                    "Usage: ${event.inputTokens} input / ${event.outputTokens} output tokens"
                                } else "Response received; provider usage unavailable."
                            }
                            is ChatEvent.Finished -> runOnUiThread {
                                status.text = if (event.status == "complete") "Completed." else "Incomplete: ${event.reason}"
                            }
                            is ChatEvent.Failed -> runOnUiThread {
                                status.text = "AI request failed: ${event.code} (partial=${event.partial})"
                            }
                            ChatEvent.Canceled -> runOnUiThread { status.text = "Request canceled by gateway." }
                        }
                    }
                )
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = if (canceled.get()) "Request canceled." else safeError(e)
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
            status.text = "Paired device credential cleared."
            sendButton.isEnabled = false
        } catch (e: Exception) {
            status.text = safeError(e)
        }
    }

    private fun safeError(error: Exception): String = when (error) {
        is GatewayApiException -> "Gateway rejected request: HTTP ${error.httpStatus} / ${error.code}"
        else -> error.message?.take(120) ?: "Network or security error."
    }

    override fun onDestroy() {
        canceled.set(true)
        activeConnection.getAndSet(null)?.disconnect()
        worker.shutdownNow()
        super.onDestroy()
    }
}
