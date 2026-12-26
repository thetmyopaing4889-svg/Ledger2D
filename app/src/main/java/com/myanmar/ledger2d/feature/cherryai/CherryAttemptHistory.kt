package com.myanmar.ledger2d.feature.cherryai

/** Diagnostics only, local to the open screen. Never store prompts or model output. */
internal class CherryAttemptHistory {
    private val receipts = androidx.compose.runtime.mutableStateListOf<String>()
    val size get() = receipts.size
    val latest get() = receipts.firstOrNull().orEmpty()
    fun at(index: Int) = receipts.getOrNull(index).orEmpty()
    fun record(receipt: String) {
        if (receipt.isBlank()) return
        if (receipts.size == 10) receipts.removeAt(9)
        receipts.add(0, receipt)
    }
    fun annotateLatest(section: String, detail: String) {
        if (receipts.isEmpty()) return
        val marker = "\n\nLOCAL $section ACTION"
        receipts[0] = latest.substringBefore(marker) + marker + "\n" + detail
    }
    fun clear() = receipts.clear()
}

// Cloudflare Workers AI pricing, Gemma 4 26B A4B only, 2026-12-26.
// Sum only observed token samples. This never authorizes a call or predicts a balance.
internal fun estimateGemmaNeurons(samples: List<CherryTokens>): Double? =
    samples.takeIf { it.isNotEmpty() }?.sumOf { (it.input * 9091.0 + it.output * 27273.0) / 1_000_000 }
