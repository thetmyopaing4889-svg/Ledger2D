package com.myanmar.ledger2d.feature.main

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.HistoryResultEntity
import com.myanmar.ledger2d.core.database.LiveDailyResultEntity
import com.myanmar.ledger2d.core.database.WinningNumberEntity
import com.myanmar.ledger2d.core.database.ManualWinnerLockEntity
import com.myanmar.ledger2d.core.repository.historicalClosureHints
import com.myanmar.ledger2d.core.domain.AgentRatedStake
import com.myanmar.ledger2d.core.domain.AgentSavedCommission
import com.myanmar.ledger2d.core.domain.AgentStatementCalculator
import com.myanmar.ledger2d.core.domain.BetParser
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate

internal data class WeeklyQuickCustomer(
    val customerId: Long,
    val name: String,
    val stake: Long,
    val grossCommission: Long,
    val winningStake: Long?,
    val payout: Long?,
)

internal data class WeeklyQuickAgent(
    val agentId: Long, val name: String, val customers: List<WeeklyQuickCustomer>,
)

internal data class WeeklyQuickSummary(
    val totalStake: Long, val resultKnown: Boolean, val groups: List<WeeklyQuickAgent>,
)

/** Project the existing saved-rate statement calculations, not a second money engine.
 * The displayed winner must agree with Room's final result before reporting winnings.
 * Group by recorded agent/customer, never by the customer's current agent assignment. */
internal fun buildWeeklyQuickSummary(
    date: LocalDate, session: DrawSession, visibleWinner: String?, savedWinner: String?,
    stakes: List<AgentRatedStake>, commissions: List<AgentSavedCommission>,
    agentNames: Map<Long, String>, customerNames: Map<Long, String>,
): WeeklyQuickSummary {
    val winner = visibleWinner?.takeIf { BetParser.validDigit(it) && it == savedWinner }
    val statement = AgentStatementCalculator.build(
        stakes.filter { it.date == date && it.session == session },
        commissions.filter { it.date == date && it.session == session },
        if (winner == null) emptyMap() else mapOf((date to session) to winner),
        session,
    )
    val groups = statement.draws.mapNotNull { draw ->
        val commissionByCustomer = draw.commissions.groupBy { it.customerId }
        val rows = draw.stakes.groupBy { it.customerId }.mapNotNull { (id, customerStakes) ->
            val account = draw.copy(stakes = customerStakes, commissions = commissionByCustomer[id].orEmpty())
            if (account.totalStake == 0L) null
            else WeeklyQuickCustomer(id, customerNames[id] ?: "#$id", account.totalStake,
                account.commission, account.winningStake, account.payout)
        }.sortedWith(compareBy<WeeklyQuickCustomer> { it.name }.thenBy { it.customerId })
        if (rows.isEmpty()) null
        else WeeklyQuickAgent(draw.agentId, agentNames[draw.agentId] ?: "#${draw.agentId}", rows)
    }.sortedWith(compareBy<WeeklyQuickAgent> { it.name }.thenBy { it.agentId })
    return WeeklyQuickSummary(statement.totals.totalStake, winner != null, groups)
}


/** Single shared display projection for Home and scoped on-device reads. */
internal data class HomeWeeklyProjection(
    val winners: Map<Pair<LocalDate, DrawSession>, String>,
    val closed: Set<LocalDate>,
) {
    fun visibleWinner(date: LocalDate, session: DrawSession): String? =
        winners[date to session]?.takeIf { date !in closed && BetParser.validDigit(it) }
}

internal fun projectHomeWeeklyResults(
    history: List<HistoryResultEntity>, daily: List<LiveDailyResultEntity>,
    winners: List<WinningNumberEntity>, locks: List<ManualWinnerLockEntity>,
    manualClosed: Set<LocalDate>, displayToday: LocalDate,
): HomeWeeklyProjection {
    val priorDaily = priorDailyDisplayDigits(daily, locks, displayToday)
    val externalClosed = historicalClosureHints(history, daily, winners, locks, displayToday)
    val winnerMap = buildMap<Pair<LocalDate,DrawSession>,String> {
        history.forEach { h ->
            if (BetParser.validDigit(h.morning2d)) put(h.date to DrawSession.MORNING, h.morning2d)
            if (BetParser.validDigit(h.evening2d)) put(h.date to DrawSession.EVENING, h.evening2d)
        }
        putAll(priorDaily)
        locks.forEach { remove(it.date to it.session) }
        winners.forEach { put(it.date to it.session, it.digit) }
    }
    return HomeWeeklyProjection(winnerMap, manualClosed + externalClosed)
}


/** Same Room-backed native calculator used by Home's detail dialog. */
internal suspend fun readHomeWeeklyQuickSummary(
    container: AppContainer, date: LocalDate, session: DrawSession, visibleWinner: String?,
): WeeklyQuickSummary = container.database.withTransaction {
        val bets = container.database.betDao()
        val stakes = bets.agentStatementRatedRows(-1L, date, date)
            .filter { it.drawSession == session }
            .map { AgentRatedStake(it.agentId, it.customerId, it.drawDate, it.drawSession,
                it.digit, it.amount, it.payoutRate, it.slotCount) }
        val commissions = bets.agentStatementCommissionRows(-1L, date, date)
            .filter { it.drawSession == session }
            .map { AgentSavedCommission(it.agentId, it.customerId, it.drawDate, it.drawSession, it.commission) }
        val savedWinner = container.winners.get(date, session)?.digit
        val agentNames = stakes.map { it.agentId }.distinct().associateWith { id ->
            container.agents.get(id)?.name ?: "#$id"
        }
        val customerNames = stakes.map { it.customerId }.distinct().associateWith { id ->
            container.customers.get(id)?.name ?: "#$id"
        }
        buildWeeklyQuickSummary(date, session, visibleWinner, savedWinner,
            stakes, commissions, agentNames, customerNames)
    }
