package com.myanmar.ledger2d.feature.main

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WinningNumberFormPolicyTest {
    @Test fun viewRouteCanReenterFormAfterReturningToFormState() {
        assertTrue(shouldShowWinningNumberForm(showForm = true, resultView = ""))
    }

    @Test fun resultViewRemainsVisibleUntilEntryIsRequested() {
        assertFalse(shouldShowWinningNumberForm(showForm = true, resultView = "daily"))
        assertFalse(shouldShowWinningNumberForm(showForm = false, resultView = ""))
    }

    @Test fun inputRouteShowsItsInitialForm() {
        assertTrue(shouldShowWinningNumberForm(showForm = true, resultView = ""))
    }
}
