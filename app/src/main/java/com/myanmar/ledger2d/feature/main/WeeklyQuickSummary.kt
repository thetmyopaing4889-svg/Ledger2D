package com.myanmar.ledger2d.feature.main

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
