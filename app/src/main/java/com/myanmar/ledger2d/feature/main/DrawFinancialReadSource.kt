package com.myanmar.ledger2d.feature.main

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.*
import java.time.LocalDate

/** Shared original report calculation; recorded agent and current customer are distinct scopes. */
internal class DrawFinancialReadSource(private val container:AppContainer) {
    suspend fun customerFinancials(customerId:Long,date:LocalDate,session:DrawSession,winningDigit:String?):DrawCalculation =
        container.database.withTransaction {
            val totals=container.bets.getCustomerTotals(customerId,date,session)
            val base=ReportCalculator().calculate(totals,winningDigit,0,0)
            val savedPayout=winningDigit?.let { container.bets.getCustomerPayout(customerId,date,session,it) } ?: 0L
            val savedCommission=container.bets.getCustomerCommission(customerId,date,session)
            base.withSnapshotFinancials(savedPayout,savedCommission)
        }
    suspend fun agentFinancials(agentId:Long,date:LocalDate,session:DrawSession,winningDigit:String?):DrawCalculation =
        container.database.withTransaction {
            val totals=container.bets.getAgentTotals(agentId,date,session)
            val base=ReportCalculator().calculate(totals,winningDigit,0,0)
            val savedPayout=winningDigit?.let { container.bets.getAgentPayout(agentId,date,session,it) } ?: 0L
            val savedCommission=container.bets.getAgentCommission(agentId,date,session)
            base.withSnapshotFinancials(savedPayout,savedCommission)
        }
    suspend fun customerReport(customerId:Long,date:LocalDate,session:DrawSession,after:Boolean = true):DrawReport =
        container.database.withTransaction {
            val customer=container.customers.get(customerId)
                ?: return@withTransaction DrawReport(DrawCalculation(0,0,0,0,0,0),null,!after,after)
            val winner=if(after) container.winners.get(date,session) else null
            DrawReport(customerFinancials(customer.id,date,session,winner?.digit),winner?.digit,!after||winner!=null,after)
        }
    suspend fun aggregateCustomerReport(agentId:Long,date:LocalDate,session:DrawSession,after:Boolean = true):DrawReport =
        container.database.withTransaction {
            val winner=if(after) container.winners.get(date,session) else null
            DrawReport(agentFinancials(agentId,date,session,winner?.digit),winner?.digit,!after||winner!=null,after)
        }
    suspend fun weeklyCustomerReport(customerId:Long,anyDate:LocalDate,after:Boolean):WeeklyReport = container.database.withTransaction {
        val customer=container.customers.get(customerId)
            ?: return@withTransaction WeeklyReportCalculator().build(anyDate,emptyMap())
        val monday=anyDate.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val calculations=mutableMapOf<Pair<LocalDate,DrawSession>,DrawCalculation>()
        val winners=mutableMapOf<Pair<LocalDate,DrawSession>,String>()
        for(offset in 0L..4L) {
            val date=monday.plusDays(offset)
            for(session in DrawSession.entries) {
                val winner=container.winners.get(date,session)
                if(after && winner!=null) winners[date to session]=winner.digit
                // Before shows already-entered bets even for a future-dated test draw.
                // After stays gated by the saved winning digit.
                val eligible=!after||winner!=null
                if(eligible) calculations[date to session]=customerFinancials(customer.id,date,session,if(after) winner?.digit else null)
            }
        }
        WeeklyReportCalculator().build(anyDate,calculations,winners)
    }

    suspend fun aggregateWeeklyCustomerReport(
        agentId:Long, anyDate:LocalDate, after:Boolean,
    ):WeeklyReport = container.database.withTransaction {
        val customers=container.customers.getForAgent(agentId)
        val reports=customers.map { weeklyCustomerReport(it.id,anyDate,after) }
        if (reports.isEmpty()) return@withTransaction WeeklyReportCalculator().build(anyDate,emptyMap())
        val calculations=mutableMapOf<Pair<LocalDate,DrawSession>,DrawCalculation>()
        val winners=mutableMapOf<Pair<LocalDate,DrawSession>,String>()
        reports.flatMap { it.rows }.groupBy { it.date to it.session }.forEach { (key, rows) ->
            rows.mapNotNull { it.calculation }.takeIf { it.isNotEmpty() }?.let { calcs ->
                calculations[key]=DrawCalculation(
                    calcs.sumOf { it.totalBet },calcs.sumOf { it.distinctSlots },
                    calcs.sumOf { it.winningStake },calcs.sumOf { it.payout },
                    calcs.sumOf { it.commission },calcs.sumOf { it.profitLoss },
                )
            }
            rows.mapNotNull { it.winningDigit }.firstOrNull()?.let { winners[key]=it }
        }
        WeeklyReportCalculator().build(anyDate,calculations,winners)
    }
}
