package com.myanmar.cherry.aicloudprobe

import org.junit.Assert.assertEquals
import org.junit.Test

class QualityProfileTest {
    @Test fun explicitQualityProfilesMatchGatewayContract() {
        assertEquals(listOf(512, 2048, 4096, 8192), QualityProfile.entries.map { it.maxTokens })
        assertEquals(listOf("simple", "standard", "complex", "deep"), QualityProfile.entries.map { it.effort })
    }
}
