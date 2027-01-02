package com.myanmar.ledger2d.feature.cherryai

import org.junit.Assert.*
import org.junit.Test

class CherryProfileComparisonTest {
    @Test fun needsSingleAcceptedProfileAndSuccessfulTurn() {
        for ((view,role) in listOf("AGENT_PROFILE" to false, "CUSTOMER_PROFILE" to true)) {
            val comparison=CherryProfileComparison()
            comparison.checked(view)
            assertNull(comparison.role("complete"))
            comparison.accepted(true)
            for (state in listOf("blocked","canceled","failed")) assertNull(comparison.role(state))
            assertEquals(role,comparison.role("complete"))
            comparison.checked(view)
            comparison.accepted(true)
            assertNull(comparison.role("complete"))
        }
    }
    @Test fun unavailableOrOtherReadCannotSupplyAProfile() {
        val c=CherryProfileComparison()
        c.checked("CUSTOMER_PROFILE")
        c.accepted(false)
        c.checked("TOTALS")
        c.accepted(true)
        assertNull(c.role("complete"))
    }
    @Test fun delayedDiagnosticCannotFollowNewerChatOrReplaceOwnerAction() {
        val history=CherryAttemptHistory()
        val key=history.record("first")
        history.localComparison(key,"pending")
        history.annotateLatest("DIRECTORY","confirmed")
        history.record("second")
        history.localComparison(key,"match")
        assertEquals("second",history.latest)
        assertTrue(history.at(1).contains("confirmed"))
        assertTrue(history.at(1).endsWith("match"))
        assertFalse(history.at(1).contains("pending"))
        history.clear()
        history.record("fresh")
        history.localComparison(key,"stale")
        assertEquals("fresh",history.latest)
        val old=history.record("old")
        repeat(10){history.record("new")}
        history.localComparison(old,"expired")
        repeat(10){assertEquals("new",history.at(it))}
    }
}
