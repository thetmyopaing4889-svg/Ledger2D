package com.myanmar.cherry.aicloudprobe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class PairedDeviceTest {
    private val credential = DeviceCredentials("a".repeat(64), "b".repeat(64))
    private val paired = PairedDevice("https://gateway.example", credential)

    @Test fun acceptsOnlyPairedOrigin() {
        assertEquals("https://gateway.example", paired.requireOrigin("https://gateway.example/"))
        for (candidate in listOf("https://different.example", "https://gateway.example:8443", "http://gateway.example")) {
            assertThrows(IllegalArgumentException::class.java) { paired.requireOrigin(candidate) }
        }
    }

    @Test fun noSecretsInToString() {
        assertFalse(credential.toString().contains(credential.credential))
        assertFalse(paired.toString().contains(credential.credential))
        assertFalse(paired.toString().contains(credential.deviceId))
    }
}
