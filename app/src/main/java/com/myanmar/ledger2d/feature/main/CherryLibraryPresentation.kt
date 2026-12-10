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
        return raw + split
    }

    /** Draw/cut scores follow Better Data's selected 10/20-draw window.
     * Birth lifetimes and weekly coverage retain their complete historical evidence. */
    fun mergeForPresentation(
        period: Map<String,List<CherryLibrarySourceEvidence.Component>>,
        all: Map<String,List<CherryLibrarySourceEvidence.Component>>,
    ): Map<String,List<CherryLibrarySourceEvidence.Component>> {
        val keys = period.keys + all.keys
        return keys.associateWith { key ->
            (period[key].orEmpty().filter {
                it.metric == CherryLibrarySourceEvidence.Metric.DRAW ||
                    it.metric == CherryLibrarySourceEvidence.Metric.CUT
            } + all[key].orEmpty().filter {
                it.metric == CherryLibrarySourceEvidence.Metric.BIRTH ||
                    it.metric == CherryLibrarySourceEvidence.Metric.WEEK
            }).distinctBy { it.metric to it.id }
                .sortedWith(compareBy<CherryLibrarySourceEvidence.Component>{it.metric.ordinal}.thenBy{it.id})
        }
    }

    // No common accuracy scale exists between these different observation units.
    // A single list has stable metric sections, with Wilson ranking within each.
    enum class ComparisonGroup {
        OFFERED_PAIR, RAW_PAIR, MATH_LONE, MATH_WAM, MATH_BREAK,
        OFFERED_LIFETIME, RAW_LIFETIME, EXCLUSION,
    }

    private fun defaultGroup(kind: CherrySuccessfulShelf.Kind): ComparisonGroup = when(kind) {
        CherrySuccessfulShelf.Kind.OFFERED -> ComparisonGroup.OFFERED_PAIR
        CherrySuccessfulShelf.Kind.DRAW -> ComparisonGroup.RAW_PAIR
        CherrySuccessfulShelf.Kind.BIRTH -> ComparisonGroup.RAW_LIFETIME
        CherrySuccessfulShelf.Kind.CUT -> ComparisonGroup.EXCLUSION
        CherrySuccessfulShelf.Kind.WEEK -> error("Weekly coverage has no binary rank")
    }

    data class RankedEvidence(
        val kind: CherrySuccessfulShelf.Kind,
        val correct: Int,
        val evaluated: Int,
        val component: String? = null,
        val group: ComparisonGroup = defaultGroup(kind),
    ) {
        val confidence: Double get() = wilson(correct, evaluated)
        val percent: Double get() = if (evaluated <= 0) 0.0 else correct.toDouble() / evaluated
    }

    fun wilson(correct: Int, evaluated: Int): Double {
        if (evaluated <= 0 || correct !in 0..evaluated) return 0.0
        val n = evaluated.toDouble()
        val p = correct / n
        val z = 1.96
        val z2 = z * z
        return (p + z2 / (2 * n) - z * sqrt((p * (1 - p) + z2 / (4 * n)) / n)) /
            (1 + z2 / n)
    }

    private fun metricKind(metric: CherryLibrarySourceEvidence.Metric): CherrySuccessfulShelf.Kind? =
        when (metric) {
            CherryLibrarySourceEvidence.Metric.DRAW -> CherrySuccessfulShelf.Kind.DRAW
            CherryLibrarySourceEvidence.Metric.BIRTH -> CherrySuccessfulShelf.Kind.BIRTH
            CherryLibrarySourceEvidence.Metric.CUT -> CherrySuccessfulShelf.Kind.CUT
            CherryLibrarySourceEvidence.Metric.WEEK -> null
        }

    /** Map archived records to the same units used by the live reader. */
    fun archiveKind(record: CherryLibraryArchive.Record): CherrySuccessfulShelf.Kind? {
        if (!record.current) return null
        return when (record.mode) {
            CherryLibraryArchive.Mode.OFFERED_DRAW -> when (record.tab) {
                "CURRENT", "BORN" -> CherrySuccessfulShelf.Kind.OFFERED
                "MATH" -> CherrySuccessfulShelf.Kind.DRAW
                else -> null
            }
            CherryLibraryArchive.Mode.RAW_DRAW ->
                if (record.tab == "CURRENT" || record.tab == "BORN") CherrySuccessfulShelf.Kind.DRAW else null
            CherryLibraryArchive.Mode.CUT_DRAW -> CherrySuccessfulShelf.Kind.CUT
            CherryLibraryArchive.Mode.OFFERED_BIRTH,
            CherryLibraryArchive.Mode.RAW_BIRTH -> CherrySuccessfulShelf.Kind.BIRTH
            CherryLibraryArchive.Mode.OFFERED_WEEK,
            CherryLibraryArchive.Mode.RAW_WEEK -> null
        }
    }

    private fun archiveGroup(record: CherryLibraryArchive.Record): ComparisonGroup? = when(record.mode) {
        CherryLibraryArchive.Mode.OFFERED_DRAW -> if (record.tab == "MATH") {
            when(record.criterion) {
                "LONE" -> ComparisonGroup.MATH_LONE
                "WAM" -> ComparisonGroup.MATH_WAM
                "BREAK" -> ComparisonGroup.MATH_BREAK
                else -> null
            }
        } else if (record.criterion == "PAIR") ComparisonGroup.OFFERED_PAIR else null
        CherryLibraryArchive.Mode.RAW_DRAW ->
            if (record.criterion == "PAIR") ComparisonGroup.RAW_PAIR else null
        CherryLibraryArchive.Mode.OFFERED_BIRTH -> ComparisonGroup.OFFERED_LIFETIME
        CherryLibraryArchive.Mode.RAW_BIRTH -> ComparisonGroup.RAW_LIFETIME
        CherryLibraryArchive.Mode.CUT_DRAW -> ComparisonGroup.EXCLUSION
        else -> null
    }

    fun archiveMark(record: CherryLibraryArchive.Record): String =
        listOf("archive",record.mode.name,record.tab,record.criterion,record.version,record.id)
            .joinToString(":")

    fun matchingArchive(mark: RankedEvidence, records: List<CherryLibraryArchive.Record>):
        CherryLibraryArchive.Record? = records.singleOrNull { archiveMark(it) == mark.component }

    fun matchingComponent(mark: RankedEvidence, records: List<CherryLibrarySourceEvidence.Component>):
        CherryLibrarySourceEvidence.Component? = records.singleOrNull {
            it.id == mark.component && metricKind(it.metric) == mark.kind
        }

    private fun candidates(
        offered: CherryLibrarySuccessScore?,
        original: List<CherryLibrarySourceEvidence.Component>,
        archive: List<CherryLibraryArchive.Record>,
        hitsOnly: Boolean,
    ): List<RankedEvidence> {
        val result = mutableListOf<RankedEvidence>()
        if (offered != null && offered.eligible > 0 && (!hitsOnly || offered.correct > 0)) {
            result += RankedEvidence(CherrySuccessfulShelf.Kind.OFFERED,
                offered.correct, offered.eligible)
        }
        original.filter { it.evaluated > 0 && (!hitsOnly || it.correct > 0) }
            .forEach { component ->
                val kind = metricKind(component.metric) ?: return@forEach
                result += RankedEvidence(kind, component.correct, component.evaluated, component.id)
            }
        archive.filter { it.evaluated > 0 && (!hitsOnly || it.correct > 0) }
            .forEach { record ->
                val kind = archiveKind(record) ?: return@forEach
                val group = archiveGroup(record) ?: return@forEach
                result += RankedEvidence(kind, record.correct, record.evaluated, archiveMark(record), group)
            }
        return result
    }

    // Order groups by a declared reading order, not by cross-unit accuracy.
    // At least three evaluations qualify for the leading ranks within a group.
    // Small-sample successes remain visible below qualified peers.
    private val rankComparator = compareBy<RankedEvidence> { it.group.ordinal }
        .thenByDescending { it.evaluated >= 3 }
        .thenByDescending { it.confidence }
        .thenByDescending { it.evaluated }
        .thenByDescending { it.percent }
        .thenBy { it.component.orEmpty() }

    fun compareEvidence(a: RankedEvidence, b: RankedEvidence): Int = rankComparator.compare(a,b)

    /** Display one real denominator; never sum independent components. */
    fun displayEvidence(
        offered: CherryLibrarySuccessScore?,
        original: List<CherryLibrarySourceEvidence.Component>,
        archive: List<CherryLibraryArchive.Record> = emptyList(),
    ): RankedEvidence? {
        val all = candidates(offered, original, archive, hitsOnly=false)
        val hits = all.filter { it.correct > 0 }
        if (hits.isNotEmpty()) return hits.minWithOrNull(rankComparator)
        // If every observed unit missed, show Better Data's offered draw score first.
        if (offered != null && offered.eligible > 0)
            return RankedEvidence(CherrySuccessfulShelf.Kind.OFFERED,offered.correct,offered.eligible)
        return all.minWithOrNull(rankComparator)
    }

    fun rankEvidence(
        offered: CherryLibrarySuccessScore?,
        original: List<CherryLibrarySourceEvidence.Component>,
        archive: List<CherryLibraryArchive.Record> = emptyList(),
    ): RankedEvidence? = candidates(offered,original,archive,hitsOnly=true).minWithOrNull(rankComparator)

    fun bestArchiveEvidence(
        records: List<CherryLibraryArchive.Record>,
        hitsOnly: Boolean = true,
    ): RankedEvidence? = candidates(null,emptyList(),records,hitsOnly).minWithOrNull(rankComparator)

    fun ranked(
        entries: List<CherrySuccessfulShelf.Entry>,
        scores: Map<String, CherryLibrarySuccessScore>,
        original: Map<String, List<CherryLibrarySourceEvidence.Component>>,
        archive: Map<String, List<CherryLibraryArchive.Record>> = emptyMap(),
    ): List<CherrySuccessfulShelf.Entry> {
        val evidence = entries.associate { it.key to rankEvidence(
            scores[it.key],original[it.key].orEmpty(),archive[it.key].orEmpty()) }
        return entries.sortedWith { a, b ->
            val x = evidence[a.key]
            val y = evidence[b.key]
            when {
                x == null && y == null -> 0
                x == null -> 1
                y == null -> -1
                else -> rankComparator.compare(x,y)
            }
        }
    }
}
