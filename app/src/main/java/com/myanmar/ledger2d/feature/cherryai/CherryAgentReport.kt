package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.domain.AgentRatedStake
import com.myanmar.ledger2d.core.domain.AgentSavedCommission
import com.myanmar.ledger2d.core.domain.AgentStatementCalculator
import com.myanmar.ledger2d.core.domain.DeviceCalendar
import com.myanmar.ledger2d.core.domain.NetCommissionLedger
import com.myanmar.ledger2d.core.domain.StatementRange
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import org.json.JSONObject

/** v17 read only. Keep report totals separate from the confirmed rebate ledger. */
internal object CherryAgentReport {
    const val scope = "agent_report"
    private val keys = setOf("agentId","start","end","view")
    private val day = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
    private fun date(value: Any?): LocalDate? {
        if (value !is String || !day.matches(value) || value.startsWith("0000")) return null
        return runCatching { LocalDate.parse(value) }.getOrNull()
    }

    fun validAction(a: JSONObject,maxDays:Long=31L): Boolean {
        val fields = a.keys().asSequence().toSet()
        if (fields != keys && fields != keys + "session") return false
        if (a.has("session") && a.opt("session") !in setOf("MORNING","EVENING")) return false
        if (a.opt("view") !in setOf("REPORT","COMMISSION")) return false
        val id = a.opt("agentId") as? String ?: return false
        if (!id.matches(Regex("[1-9][0-9]{0,18}")) || id.toLongOrNull() == null) return false
        val start = date(a.opt("start")) ?: return false
        val end = date(a.opt("end")) ?: return false
        return end.toEpochDay() - start.toEpochDay() in 0L until maxDays
    }

    fun empty(r: JSONObject): Boolean? {
        if (r.optString("status") != "ok") return null
        return r.getInt(if (r.has("rows")) "rows" else "draws") == 0
    }

    suspend fun read(container: AppContainer, a: JSONObject): JSONObject {
        require(validAction(a))
        val agent = a.getString("agentId").toLong()
        val range = StatementRange(LocalDate.parse(a.getString("start")),LocalDate.parse(a.getString("end")))
        val session = (a.opt("session") as? String)?.let { DrawSession.valueOf(it) }
        val db = container.database
        return db.withTransaction {
            check(container.agents.get(agent) != null)
            val result = JSONObject().put("scope",scope).put("status","ok").put("action",a)
            if (a.getString("view") == "COMMISSION") {
                check(!range.end.isAfter(DeviceCalendar.today()))
                val source = db.customerCommissionRebateDao().agentCommissionRows(agent,range.start,range.end)
                val rows = NetCommissionLedger.select(source,range,agent,session)
                val totals = NetCommissionLedger.totals(rows)
                val confirmed = rows.count { it.savedRebate != null }
                result.put("rows",rows.size).put("confirmed",confirmed)
                    .put("orphans",rows.count { it.orphan }).put("conflicts",totals.conflicts)
                    .put("gross",totals.gross.toString())
                    .put("rebate",if (confirmed == 0) JSONObject.NULL else totals.rebate.toString())
                    .put("net",if (rows.isEmpty()) JSONObject.NULL else totals.net?.toString() ?: JSONObject.NULL)
            } else {
                val dao = db.betDao()
                val stakes = dao.agentStatementRatedRows(agent,range.start,range.end)
                    .filter { session == null || it.drawSession == session }.map {
                    check(it.agentId == agent && it.amount >= 0 && it.slotCount > 0 && it.payoutRate > 0)
                    AgentRatedStake(agent,it.customerId,it.drawDate,it.drawSession,it.digit,it.amount,it.payoutRate,it.slotCount)
                }
                val commissions = dao.agentStatementCommissionRows(agent,range.start,range.end)
                    .filter { session == null || it.drawSession == session }.map {
                    check(it.agentId == agent && it.commission >= 0)
                    AgentSavedCommission(agent,it.customerId,it.drawDate,it.drawSession,it.commission)
                }
                val draws = stakes.map { it.date to it.session }.toSet()
                check(draws == commissions.map { it.date to it.session }.toSet())
                val winners = mutableMapOf<Pair<LocalDate,DrawSession>,String>()
                for (key in draws) {
                    val winner = db.winningNumberDao().get(key.first,key.second) ?: continue
                    check(winner.digit.matches(Regex("[0-9]{2}")))
                    winners[key] = winner.digit
                }
                val report = AgentStatementCalculator.build(stakes,commissions,winners,session)
                val t = report.totals
                val (pay,receive) = AgentStatementCalculator.settlementByAgent(report.draws)
                fun known(value:Long): Any = if (t.completedDraws > 0) value.toString() else JSONObject.NULL
                result.put("draws",t.draws).put("completed",t.completedDraws).put("pending",t.pendingDraws)
                    .put("stake",t.totalStake.toString()).put("commission",t.savedNetCommission.toString())
                    .put("completedStake",t.completedStake.toString()).put("completedCommission",t.completedNetCommission.toString())
                    .put("payout",known(t.payout)).put("userReceives",known(receive)).put("userPays",known(pay))
            }
            result.put("observedAt",System.currentTimeMillis())
        }
    }
}
