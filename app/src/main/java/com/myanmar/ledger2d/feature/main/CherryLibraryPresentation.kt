package com.myanmar.ledger2d.feature.main

import kotlin.math.sqrt

/** Reader projections preserve the canonical source ID but isolate table columns. */
internal object CherryLibraryPresentation {
    private val columns = mapOf(
        "+7 အသေ" to "tail",
        "+4 ပတ်သီး" to "fruit",
        "တည်ဘော/ထိပ်စီး" to "head",
        "ပျောက်ပြီးပြန်လာ" to "return",
        "လိုက်ရမည့်အတွဲ" to "follow",
    )
    fun key(bookId: String, entry: TwoDReaderBookEntry): String {
        if (entry.id == "cherry-008") {
            val column = columns[entry.table?.headings?.getOrNull(1)]
            if (column != null) return "cherry-008#$column"
        }
        return CherryLibrarySuccessBridge.entryScoreKey(bookId, entry.id)
    }

    internal fun digitColumn(componentId: String): String? = when {
        componentId == "cut-tail-plus7" -> "tail"
        componentId.startsWith("s2-p-") -> "fruit"
        componentId.startsWith("s2-h-") -> "head"
        componentId.startsWith("s2-return-") -> "return"
        componentId.startsWith("s2-f-") ||
            componentId == "s2-tail6-49" || componentId == "s2-8head" -> "follow"
        else -> null
    }

    fun projected(raw: Map<String, List<CherryLibrarySourceEvidence.Component>>):
        Map<String, List<CherryLibrarySourceEvidence.Component>> {
        val components = raw["cherry-008"].orEmpty()
        val split = components.mapNotNull { component ->
            digitColumn(component.id)?.let { "cherry-008#$it" to component }
        }.groupBy({ it.first }, { it.second })
        // Keep the canonical index available for auditing; reader keys are distinct.
        return raw + split
    }

    data class RankedEvidence(
        val kind: CherrySuccessfulShelf.Kind,
        val correct: Int,
        val evaluated: Int,
        val component: String? = null,
    ) {
        val confidence: Double get() = wilson(correct, evaluated)
    }

    // 95% Wilson lower bound; never combine different component denominators.
    fun wilson(correct: Int, evaluated: Int): Double {
        if (evaluated <= 0 || correct !in 0..evaluated) return 0.0
        val n = evaluated.toDouble()
        val p = correct / n
        val z = 1.96
        val z2 = z * z
        return (p + z2 / (2 * n) - z * sqrt((p * (1 - p) + z2 / (4 * n)) / n)) /
            (1 + z2 / n)
    }

    fun rankEvidence(
        offered: CherryLibrarySuccessScore?,
        original: List<CherryLibrarySourceEvidence.Component>,
    ): RankedEvidence? {
        // Prefer verified offered draws, then raw draws, completed born lifetimes,
        // exclusion checks. Weekly coverage is NOT a binary hit rate.
        if (offered != null && offered.correct > 0)
            return RankedEvidence(CherrySuccessfulShelf.Kind.OFFERED, offered.correct, offered.eligible)
        val candidates = original.filter { it.correct > 0 && it.evaluated > 0 }
            .mapNotNull {
                val kind = when (it.metric) {
                    CherryLibrarySourceEvidence.Metric.DRAW -> CherrySuccessfulShelf.Kind.DRAW
                    CherryLibrarySourceEvidence.Metric.BIRTH -> CherrySuccessfulShelf.Kind.BIRTH
                    CherryLibrarySourceEvidence.Metric.CUT -> CherrySuccessfulShelf.Kind.CUT
                    CherryLibrarySourceEvidence.Metric.WEEK -> null
                } ?: return@mapNotNull null
                RankedEvidence(kind, it.correct, it.evaluated, it.id)
            }
        return candidates.sortedWith(rankComparator).firstOrNull()
    }

    private fun group(kind: CherrySuccessfulShelf.Kind): Int = when (kind) {
        CherrySuccessfulShelf.Kind.OFFERED -> 0
        CherrySuccessfulShelf.Kind.DRAW -> 1
        CherrySuccessfulShelf.Kind.BIRTH -> 2
        CherrySuccessfulShelf.Kind.CUT -> 3
        CherrySuccessfulShelf.Kind.WEEK -> 4
    }

    private val rankComparator = compareBy<RankedEvidence> { group(it.kind) }
        .thenByDescending { it.confidence }
        .thenByDescending { it.evaluated }
        .thenBy { it.component.orEmpty() }

    fun ranked(
        entries: List<CherrySuccessfulShelf.Entry>,
        scores: Map<String, CherryLibrarySuccessScore>,
        original: Map<String, List<CherryLibrarySourceEvidence.Component>>,
        archive: Map<String, List<CherryLibraryArchive.Record>> = emptyMap(),
    ): List<CherrySuccessfulShelf.Entry> {
        val evidence = entries.associate { it.key to (rankEvidence(scores[it.key], original[it.key].orEmpty())
            ?: CherryLibraryArchive.sourceRank(archive[it.key].orEmpty())) }
        return entries.sortedWith { a, b ->
            val x = evidence[a.key]
            val y = evidence[b.key]
            when {
                x == null && y == null -> 0 // Stable source order for coverage-only records.
                x == null -> 1
                y == null -> -1
                else -> rankComparator.compare(x, y)
            }
        }
    }
}
