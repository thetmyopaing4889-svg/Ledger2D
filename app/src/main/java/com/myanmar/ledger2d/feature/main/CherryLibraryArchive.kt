package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawIdentity

/**
 * Lossless read-only index over recorded Better Data evidence.
 * Canonical source linkage is exact-ID only. Unmapped Math/cut/other records
 * and older versions retain independent identities, never synthetic source rules.
 */
internal object CherryLibraryArchive {
    enum class Mode { OFFERED_DRAW, RAW_DRAW, CUT_DRAW, OFFERED_BIRTH, RAW_BIRTH, OFFERED_WEEK, RAW_WEEK }
    data class Event(
        val date: String,
        val status: Boolean?,
        val result: String = "",
        val detail: String = "",
        val coverage: String = "",
        val targetMet: Boolean = false,
    )
    data class Record(
        val owner: String,
        val id: String,
        val name: String,
        val mode: Mode,
        val tab: String,
        val criterion: String,
        val version: String,
        val current: Boolean,
        val events: List<Event>,
    ) {
        val weekly: Boolean get() = mode == Mode.OFFERED_WEEK || mode == Mode.RAW_WEEK
        val correct: Int get() = events.count { it.status == true }
        val evaluated: Int get() = events.count { it.status != null }
        val achieved: Boolean get() = if (weekly) events.any { it.targetMet } else correct > 0
        val confidence: Double get() = CherryLibraryPresentation.wilson(correct, evaluated)
    }

    private data class Group(val id: String, val tab: String, val criterion: String, val version: String)
    private fun baseId(rule: CherrySuccessRule): String =
        if (rule.tab == CherryTab.BORN) rule.id.substringBefore('@') else rule.id
    private fun current(tab: String, version: String): Boolean =
        tab == CherryTab.MATH.name || version == CherrySuccessEngine.CURRENT_RULE_VERSION

    internal fun owner(id: String, tab: String, version: String, allowed: Set<String>): String {
        if (current(tab, version) && tab != CherryTab.MATH.name) {
            val canonical = CherryLibrarySourceEvidence.sourceKey(id)
                ?: CherryLibrarySuccessBridge.libraryRuleId(id)
            val projected = if (canonical == "cherry-008")
                CherryLibraryPresentation.digitColumn(id.substringBefore('@'))?.let { "cherry-008#$it" }
            else canonical
            if (projected != null && projected in allowed) return projected
        }
        return if (current(tab, version)) "engine:$tab:$id" else "legacy:$version:$tab:$id"
    }

    fun build(draws: List<CherrySuccessDraw>, allowed: Set<String>): Map<String,List<Record>> {
        val out = mutableListOf<Record>()
        fun collect(input: List<CherrySuccessDraw>, mode: Mode) {
            val groups = input.flatMap { draw -> draw.checks.map { draw to it } }
                .groupBy { (draw,check) ->
                    val r = check.rule
                    Group(baseId(r),r.tab.name,r.criterion.name,
                        if (r.tab == CherryTab.MATH) "math" else draw.snapshot.sourceVersion)
                }
            groups.forEach { (g, rows) ->
                val events = rows.groupBy { it.first.snapshot.target }.map { (target, checks) ->
                    val winning = checks.first().second.result
                    Event(
                        date = target.date.toString() + " • " + target.session.label,
                        status = checks.any { it.second.correct },
                        result = winning,
                        detail = checks.joinToString("\n") { (_, check) ->
                            val r = check.rule
                            // Preserve each original offered/raw prediction and triggered instance.
                            r.id + " • " + (if (check.correct) "မှန်" else "လွဲ") + " • " +
                                r.predictions.joinToString(" / ") +
                                (if (r.sourceOrigin.isNotBlank()) " • " + r.sourceOrigin else "") +
                                (if (r.detail.isNotBlank()) "\n" + r.detail else "") +
                                (if (r.id != g.id) "\n" + r.id else "")
                        },
                    )
                }
                out += Record(owner(g.id,g.tab,g.version,allowed), g.id,
                    rows.first().second.rule.name, mode,g.tab,g.criterion,g.version,
                    current(g.tab,g.version),events)
            }
        }
        collect(draws,Mode.OFFERED_DRAW)
        val cohort = CherryComparableEvidence.cohort(draws)
        collect(cohort.raw,Mode.RAW_DRAW)
        CherryCutSuccess.scores(draws).forEach { cut ->
            val v = CherrySuccessEngine.CURRENT_RULE_VERSION
            out += Record(owner(cut.id,"CUT",v,allowed),cut.id,cut.name,Mode.CUT_DRAW,
                "CUT","PAIR",v,true,cut.events.map { e ->
                    Event(e.target.date.toString()+" • "+e.target.session.label,e.correct,e.result,
                        e.rule.excluded.joinToString(" / "))
                })
        }
        // Same matched cohort and fallback as Better Data -> SuccessLifetimeDetails.
        val offered = if (cohort.raw.isNotEmpty()) cohort.offered else draws
        fun lifetime(input: List<CherrySuccessDraw>, raw: Boolean) {
            val v = CherrySuccessEngine.CURRENT_RULE_VERSION
            val names = input.flatMap { it.checks }.associate { it.rule.id to it.rule }
            CherryBornLifetime.evaluate(input).groupBy { it.id.substringBefore('@') }.forEach { (id, episodes) ->
                out += Record(owner(id,CherryTab.BORN.name,v,allowed),id,
                    names[episodes.first().id]?.name ?: id,
                    if (raw) Mode.RAW_BIRTH else Mode.OFFERED_BIRTH,
                    CherryTab.BORN.name,"PAIR",v,true,episodes.map { ep ->
                        Event(ep.id.substringAfter('@'),when(ep.status) {
                            CherryBornLifetime.Status.HIT -> true
                            CherryBornLifetime.Status.MISS -> false
                            CherryBornLifetime.Status.UNRESOLVED -> null
                        },detail="${ep.recorded}/${ep.expected} ပွဲ")
                    })
            }
            CherryWeeklyLifetime.evaluate(input).groupBy { it.id }.forEach { (id, episodes) ->
                out += Record(owner(id,CherryTab.BORN.name,v,allowed),id,episodes.first().name,
                    if (raw) Mode.RAW_WEEK else Mode.OFFERED_WEEK,CherryTab.BORN.name,"PAIR",v,true,
                    episodes.map { ep ->
                        Event(ep.week.toString(),null,detail="${ep.recorded}/${ep.expected} ပွဲ • ${ep.status.name}",
                            coverage="${ep.distinctHits}/${ep.goal}",
                            targetMet=id!="s3-week" && (ep.status==CherryWeeklyLifetime.Status.COMPLETE ||
                                (id=="s3-six" && ep.status==CherryWeeklyLifetime.Status.LOWER_TARGET)))
                    })
            }
        }
        lifetime(offered,false)
        lifetime(cohort.raw,true)
        return out.groupBy { it.owner }.mapValues { (_, records) ->
            records.sortedWith(compareBy<Record>{it.mode.ordinal}.thenBy{it.id}.thenBy{it.version})
        }
    }

