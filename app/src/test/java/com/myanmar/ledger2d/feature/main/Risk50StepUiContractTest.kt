package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Risk50StepUiContractTest {
    @Test fun bothPresentersUseTheSame50StepEngineAndCopyItsAmounts() {
        for (name in listOf("CustomerRiskReviewResults.kt", "CustomerRiskAnalysisScreen.kt")) {
            val source = File("src/main/java/com/myanmar/ledger2d/feature/main/" + name).readText()
            assertEquals(2, source.split("CustomerRiskPlanner(hedgeStep = 50L)").size - 1)
            assertTrue(source.contains("plan.hedges.joinToString"))
            assertTrue(source.contains("plan.upstreamTotal"))
            assertTrue(source.contains("plan.keptCash"))
            assertTrue(source.contains("plan.worstLoss"))
        }
    }
}
