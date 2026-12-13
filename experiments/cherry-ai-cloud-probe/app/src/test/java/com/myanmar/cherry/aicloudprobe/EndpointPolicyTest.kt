package com.myanmar.cherry.aicloudprobe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EndpointPolicyTest {
    @Test fun normalizesHttpsOriginAndTrailingSlash() {
        assertEquals("https://example.workers.dev", EndpointPolicy.normalize(" https://example.workers.dev/ "))
    }

    @Test fun keepsExplicitHttpsPort() {
        assertEquals("https://gateway.example:8443", EndpointPolicy.normalize("https://gateway.example:8443"))
    }

    @Test fun rejectsHttpAndNonHttpsSchemes() {
        assertThrows(IllegalArgumentException::class.java) { EndpointPolicy.normalize("http://example.com") }
        assertThrows(IllegalArgumentException::class.java) { EndpointPolicy.normalize("file:///tmp/a") }
    }

    @Test fun rejectsUserInfoPathQueryAndFragment() {
        listOf(
            "https://user:pass@example.com",
            "https://example.com/v1",
            "https://example.com?token=x",
            "https://example.com#fragment"
        ).forEach { value ->
            assertThrows(IllegalArgumentException::class.java) { EndpointPolicy.normalize(value) }
        }
    }

    @Test fun rejectsInvalidHostAndPort() {
        assertThrows(IllegalArgumentException::class.java) { EndpointPolicy.normalize("https:///missing-host") }
        assertThrows(IllegalArgumentException::class.java) { EndpointPolicy.normalize("https://example.com:99999") }
    }
}
