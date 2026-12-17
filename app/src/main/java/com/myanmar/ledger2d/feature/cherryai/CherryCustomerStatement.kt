package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.CustomerStatementCalculator
import com.myanmar.ledger2d.core.domain.StatementStake
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import org.json.JSONObject

/** v15, one recorded agent/customer pair. No directory details or individual lines leave the device. */
internal object CherryCustomerStatement {
    const val scope = "customer_statement"
    private val id = Regex("[1-9][0-9]{0,18}")
    private val day = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
    private val digit = Regex("[0-9]{2}")
    private val required = setOf("agentId", "customerId", "start", "end")

    private fun date(value: Any?): LocalDate? {
        if (value !is String || !day.matches(value) || value.startsWith("0000")) return null
        return runCatching { LocalDate.parse(value) }.getOrNull()
    }

    fun validAction(a: JSONObject): Boolean {
        val keys = a.keys().asSequence().toSet()
        if (keys != required && keys != required + "session") return false
        if (a.has("session") && a.opt("session") !in setOf("MORNING", "EVENING")) return false
        for (key in listOf("agentId", "customerId")) {
            val value = a.opt(key) as? String ?: return false
            if (!id.matches(value) || value.toLongOrNull() == null) return false
        }
        val start = date(a.opt("start")) ?: return false
        val end = date(a.opt("end")) ?: return false
        return end.toEpochDay() - start.toEpochDay() in 0L..30L
    }

    /** Per request only. Current parent membership is never evidence of the requested agent. */
    class Identities {
        private val resolved = mutableSetOf<Pair<String, String>>()

        fun observe(result: JSONObject) {
            if (result.optString("status") != "ok") return
            if (result.optString("scope") == CherryCompoundRead.scope) {
                val steps = result.getJSONArray("steps")
                for (i in 0 until steps.length()) {
                    val step = steps.getJSONObject(i)
                    if (step.optString("status") == "ok") step.optJSONObject("result")?.let { record(it) }
                }
            } else record(result)
        }

        private fun record(r: JSONObject) {
            if (CherryScopedLedgerRead.resolution(r) != "matched") return
            val item = r.getJSONArray("matches").getJSONObject(0)
            resolved.add(r.getString("kind") to item.getString("id"))
        }

        fun permits(action: JSONObject) = validAction(action) &&
            ("agent" to action.getString("agentId")) in resolved &&
            ("customer" to action.getString("customerId")) in resolved
    }

    suspend fun read(container: AppContainer, action: JSONObject): JSONObject {
        require(validAction(action))
        val agent = action.getString("agentId").toLong()
        val customer = action.getString("customerId").toLong()
        val start = LocalDate.parse(action.getString("start"))
        val end = LocalDate.parse(action.getString("end"))
        val session = (action.opt("session") as? String)?.let { DrawSession.valueOf(it) }
        return container.database.withTransaction {
            // Recheck both identities. A transfer must not reassign earlier entries.
            check(container.agents.get(agent) != null && container.customers.get(customer) != null)
            val rows = container.database.betDao().statementRatedRows(agent, customer, start, end)
                .filter { session == null || it.drawSession == session }
                .map {
                    check(it.customerId == customer && it.drawDate in start..end)
                    check(digit.matches(it.digit) && it.slotCount > 0)
                    StatementStake(it.customerId, it.drawDate, it.drawSession, it.digit,
                        it.payoutRate, it.amount, it.slotCount)
                }
            // Only the saved winners for draws with bets, never provisional results.
            val winners = mutableMapOf<Pair<LocalDate, DrawSession>, String>()
            for (key in rows.map { it.date to it.session }.distinct()) {
                val saved = container.database.winningNumberDao().get(key.first, key.second) ?: continue
                check(digit.matches(saved.digit))
                winners[key] = saved.digit
            }
            val totals = CustomerStatementCalculator.build(rows, winners, session).totals
            fun confirmed(value: Long): Any = if (totals.completedDraws == 0) JSONObject.NULL else value.toString()
            JSONObject().put("scope", scope).put("status", "ok").put("action", action)
                .put("observedAt", System.currentTimeMillis())
                .put("draws", totals.drawsWithBets).put("completed", totals.completedDraws)
                .put("pending", totals.awaitingDraws).put("stake", totals.totalBet.toString())
                .put("completedStake", totals.completedBet.toString())
                .put("winningStake", confirmed(totals.winningStake))
                .put("payout", confirmed(totals.payout))
                .put("customerWinLoss", confirmed(totals.customerWinLoss))
        }
    }
}
