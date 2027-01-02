package com.myanmar.ledger2d.feature.cherryai

/** Per-turn metadata only. Never guess which of multiple profiles the user meant. */
internal class CherryProfileComparison {
    private var pending: Boolean? = null
    private var accepted: Boolean? = null
    private var profiles = 0
    fun checked(view: String) {
        pending = when (view) {
            "AGENT_PROFILE" -> false
            "CUSTOMER_PROFILE" -> true
            else -> null
        }
        if (pending != null) profiles++
    }
    fun accepted(ok: Boolean) {
        if (pending != null && ok) accepted = pending
        pending = null
    }
    fun role(terminal: String): Boolean? =
        accepted.takeIf { terminal == "complete" && profiles == 1 && pending == null }
}
