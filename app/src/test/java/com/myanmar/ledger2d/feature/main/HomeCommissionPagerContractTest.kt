package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class HomeCommissionPagerContractTest {
    private val source = File("src/main/java/com/myanmar/ledger2d/feature/main/HomeCommissionCard.kt").readText()

    @Test fun bothPagesShareFrameAndNoAutomaticAdvance() {
        assertTrue(source.contains("HorizontalPager("))
        assertTrue(source.contains("beyondViewportPageCount = 1"))
        assertTrue(source.contains("HomeCommissionPage(values, page == 1, page == 1 && net == null, sharedWide, isClosed)"))
        assertTrue(source.contains("Box(Modifier.size(20.dp).semantics"))
        assertFalse(source.contains("delay("))
        assertFalse(source.contains("animateScrollToPage("))
        assertTrue(source.contains("maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f"))
    }

    @Test fun homeModeIsCollectedAsLifecycleAwareComposeState() {
        assertTrue(source.contains("vm.homeCommissionNetMode.collectAsStateWithLifecycle()"))
        assertFalse(source.contains("vm.homeCommissionNetMode.value"))
    }

    @Test fun settledPageDeterminesDetailsAndInvalidMoneyIsNotShownAsZero() {
        assertTrue(source.contains("snapshotFlow { pagerState.settledPage }"))
        assertTrue(source.contains("if (page != previous)"))
        assertTrue(source.contains("latestSelect(pagerState.settledPage == 1)"))
        assertTrue(source.contains("enabled = !pagerState.isScrollInProgress"))
        assertTrue(source.contains("HomeNetCommissionOverview(null, null, null, null)"))
        assertTrue(source.contains("if (shownToDate == null) unavailable"))
        assertTrue(source.contains("amount?.cardAmount() ?: unavailable"))
    }
}
