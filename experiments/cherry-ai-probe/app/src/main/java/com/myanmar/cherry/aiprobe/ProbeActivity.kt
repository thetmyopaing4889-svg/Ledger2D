package com.myanmar.cherry.aiprobe

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig

/** Gate A only. This screen deliberately does not initialize a model. */
class ProbeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = "Cherry AI — Gate A\nCompile/package probe only.\nNo model loaded. No device inference test yet."
            textSize = 20f
            setPadding(32, 48, 32, 32)
        })
    }
}

/** Compile-time API check against the pinned published AAR.
 * Not called from Activity or any startup path. Device execution is a later gate.
 */
internal object RuntimeApiContract {
    fun oneTurn(path: String, prompt: String, gpu: Boolean): String {
        val config = EngineConfig(
            modelPath = path,
            backend = if (gpu) Backend.GPU() else Backend.CPU(),
        )
        val engine = Engine(config)
        engine.initialize()
        try {
            engine.createConversation().use { conversation ->
                return conversation.sendMessage(prompt).toString()
            }
        } finally {
            engine.close()
        }
    }
}
