package com.myanmar.cherry.aicloudprobe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QualityProfileTest {
    @Test fun explicitQualityProfilesMatchGatewayContract() {
        val diagnostics = QualityProfile.entries.filter { it.requestVersion == 1 }
        assertEquals(listOf(512, 2048, 4096, 8192), diagnostics.map { it.maxTokens })
        assertEquals(listOf("simple", "standard", "complex", "deep"), diagnostics.map { it.effort })
    }
    @Test fun autoUsesSeparateRequestVersionWithoutClientQualityFields() {
        assertEquals(2, QualityProfile.AUTO.requestVersion)
        assertNull(QualityProfile.AUTO.maxTokens)
        assertNull(QualityProfile.AUTO.effort)
    }
}
