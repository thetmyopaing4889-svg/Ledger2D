package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.core.database.BetEntryEntity
import com.myanmar.ledger2d.core.database.BetEntryWithLines
import com.myanmar.ledger2d.core.database.BetLineEntity
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawSession
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class AgentSettlementJpegTest {
    private val start = LocalDate.of(2026, 10, 26)
    private val end = start.plusDays(4)
    private val morning = DrawSession.MORNING
    private val evening = DrawSession.EVENING

    private fun entry(id: Long, customer: Long, date: LocalDate, session: DrawSession,
        text: String, rate: Long, commission: Long,
        bets: List<Pair<String, Long>>, agent: Long = 201L): BetEntryWithLines =
        BetEntryWithLines(
            entry = BetEntryEntity(
                id = id, agentId = agent, customerId = customer,
                drawDate = date, drawSession = session, sourceText = text,
                payoutRate = rate, commissionAmount = commission,
                createdAt = id, updatedAt = id,
            ),
            lines = bets.mapIndexed { index, (digit, amount) ->
                BetLineEntity(id = id * 100 + index, betEntryId = id, digit = digit, amount = amount)
            },
        )

    private val records by lazy {
        listOf(
            entry(1, 101, start, morning, "20.31=1000", 80, 200,
                listOf("20" to 1000L, "31" to 1000L)),
            entry(2, 102, start, morning, "31=2000", 80, 150,
                listOf("31" to 2000L)),
            entry(3, 101, start.plusDays(1), evening, "31=500", 90, 50,
                listOf("31" to 500L)),
            entry(4, 103, start.plusDays(2), evening, "20=1000", 80, 60,
                listOf("20" to 1000L)),
        )
    }
    private val winners get() = mapOf(
        (start to morning) to "20",
        (start.plusDays(1) to evening) to "31",
        (start.plusDays(2) to evening) to "31",
    )
    private fun agentReport(
        bets: List<BetEntryWithLines> = records,
        winning: Map<Pair<LocalDate, DrawSession>, String> = winners,
        selectedSession: DrawSession? = null,
    ): AgentStatement {
        val rated = bets.flatMap { row ->
            row.lines.map {
                AgentRatedStake(row.entry.agentId, row.entry.customerId,
                    row.entry.drawDate, row.entry.drawSession,
                    it.digit, it.amount, row.entry.payoutRate)
            }
        }
        val commissions = bets.map {
            AgentSavedCommission(it.entry.agentId, it.entry.customerId, it.entry.drawDate,
                it.entry.drawSession, it.entry.commissionAmount)
        }
        return AgentStatementCalculator.build(rated, commissions, winning, selectedSession)
    }
    private fun document(
        bets: List<BetEntryWithLines> = records,
        report: AgentStatement = agentReport(bets),
        names: Map<Long, String> = mapOf(101L to "Customer A", 102L to "Customer B", 103L to "Customer C"),
    ) = AgentSettlementJpegCalculator.build(
        201L, "Agent A", StatementRange(start, end), bets, names, report,
    )

    @Test fun fiveDayPeriodHasOneRowPerCustomerFromCustomerJpegTotals() {
        val doc = document()
        assertEquals(3, doc.rows.size)
        assertEquals(listOf("Customer A", "Customer B", "Customer C"), doc.rows.map { it.name })
        assertEquals(3L, doc.rows[0].digits)
        assertEquals(2500L, doc.rows[0].bet)
        assertEquals(1500L, doc.rows[0].winningStake)
        assertEquals(125000L, doc.rows[0].payout)
        assertEquals(250L, doc.rows[0].commission)
        assertEquals(5L, doc.digits)
        assertEquals(5500L, doc.totalBet)
        assertEquals(1500L, doc.totalWinningStake)
        assertEquals(125000L, doc.totalPayout)
        assertEquals(460L, doc.commission)
        assertEquals(125460L, doc.totalDeduction)
        assertEquals(-119960L, doc.settlement)
    }

    @Test fun matchesCustomerJpegTotalAndAgentReportForEachCustomer() {
        val doc = document()
        val byCustomer = records.groupBy { it.entry.customerId }
        doc.rows.forEach { row ->
            val customer = CustomerSettlementCalculator.build(
                CustomerSettlementSource(row.name, StatementRange(start, end),
                    requireNotNull(byCustomer[row.customerId]), winners), null)
            assertEquals(customer.digits, row.digits)
            assertEquals(customer.totalBet, row.bet)
            assertEquals(customer.totalWinningStake, row.winningStake)
            assertEquals(customer.totalPayout, row.payout)
        }
        val report = agentReport().totals
        assertEquals(report.totalStake, doc.totalBet)
        assertEquals(report.winningStake, doc.totalWinningStake)
        assertEquals(report.payout, doc.totalPayout)
        assertEquals(report.savedNetCommission, doc.commission)
    }

    @Test fun unfinishedWinnerCannotBeExported() {
        val missing = agentReport(winning = mapOf((start to morning) to "20"))
        assertTrue(runCatching { document(report = missing) }.isFailure)
    }

    @Test fun commissionMismatchOrWrongAgentCannotBeExported() {
        val noCommission = AgentStatementCalculator.build(
            records.flatMap { row -> row.lines.map {
                AgentRatedStake(row.entry.agentId, row.entry.customerId, row.entry.drawDate,
                    row.entry.drawSession, it.digit, it.amount, row.entry.payoutRate)
            } }, emptyList(), winners,
        )
        assertTrue(runCatching { document(report = noCommission) }.isFailure)
        assertTrue(runCatching {
            document(bets = records + entry(5, 104, start, morning, "20=10", 80, 0,
                listOf("20" to 10L), agent = 202L))
        }.isFailure)
    }

    @Test fun jpegHasSharedPortraitFrameAndDedicatedFinalSummary() {
        val renderer = AgentSettlementJpegRenderer(document())
        assertEquals(2, renderer.pageCount)
        assertFalse(renderer.isSummary(0))
        assertTrue(renderer.isSummary(1))
        assertEquals(listOf(101L, 102L, 103L), renderer.pageCustomerIds(0))
        val first = renderer.render(0)
        val summary = renderer.render(1)
        try {
            assertEquals(CustomerSettlementJpegRenderer.width, first.width)
            assertEquals(CustomerSettlementJpegRenderer.height, first.height)
            assertEquals(first.width, summary.width)
            assertEquals(first.height, summary.height)
        } finally { first.recycle(); summary.recycle() }
    }

    @Test fun canceledPerCustomerErrorsCannotHideBehindCorrectGrandTotal() {
        // Move 500 kyats of losing stakes from Customer B to A. The agent's
        // grand stake, payout and commission stay unchanged, but A/B totals don't.
        val shifted = records.map { record ->
            when (record.entry.id) {
                1L -> record.copy(lines = record.lines.map { line ->
                    if (line.digit == "31") line.copy(amount = 1500L) else line
                })
                2L -> record.copy(lines = record.lines.map { line ->
                    if (line.digit == "31") line.copy(amount = 1500L) else line
                })
                else -> record
            }
        }
        assertEquals(records.sumOf { it.lines.sumOf { line -> line.amount } },
            shifted.sumOf { it.lines.sumOf { line -> line.amount } })
        assertTrue(runCatching { document(bets = shifted, report = agentReport()) }.isFailure)
    }

    @Test fun oneSelectedDrawAcrossFiveDaysDoesNotLeakOtherSessionEntries() {
        val filtered = records.filter { it.entry.drawSession == evening }
        val report = agentReport(records, winners, selectedSession = evening)
        val doc = AgentSettlementJpegCalculator.build(
            201L, "Agent A", StatementRange(start, end),
            filtered, mapOf(101L to "Customer A", 103L to "Customer C"),
            report, evening,
        )
        assertEquals(2, doc.rows.size)
        assertEquals(1500L, doc.totalBet)
        assertEquals(500L, doc.totalWinningStake)
        assertEquals(45000L, doc.totalPayout)
        assertEquals(110L, doc.commission)
    }

    @Test fun extremelyLongCustomerNamePaginatesRatherThanCrashingOrRepeatingTotals() {
        val names = mapOf(101L to (1..100).joinToString("\n") { "Customer name continuation $it" },
            102L to "Customer B", 103L to "Customer C")
        val doc = document(names = names)
        val renderer = AgentSettlementJpegRenderer(doc)
        assertTrue(renderer.pageCount > 2)
        assertEquals(3, (0 until renderer.pageCount - 1)
            .flatMap { renderer.pageCustomerIds(it) }.size)
        assertTrue(renderer.isSummary(renderer.pageCount - 1))
        val image = renderer.render(0)
        try {
            assertEquals(1080, image.width)
            assertEquals(1920, image.height)
        } finally { image.recycle() }
    }

    @Test fun mixedPayoutRatesWithinSameAgentDrawAreRejectedEvenWhenTotalsMatchReport() {
        val extra = entry(8L, 103L, start, morning, "44=100", 90L, 0L,
            listOf("44" to 100L))
        val all = records + extra
        // Report and per-customer arithmetic agree; the forbidden mid-draw rate
        // change must still cause a visible failure, not a plausible wrong JPEG.
        assertTrue(runCatching { document(bets = all, report = agentReport(all)) }.isFailure)
    }

    @Test fun customerCommissionRateMustNotVaryWithinOneDraw() {
        val extra = entry(8L, 101L, start, morning, "44=100", 80L, 10L,
            listOf("44" to 100L)).let {
            it.copy(entry = it.entry.copy(commissionRateBasisPoints = 1000))
        }
        val all = records + extra
        assertTrue(runCatching { document(bets = all, report = agentReport(all)) }.isFailure)
    }

    @Test fun distinctCustomerIdsWithIdenticalNamesRemainClearlySeparate() {
        val names = mapOf(101L to "Same Name", 102L to "same name",
            103L to "Customer C")
        val doc = document(names = names)
        assertEquals(3, doc.rows.size)
        val rowA = doc.rows.single { it.customerId == 101L }
        val rowB = doc.rows.single { it.customerId == 102L }
        assertTrue(rowA.name.contains("ID 101"))
        assertTrue(rowB.name.contains("ID 102"))
        assertEquals(5500L, doc.totalBet)
        assertEquals(460L, doc.commission)
    }

    @Test fun singleDrawIncludesSessionIdentityWithoutLeakingOtherDraw() {
        val oneDraw = records.filter { it.entry.drawDate == start && it.entry.drawSession == morning }
        val oneDayReport = AgentStatementCalculator.build(
            oneDraw.flatMap { record -> record.lines.map { line ->
                AgentRatedStake(record.entry.agentId, record.entry.customerId,
                    record.entry.drawDate, record.entry.drawSession,
                    line.digit, line.amount, record.entry.payoutRate)
            } },
            oneDraw.map { record -> AgentSavedCommission(record.entry.agentId,
                record.entry.customerId, record.entry.drawDate, record.entry.drawSession,
                record.entry.commissionAmount) },
            winners, morning,
        )
        val doc = AgentSettlementJpegCalculator.build(
            201L, "Agent A", StatementRange(start, start), oneDraw,
            mapOf(101L to "Customer A", 102L to "Customer B"),
            oneDayReport, morning,
        )
        assertEquals(morning, doc.selectedSession)
        assertEquals(4000L, doc.totalBet)
        assertEquals(350L, doc.commission)
        assertEquals(2, AgentSettlementJpegRenderer(doc).pageCount)
    }

    @Test fun oneAgentsHistoricalRecordsExcludeSameCustomerEntriesForwardedToOtherAgent() {
        val moved = entry(8L, 101L, start.plusDays(2), morning, "21=100", 90, 10,
            listOf("21" to 100L), agent = 202L)
        // Selected agent's original saved entries remain valid after a customer
        // changes agents, but the new agent's bets cannot leak into the statement.
        assertTrue(runCatching {
            document(bets = records + moved, report = agentReport(records))
        }.isFailure)
        assertEquals(5500L, document(records).totalBet)
    }

    @Test fun invalidBetLinesAreRejectedBeforePrintingMoney() {
        val missing = records.map { record ->
            if (record.entry.id == 1L) record.copy(lines = emptyList()) else record
        }
        assertTrue(runCatching { document(bets = missing, report = agentReport(missing)) }.isFailure)
        val badDigit = records.map { record ->
            if (record.entry.id == 1L)
                record.copy(lines = record.lines.map { line ->
                    if (line.digit == "20") line.copy(digit = "200") else line
                })
            else record
        }
        assertTrue(runCatching { document(bets = badDigit, report = agentReport(badDigit)) }.isFailure)
    }

    @Test fun positiveBalanceMeansUserOwesAgentAndCommissionIsAlwaysDeducted() {
        val losing = listOf(entry(11L, 101L, start, morning, "31=1000", 80L, 10L,
            listOf("31" to 1000L)))
        val doc = document(bets = losing,
            report = agentReport(losing, mapOf((start to morning) to "20")))
        assertEquals(1000L, doc.totalBet)
        assertEquals(0L, doc.totalPayout)
        assertEquals(10L, doc.commission)
        assertEquals(990L, doc.settlement)
    }

    @Test fun manyCustomersPaginateWithoutDuplication() {
        val bets = (1L..55L).map { i ->
            entry(i, 1000L + i, start, morning, "31=1000", 80, 0,
                listOf("31" to 1000L))
        }
        val names = bets.associate { it.entry.customerId to "Customer ${it.entry.customerId}" }
        val doc = document(bets, agentReport(bets, mapOf((start to morning) to "20")), names)
        val renderer = AgentSettlementJpegRenderer(doc)
        assertTrue(renderer.pageCount > 2)
        assertEquals(55, (0 until renderer.pageCount - 1)
            .flatMap { renderer.pageCustomerIds(it) }.distinct().size)
        assertTrue(renderer.isSummary(renderer.pageCount - 1))
    }

    @Test fun premiumAgentSummaryRetainsSampleMoneyAndMatchesCustomerLayout() {
        val doc = AgentSettlementDocument("a", StatementRange(start, start),
            listOf(AgentSettlementCustomerRow(101L, "c", 266L, 804600L, 4000L, 320000L, 120690L)),
            morning)
        val art = VoucherArtwork()
        val renderer = AgentSettlementJpegRenderer(doc, artwork = art)
        val customer = CustomerSettlementJpegRenderer(
            CustomerSettlementDocument("c", StatementRange(start, start), emptyList(), null), artwork = art)
        assertEquals(2, renderer.pageCount)
        assertEquals(listOf(101L), renderer.pageCustomerIds(0))
        assertEquals(266L, doc.digits)
        assertEquals(804600L, doc.totalBet)
        assertEquals(4000L, doc.totalWinningStake)
        assertEquals(320000L, doc.totalPayout)
        assertEquals(120690L, doc.commission)
        assertEquals(440690L, doc.totalDeduction)
        assertEquals(363910L, doc.settlement)
        assertEquals("ဒိုင်ကို ပေးရန်", renderer.settlementDirection())
        assertEquals(4, renderer.summaryRowCount())
        assertEquals(listOf("804,600", "(−320,000)", "(−120,690)", "= 363,910"), renderer.summaryValues())
        assertEquals("26.10.26 မနက်အကြိမ်", renderer.dateLabel())
        assertEquals(customer.summaryAmountBounds(), renderer.summaryAmountBounds())
        val detail = renderer.render(0)
        val summary = renderer.render(1)
        try {
            assertEquals(1080, detail.width)
            assertEquals(1920, summary.height)
            assertSame(renderer.masterBackground, renderer.masterBackground)
        } finally {
            detail.recycle(); summary.recycle()
        }
    }

    @Test fun premiumAgentPreservesNegativeAndZeroSettlementDirections() {
        val negative = AgentSettlementJpegRenderer(document())
        assertEquals("ဒိုင်မှ ပေးရန်", negative.settlementDirection())
        val zero = AgentSettlementJpegRenderer(AgentSettlementDocument("Agent", StatementRange(start, start),
            emptyList()))
        assertEquals(4, zero.summaryRowCount())
        assertEquals(listOf("5,500", "(−125,000)", "(−460)", "= (−119,960)"), negative.summaryValues())
        assertEquals(listOf("0", "(−0)", "(−0)", "= 0"), zero.summaryValues())
        assertEquals("ရရန်/ပေးရန် မရှိ", zero.settlementDirection())
        assertEquals(0L, zero.document.settlement)
    }

    @Test fun eveningScreenshotEquationMatchesSavedCommissionAndActualScope() {
        val doc = AgentSettlementDocument("a", StatementRange(start, start),
            listOf(AgentSettlementCustomerRow(101L, "c", 266L, 804600L, 6000L, 480000L, 120690L)),
            evening)
        val r = AgentSettlementJpegRenderer(doc)
        assertEquals(listOf("804,600", "(−480,000)", "(−120,690)", "= 203,910"), r.summaryValues())
        assertEquals("26.10.26 ညနေအကြိမ်", r.dateLabel())
        assertEquals(203910L, doc.settlement)
        assertEquals("26.10.26 အကြိမ်အားလုံး", AgentSettlementJpegRenderer(doc.copy(selectedSession = null)).dateLabel())
        assertEquals("26.10.26 မှ 30.10.26 အထိ အကြိမ်အားလုံး", AgentSettlementJpegRenderer(document()).dateLabel())
    }
}
