package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.core.repository.DirectDraftState
import com.myanmar.ledger2d.core.repository.DirectEntryDraft
import org.junit.Assert.*
import org.junit.Test

class DirectPremiumInputBoxPolicyTest {
    @Test fun statusFollowsStableIdAndBlankIsNeutral(){
        assertEquals(DirectDraftState.UNCHECKED,directTabState("",DirectDraftState.INVALID))
        assertEquals(DirectDraftState.UNCHECKED,directTabState("dummy",null))
        DirectDraftState.entries.forEach{assertEquals(it,directTabState("dummy",it))}
        val rows=listOf(DirectEntryDraft("a","dummy"),DirectEntryDraft("b","dummy"))
        val states=mapOf("b" to DirectDraftState.CLOSED,"a" to DirectDraftState.VALID)
        assertEquals(directTabCounts(rows,states),directTabCounts(rows.reversed(),states))
        assertEquals(1,directTabCounts(rows,states)[DirectDraftState.CLOSED])
    }
    @Test fun summaryIncludesOffscreenEntriesAndAllTwoHundredDrafts(){
        val rows=(1..200).map{DirectEntryDraft("draft_$it","dummy")}
        val states=mapOf("draft_180" to DirectDraftState.INVALID,"draft_199" to DirectDraftState.OVER_LIMIT,
            "draft_200" to DirectDraftState.CLOSED)
        val counts=directTabCounts(rows,states)
        assertEquals(200,counts.values.sum())
        assertEquals(197,counts[DirectDraftState.UNCHECKED])
        assertEquals(1,counts[DirectDraftState.CLOSED])
        assertEquals(1,counts[DirectDraftState.INVALID])
        assertEquals(1,counts[DirectDraftState.OVER_LIMIT])
    }
}
