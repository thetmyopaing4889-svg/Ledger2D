package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.*
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/** One native source for the original risk screen and reviewed Cherry reads. */
internal class CustomerRiskReadSource(private val container:AppContainer) {
    suspend fun effectiveLimits(agentId:Long,customerId:Long,date:LocalDate,session:DrawSession):EffectiveLimits {
        val agent=container.agentLimits.get(agentId,date,session)
        val customer=container.limits.get(customerId,date,session)
        val digits=(agent.specialLimits.keys+customer.specialLimits.keys).associateWith { digit ->
            listOfNotNull(agent.forDigit(digit),customer.forDigit(digit)).minOrNull() ?: Long.MAX_VALUE
        }.filterValues { it != Long.MAX_VALUE }
        val allLimit=listOfNotNull(agent.allLimit,customer.allLimit).minOrNull()
        return EffectiveLimits(allLimit,digits)
    }
    suspend fun analysisSavedPayoutRates(agentId:Long,customerId:Long,date:LocalDate,session:DrawSession):List<Long> {
        val entries = if (customerId == -1L)
            container.bets.observeAgentEntries(agentId,date,session).first()
        else container.bets.observeCustomerEntries(customerId,date,session).first()
        return entries.map { it.entry.payoutRate }.distinct().sorted()
    }

    suspend fun analysis(customerId:Long,date:LocalDate,session:DrawSession):AnalysisResult { val customer=container.customers.get(customerId)?:return AnalysisResult(0,0,0,0,0,0,emptyList(),emptySet(),emptySet(),emptyList()); val agent=container.agents.get(customer.agentId); return AnalysisCalculator().calculate(container.bets.getCustomerTotals(customerId,date,session),effectiveLimits(customer.agentId,customerId,date,session),container.closedNumbers.getDigits(customer.agentId,date,session),agent?.rate?:0,container.bets.getCustomerScenarioPayouts(customerId,date,session)) }
    suspend fun aggregateAnalysis(agentId:Long,date:LocalDate,session:DrawSession):AnalysisResult { val agent=container.agents.get(agentId); val limits=container.agentLimits.get(agentId,date,session); return AnalysisCalculator().calculate(container.bets.getAgentTotals(agentId,date,session),EffectiveLimits(limits.allLimit,limits.specialLimits),container.closedNumbers.getDigits(agentId,date,session),agent?.rate?:0,container.bets.getAgentScenarioPayouts(agentId,date,session)) }
    suspend fun customerLimitWarnings(agentId:Long,date:LocalDate,session:DrawSession):List<CustomerLimitWarning> {
        return container.customers.getForAgent(agentId).mapNotNull { customer ->
            val amounts=container.bets.getCustomerTotals(customer.id,date,session)
            val limits=effectiveLimits(agentId,customer.id,date,session)
            CustomerLimitWarningCalculator.inspect(customer.id,customer.name,amounts,limits)
        }.sortedWith(compareByDescending<CustomerLimitWarning> { it.fullDigits.size }
            .thenByDescending { it.nearDigits.size }
            .thenByDescending { it.warningDigits.size }.thenBy { it.name })
    }
}
