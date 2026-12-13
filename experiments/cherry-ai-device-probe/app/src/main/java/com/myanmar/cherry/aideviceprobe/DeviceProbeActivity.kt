package com.myanmar.cherry.aideviceprobe

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.widget.*
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.collect
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Isolated B1 only. No ledger, network or production UI. */
class DeviceProbeActivity : Activity() {
    companion object {
        private const val MODEL_BYTES = 3659530240L
        private const val MODEL_HASH = "0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0"
        private const val MODEL_FILE = "gemma-4-E4B-it.litertlm"
        private const val MODEL_URL = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/28299f30ee4d43294517a4ac93abd6163412f07f/gemma-4-E4B-it.litertlm"
        private const val PICK_MODEL = 51
        private const val CHECK_MODEL = 52
    }
    private val work = Executors.newSingleThreadExecutor()
    private val control = Executors.newSingleThreadExecutor()
    private val sampling = Executors.newSingleThreadScheduledExecutor()
    private val stopRequested = AtomicBoolean(false)
    private val conversationLock = Any()
    private var active: Conversation? = null
    private var busy = false
    private var verified = false
    private lateinit var status: TextView
    private lateinit var output: TextView
    private lateinit var diagnostics: TextView
    private lateinit var firstPrompt: EditText
    private lateinit var followPrompt: EditText
    private lateinit var backend: Spinner
    private lateinit var start: Button
    private lateinit var stop: Button
    private lateinit var select: Button
    private lateinit var checkFile: Button
    private lateinit var download: Button
    private lateinit var copy: Button
    private lateinit var delete: Button
    private val model get() = File(noBackupFilesDir, MODEL_FILE)
    private var report = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 48, 24, 48)
        }
        fun label(value: String) = TextView(this).apply { text = value; textSize = 15f; setPadding(0, 10, 0, 8); column.addView(this) }
        fun button(value: String, action: () -> Unit) = Button(this).apply {
            text = value; setOnClickListener { action() }; column.addView(this)
        }
        label("Cherry AI • Gate B1 Verify\nTechnical test only • Gemma 4 E4B-it • LiteRT-LM 0.18.0")
        label("Synthetic prompts only. No ledger access or Internet permission. Model never loads at launch.")
        status = label(if (model.isFile) "Model present; hash will be checked before inference." else "Model not imported (3.66 GB).")
        download = button("Open pinned model download in browser") {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MODEL_URL))) }
            catch (_: Exception) { status.text = "Browser unavailable." }
        }
        select = button("Import downloaded model • verify SHA-256") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            }
            startActivityForResult(intent, PICK_MODEL)
        }
        checkFile = button("Check downloaded file only • no copy") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            }
            startActivityForResult(intent, CHECK_MODEL)
        }
        delete = button("Delete probe model only") {
            if (!busy) android.app.AlertDialog.Builder(this).setMessage("Remove only this test app's private model copy?")
                .setNegativeButton("Cancel", null).setPositiveButton("Delete") { _, _ ->
                    if (model.exists() && !model.delete()) status.text = "Delete failed."
                    else { verified = false; status.text = "Probe model removed." }
                }.show()
        }
        label("Backend • no automatic fallback")
        backend = Spinner(this).apply {
            adapter = ArrayAdapter(this@DeviceProbeActivity, android.R.layout.simple_spinner_dropdown_item, listOf("CPU", "GPU"))
            column.addView(this)
        }
        label("First prompt")
        firstPrompt = EditText(this).apply {
            setText("စမ်းသပ်နာမည်က ချယ်ရီ ဖြစ်ပါတယ်။ မိုးရွာရင် ဘာတွေပြင်ဆင်သင့်လဲ မြန်မာလို အတိုချုံးရှင်းပြပါ။")
            minLines = 2; maxLines = 5; column.addView(this)
        }
        label("Follow-up • same conversation")
        followPrompt = EditText(this).apply {
            setText("ခုနက စမ်းသပ်နာမည် ဘာလဲ။ အကြောင်းအရာကို အချက် ၂ ချက်နဲ့ ပြန်ပြောပါ။")
            minLines = 2; maxLines = 5; column.addView(this)
        }
        start = button("Run offline test • load / stream / unload") { runTest() }
        stop = button("Stop test / import") { requestStop() }.apply { isEnabled = false }
        output = label("")
        diagnostics = label("Diagnostics appear after the run.")
        copy = button("Copy diagnostics (no prompts or replies)") {
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("Cherry B1 metrics", report))
        }.apply { isEnabled = false }
        setContentView(ScrollView(this).apply { addView(column) })
    }

    private fun ui(action: () -> Unit) = runOnUiThread { if (!isDestroyed) action() }

    private fun setBusy(value: Boolean) {
        busy = value
        listOf(start, select, checkFile, download, delete, backend, firstPrompt, followPrompt).forEach { it.isEnabled = !value }
        stop.isEnabled = value
        copy.isEnabled = !value && report.isNotEmpty()
    }

    private fun requestStop() {
        if (!busy) return
        stopRequested.set(true)
        status.text = "Stop requested • waiting for native operation to finish safely."
        cancelNative()
    }

    private fun cancelNative() {
        if (control.isShutdown) return
        try {
            control.execute {
                synchronized(conversationLock) {
                    try { active?.cancelProcess() } catch (_: Exception) { /* worker reports outcome */ }
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {}
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode !in listOf(PICK_MODEL, CHECK_MODEL) || resultCode != RESULT_OK || busy) return
        val uri = data?.data ?: return
        val verifyOnly = requestCode == CHECK_MODEL
        report = ""
        stopRequested.set(false); setBusy(true)
        status.text = if (verifyOnly) "Checking selected file (no copy)..." else "Importing and verifying model..."
        work.execute {
            val temp = File(noBackupFilesDir, "$MODEL_FILE.part")
            try {
                if (temp.exists()) check(temp.delete()) { "Cannot remove interrupted import." }
                if (!verifyOnly) check(StatFs(noBackupFilesDir.path).availableBytes >= MODEL_BYTES) { "Not enough space for private model copy." }
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                var lastUpdate = 0L
                var name = "(unknown)"
                var declaredBytes = -1L
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        if (!c.isNull(0)) name = c.getString(0)
                        if (!c.isNull(1)) declaredBytes = c.getLong(1)
                    }
                }
                val stream = contentResolver.openInputStream(uri) ?: error("Cannot open selected file.")
                stream.use { input ->
                    (if (verifyOnly) null else temp.outputStream().buffered()).use { out ->
                        val buf = ByteArray(1024 * 1024)
                        while (true) {
                            check(!stopRequested.get()) { "Import canceled." }
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            check(total <= MODEL_BYTES + 16L * 1024 * 1024) { "Selected file exceeds expected model size by more than 16 MiB. Verification stopped." }
                            digest.update(buf, 0, n)
                            if (out != null && total <= MODEL_BYTES) out.write(buf, 0, n)
                            if (SystemClock.elapsedRealtime() - lastUpdate > 500) {
                                lastUpdate = SystemClock.elapsedRealtime()
                                val percent = total * 100 / MODEL_BYTES
                                ui { status.text = "Reading + hashing: $percent%" }
                            }
                        }
                    }
                }
                val actualHash = hex(digest.digest())
                val sizeOk = total == MODEL_BYTES
                val hashOk = actualHash == MODEL_HASH
                val details = listOf(
                    "File: $name",
                    "Provider bytes: $declaredBytes",
                    "Expected bytes: $MODEL_BYTES",
                    "Read bytes: $total",
                    "Size match: $sizeOk",
                    "Expected SHA-256: $MODEL_HASH",
                    "Actual SHA-256: $actualHash",
                    "SHA-256 match: $hashOk"
                ).joinToString("\n")
                ui { report = details; diagnostics.text = details }
                check(sizeOk && hashOk) { "Model verification failed. See exact values below. Existing copy retained." }
                check(!stopRequested.get()) { "Import canceled." }
                if (verifyOnly) {
                    ui { status.text = "Downloaded file is VERIFIED. Import this same file to run AI." }
                } else {
                    Files.move(temp.toPath(), model.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                    verified = true
                    ui { status.text = "Exact E4B model verified. Ready to test offline." }
                }
            } catch (e: Exception) {
                ui { status.text = e.message ?: e.javaClass.simpleName }
            } finally {
                temp.delete()
                ui { setBusy(false) }
            }
        }
    }

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }

    private fun verifyModel() {
        check(model.isFile && model.length() == MODEL_BYTES) { "Import the exact pinned E4B file first." }
        if (verified) return
        val digest = MessageDigest.getInstance("SHA-256")
        model.inputStream().buffered().use { input ->
            val buf = ByteArray(1024 * 1024)
            while (true) {
                check(!stopRequested.get()) { "Verification canceled." }
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        check(hex(digest.digest()) == MODEL_HASH) { "Stored model SHA-256 mismatch." }
        verified = true
    }

    private fun memory() = ActivityManager.MemoryInfo().also {
        (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it)
    }
    private fun batteryTenths(): Int = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    private fun thermal(): Int = if (Build.VERSION.SDK_INT >= 29)
        (getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus else -1

    private fun runTest() {
        if (busy) return
        if (!model.isFile) { status.text = "Import verified model first."; return }
        val prompts = listOf(firstPrompt.text.toString().trim(), followPrompt.text.toString().trim()).filter { it.isNotEmpty() }
        if (prompts.isEmpty()) { status.text = "Enter a test prompt."; return }
        val useGpu = backend.selectedItem.toString() == "GPU"
        setBusy(true); stopRequested.set(false); output.text = ""; diagnostics.text = "Measuring..."
        status.text = "Checking model and available memory..."
        work.execute {
            val metrics = mutableListOf<String>()
            metrics += "Cherry B1 • runtime=0.18.0 • backend=" + if (useGpu) "GPU" else "CPU"
            metrics += "device=${Build.MANUFACTURER} ${Build.MODEL}; SDK=${Build.VERSION.SDK_INT}; ABI=${Build.SUPPORTED_ABIS.joinToString()}"
            val initial = memory()
            metrics += "physical_reported_bytes=${initial.totalMem}; available_before_bytes=${initial.availMem}; lowMemory=${initial.lowMemory}; threshold_bytes=${initial.threshold}"
            metrics += "battery_temp_before_tenths_C=${batteryTenths()}; thermal_before=${thermal()}"
            val initialPss = Debug.getPss()
            val peak = AtomicLong(initialPss)
            val minAvailable = AtomicLong(initial.availMem)
            val sampler = sampling.scheduleAtFixedRate({
                try {
                    val pss = Debug.getPss()
                    peak.updateAndGet { old -> maxOf(old, pss) }
                    val m = memory()
                    minAvailable.updateAndGet { old -> minOf(old, m.availMem) }
                    if (m.lowMemory && stopRequested.compareAndSet(false,true)) {
                        ui { status.text = "Android reports low memory; requesting safe stop." }
                        cancelNative()
                    }
                } catch (_: Exception) {}
            }, 0, 1, TimeUnit.SECONDS)
            var outcome = "failed"
            var watchdog: java.util.concurrent.ScheduledFuture<*>? = null
            try {
                verifyModel()
                metrics += "model_sha256_verified=$MODEL_HASH"
                check(!memory().lowMemory) { "Android reports low memory. Model not loaded." }
                check(!stopRequested.get()) { "Canceled before load." }
                ui { status.text = "Loading E4B (${if (useGpu) "GPU" else "CPU"})..." }
                val startLoad = SystemClock.elapsedRealtime()
                Engine(EngineConfig(modelPath = model.absolutePath,
                    backend = if (useGpu) Backend.GPU() else Backend.CPU(),
                    cacheDir = cacheDir.absolutePath)).use { engine ->
                    engine.initialize()
                    metrics += "engine_load_ms=${SystemClock.elapsedRealtime()-startLoad}"
                    check(!stopRequested.get()) { "Canceled after load." }
                    engine.createConversation().use { conversation ->
                        synchronized(conversationLock) { active = conversation }
                        try {
                            for ((index,prompt) in prompts.withIndex()) {
                                check(!stopRequested.get()) { "Canceled." }
                                val began = SystemClock.elapsedRealtime()
                                var first = -1L
                                var chunks = 0
                                val answer = StringBuilder()
                                ui { status.text = "Generating turn ${index+1}..." }
                                watchdog = sampling.schedule({
                                    if (stopRequested.compareAndSet(false,true)) {
                                        ui { status.text = "Turn timeout • requesting native cancellation." }
                                        cancelNative()
                                    }
                                }, 240, TimeUnit.SECONDS)
                                try {
                                    runBlocking {
                                        conversation.sendMessageAsync(prompt).collect { chunk ->
                                            val part = chunk.toString()
                                            if (part.isNotEmpty()) {
                                                if (first < 0) first = SystemClock.elapsedRealtime() - began
                                                chunks++
                                                answer.append(part)
                                                ui { if (!stopRequested.get()) output.append(part) }
                                            }
                                        }
                                    }
                                } finally { watchdog?.cancel(false); watchdog = null }
                                metrics += "turn_${index+1}_first_nonempty_chunk_ms=$first; total_ms=${SystemClock.elapsedRealtime()-began}; chunks=$chunks; output_chars=${answer.length}"
                                check(!stopRequested.get()) { "Canceled." }
                                check(answer.isNotBlank()) { "Empty model response." }
                                ui { output.append("\n\n") }
                            }
                            outcome = "completed (quality needs human review)"
                        } finally {
                            synchronized(conversationLock) { active = null }
                        }
                    }
                }
            } catch (e: Exception) {
                outcome = if (stopRequested.get()) "canceled" else "error:${e.javaClass.simpleName}"
                val message = e.message?.take(300) ?: e.javaClass.simpleName
                ui { output.append("\n\nRuntime status: $message") }
            } finally {
                watchdog?.cancel(false); sampler.cancel(false)
                metrics += "outcome=$outcome"
                metrics += "pss_before_kib=$initialPss; sampled_peak_pss_kib=${peak.get()}; min_available_bytes=${minAvailable.get()}"
                ui { status.text = "Measuring memory after close..." }
                Thread.sleep(1000)
                metrics += "pss_after_close_1s_kib=${Debug.getPss()}; available_after_1s_bytes=${memory().availMem}"
                Thread.sleep(4000)
                metrics += "pss_after_close_5s_kib=${Debug.getPss()}; available_after_5s_bytes=${memory().availMem}"
                metrics += "battery_temp_after_tenths_C=${batteryTenths()}; thermal_after=${thermal()}"
                metrics += "PSS is sampled process memory, not total GPU allocation. Chunks are not tokens. No prompts/replies in this report."
                val finishedReport = metrics.joinToString("\n")
                ui { report = finishedReport; diagnostics.text = report; status.text = outcome; setBusy(false) }
            }
        }
    }

    override fun onStop() {
        if (busy) requestStop()
        super.onStop()
    }
    override fun onDestroy() {
        stopRequested.set(true); cancelNative()
        work.shutdown(); control.shutdown(); sampling.shutdown()
        super.onDestroy()
    }
}
