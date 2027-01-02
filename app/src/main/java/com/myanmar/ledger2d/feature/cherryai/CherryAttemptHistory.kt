package com.myanmar.ledger2d.feature.cherryai

/** Diagnostics only, local to the open screen. Never store prompts or model output. */
internal class CherryAttemptHistory {
    private data class Receipt(val key: Long, val body: String, val local: String = "")
    private var sequence = 0L
    private val receipts = androidx.compose.runtime.mutableStateListOf<Receipt>()
    val size get() = receipts.size
    val latest get() = at(0)
    fun at(index: Int) = receipts.getOrNull(index)?.let { it.body + it.local }.orEmpty()
    fun record(receipt: String): Long {
        if (receipt.isBlank()) return -1L
        if (receipts.size == 10) receipts.removeAt(9)
        receipts.add(0, Receipt(++sequence, receipt))
        return sequence
    }
    fun localComparison(key: Long, detail: String) {
        val index = receipts.indexOfFirst { it.key == key }
        if (index < 0) return
        receipts[index] = receipts[index].copy(local = "\n\nLOCAL V9 · comparison only / no execution\n" + detail)
    }
    fun annotateLatest(section: String, detail: String) {
        if (receipts.isEmpty()) return
        val marker = "\n\nLOCAL $section ACTION"
        receipts[0] = receipts[0].copy(body = receipts[0].body.substringBefore(marker) + marker + "\n" + detail)
    }
    fun clear() = receipts.clear()
}

// Cloudflare Workers AI pricing, Gemma 4 26B A4B only, 2026-12-26.
// Sum only observed token samples. This never authorizes a call or predicts a balance.
internal fun estimateGemmaNeurons(samples: List<CherryTokens>): Double? =
    samples.takeIf { it.isNotEmpty() }?.sumOf { (it.input * 9091.0 + it.output * 27273.0) / 1_000_000 }
