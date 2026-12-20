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

    fun validAction(a: JSONObject,maxDays:Long=31L): Boolean {
        val keys = a.keys().asSequence().toSet()
        if (keys != required && keys != required + "session") return false
        if (a.has("session") && a.opt("session") !in setOf("MORNING", "EVENING")) return false
        for (key in listOf("agentId", "customerId")) {
            val value = a.opt(key) as? String ?: return false
            if (!id.matches(value) || value.toLongOrNull() == null) return false
        }
        val start = date(a.opt("start")) ?: return false
        val end = date(a.opt("end")) ?: return false
        return end.toEpochDay() - start.toEpochDay() in 0L until maxDays
    }

    /** Per request only. Current parent membership is never evidence of the requested agent. */
    class Identities(private val refresh: Boolean = false) {
        private val resolved = mutableSetOf<Pair<String, String>>()

        // v16 mirrors currentMatches on the Gateway. A blocked step never ran.
        fun observe(result: JSONObject, action: JSONObject? = null) {
            val ok = result.optString("status") == "ok"
            when (result.optString("scope")) {
                CherryCompoundRead.scope -> {
                    val plan = action?.optJSONArray("steps")
                    if (!ok) {
                        if (refresh && plan != null) for (i in 0 until plan.length()) {
                            val step = plan.getJSONObject(i)
                            if (step.optString("tool") in setOf("read_directory_identity","read_session_summary"))
                                forget(step.getJSONObject("args").getString("kind"))
                        }
                        return
                    }
                    val steps = result.getJSONArray("steps")
                    for (i in 0 until steps.length()) {
                        val step = steps.getJSONObject(i)
                        if (step.optString("status") == "blocked") continue
                        val args = plan?.optJSONObject(i)?.optJSONObject("args")
                        step.optJSONObject("result")?.let { record(it, args) }
                    }
                }
                CherryAgentReport.scope -> if (refresh && !ok && action != null) {
                    resolved.remove("agent" to action.getString("agentId"))
                }
                CherryCustomerStatement.scope -> if (refresh && !ok && action != null) {
                    resolved.remove("agent" to action.getString("agentId"))
                    resolved.remove("customer" to action.getString("customerId"))
                }
                else -> record(result, action)
            }
        }

        private fun forget(kind: String) {
            resolved.removeAll { it.first == kind }
        }

        private fun record(r: JSONObject, args: JSONObject?) {
            if (r.optString("scope") !in CherryScopedLedgerRead.scopes) return
            val kind = (r.opt("kind") ?: args?.opt("kind")) as? String ?: return
            if (CherryScopedLedgerRead.resolution(r) != "matched") {
                if (refresh) forget(kind)
                return
            }
            val item = r.getJSONArray("matches").getJSONObject(0)
            resolved.add(kind to item.getString("id"))
        }

        fun permitsAgent(id:String)=("agent" to id) in resolved

        fun permitsReport(action: JSONObject) = CherryAgentReport.validAction(action) &&
            ("agent" to action.getString("agentId")) in resolved

        fun permits(action: JSONObject,maxDays:Long=31L) = validAction(action,maxDays) &&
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