    /** Only compatible source evidence may qualify a canonical shelf entry. */
    fun sourceKind(record: Record): CherrySuccessfulShelf.Kind? {
        if (!record.current || !record.achieved) return null
        return when(record.mode) {
            Mode.OFFERED_DRAW -> when(record.tab) {
                CherryTab.CURRENT.name, CherryTab.BORN.name -> CherrySuccessfulShelf.Kind.OFFERED
                CherryTab.MATH.name -> CherrySuccessfulShelf.Kind.DRAW
                else -> null
            }
            Mode.RAW_DRAW -> if (record.tab == CherryTab.CURRENT.name || record.tab == CherryTab.BORN.name)
                CherrySuccessfulShelf.Kind.DRAW else null
            Mode.OFFERED_BIRTH, Mode.RAW_BIRTH -> CherrySuccessfulShelf.Kind.BIRTH
            Mode.CUT_DRAW -> CherrySuccessfulShelf.Kind.CUT
            Mode.OFFERED_WEEK, Mode.RAW_WEEK -> CherrySuccessfulShelf.Kind.WEEK
        }
    }

    fun sourceRank(records: List<Record>): CherryLibraryPresentation.RankedEvidence? =
        CherryLibraryPresentation.bestArchiveEvidence(records, hitsOnly=true)

    private fun modeTie(record: Record): Int = when(record.mode) {
        Mode.OFFERED_DRAW -> 0
        Mode.RAW_DRAW -> 1
        Mode.OFFERED_BIRTH -> 2
        Mode.RAW_BIRTH -> 3
        Mode.CUT_DRAW -> 4
        Mode.OFFERED_WEEK -> 5
        Mode.RAW_WEEK -> 6
    }

    fun primary(records: List<Record>, hitsOnly: Boolean): Record? =
        records.filter { it.current && it.evaluated > 0 && (!hitsOnly || it.correct > 0) }
            .sortedWith(compareByDescending<Record>{it.confidence}
                .thenByDescending{it.evaluated}.thenBy{modeTie(it)}.thenBy{it.id})
            .firstOrNull()

    /** Period draw/cut evidence follows Better Data; lifetime evidence remains complete. */
    fun mergeForPresentation(
        period: Map<String,List<Record>>,
        all: Map<String,List<Record>>,
    ): Map<String,List<Record>> {
        val drawModes = setOf(Mode.OFFERED_DRAW,Mode.RAW_DRAW,Mode.CUT_DRAW)
        val lifetimeModes = setOf(Mode.OFFERED_BIRTH,Mode.RAW_BIRTH,Mode.OFFERED_WEEK,Mode.RAW_WEEK)
        return (period.keys + all.keys).associateWith { key ->
            (period[key].orEmpty().filter { it.mode in drawModes } +
                all[key].orEmpty().filter { it.mode in lifetimeModes })
                .distinctBy { listOf(it.mode,it.id,it.tab,it.criterion,it.version) }
                .sortedWith(compareBy<Record>{it.mode.ordinal}.thenBy{it.id}.thenBy{it.version})
        }
    }

    fun successfulExtras(index: Map<String,List<Record>>): List<Pair<String,Record>> =
        index.filterKeys { it.startsWith("engine:") }.mapNotNull { (key, records) ->
            val best = CherryLibraryPresentation.bestArchiveEvidence(records)
            val selected = best?.let { CherryLibraryPresentation.matchingArchive(it,records) }
                ?: records.firstOrNull { sourceKind(it) == CherrySuccessfulShelf.Kind.WEEK }
            selected?.let { key to it }
        }.sortedBy { it.first }
}
