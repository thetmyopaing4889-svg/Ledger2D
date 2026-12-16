package com.myanmar.ledger2d.feature.cherryai

import androidx.room.withTransaction
import com.myanmar.ledger2d.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

/** Exposes only typed aggregates through the existing repositories. No write path. */
internal class CherryNativeRead(private val container: AppContainer) {
    suspend fun directoryCount(scope: String): JSONObject = withContext(Dispatchers.IO) {
        require(scope in setOf("agents", "customers", "both"))
        fun unavailable() = JSONObject().put("scope", scope).put("status", "unavailable")
        try {
            withTimeout(5000) {
                // Snapshot the same registered agents/customers used by the app's directory.
                container.database.withTransaction {
                    val agents = container.agents.observeAll().first()
                    val result = JSONObject().put("scope", scope).put("status", "ok")
                    if (scope != "customers") result.put("agents", agents.size)
                    if (scope != "agents") {
                        var count = 0L
                        for (agent in agents) count += container.customers.getForAgent(agent.id).size
                        result.put("customers", count)
                    }
                    result
                }
            }
        } catch (_: TimeoutCancellationException) { unavailable() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { unavailable() }
    }
}
