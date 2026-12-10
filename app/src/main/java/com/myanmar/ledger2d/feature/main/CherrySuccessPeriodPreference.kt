package com.myanmar.ledger2d.feature.main

import org.junit.Assert.assertEquals
import org.junit.Test

class CherrySuccessPeriodPreferenceTest {
    @Test fun onlyBetterDataSupportedPeriodsAreAccepted() {
        assertEquals(10,CherrySuccessPeriodPreference.normalize(10))
        assertEquals(20,CherrySuccessPeriodPreference.normalize(20))
        assertEquals(10,CherrySuccessPeriodPreference.normalize(0))
        assertEquals(10,CherrySuccessPeriodPreference.normalize(15))
        assertEquals(10,CherrySuccessPeriodPreference.normalize(100))
    }
}
