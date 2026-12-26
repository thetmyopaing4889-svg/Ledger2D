package com.myanmar.ledger2d.feature.cherryai

import org.junit.Assert.*
import org.junit.Test

class CherryAttemptHistoryTest {
    @Test fun lastTenReceiptsSurviveAnAutoRetryWithoutCrossAnnotating() {
        val history=CherryAttemptHistory()
        repeat(11){ history.record("attempt $it") }
        history.annotateLatest("DIRECTORY","pending")
        history.annotateLatest("DIRECTORY","ready")
        assertEquals(10,history.size)
        assertEquals("attempt 10\n\nLOCAL DIRECTORY ACTION\nready",history.latest)
        assertEquals("attempt 9",history.at(1))
        assertEquals("attempt 1",history.at(9))
        history.clear()
        assertEquals("",history.latest)
        assertEquals(0,history.size)
    }

    @Test fun knownCloudflareSamplesOnlyAndUnknownIsNotZero() {
        assertNull(estimateGemmaNeurons(emptyList()))
        assertEquals(775.425936,estimateGemmaNeurons(listOf(
            CherryTokens(80352,0,null),CherryTokens(0,1648,null)))!!,0.00001)
        assertEquals(0.0,estimateGemmaNeurons(listOf(CherryTokens(0,0,null)))!!,0.0)
    }
}
