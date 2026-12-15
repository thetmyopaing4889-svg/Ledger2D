package com.myanmar.cherry.knowledgeprobe

import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class BundleVerifierTest {
    private val root = File("src/main/assets/d2a-fixture")
    private fun read(name: String) = root.resolve(name).readBytes()
    private fun verify(identity: FixtureIdentity = BundleVerifier.expected,
        replacement: Map<String, ByteArray> = emptyMap()): Boolean =
        BundleVerifier.verify(identity) { ByteArrayInputStream(replacement[it] ?: read(it)) }
    private fun rejected(block: () -> Unit) {
        try { block(); fail("expected rejection") } catch (_: IllegalArgumentException) { }
    }
    @Test fun validFixture() { assertTrue(verify()) }
    @Test fun wrongBuild() = rejected { verify(BundleVerifier.expected.copy(build = 2206)) }
    @Test fun wrongCommit() = rejected { verify(BundleVerifier.expected.copy(commit = "0".repeat(40))) }
    @Test fun wrongVariant() = rejected { verify(BundleVerifier.expected.copy(variant = "release")) }
    @Test fun wrongKnowledgeRevision() = rejected { verify(BundleVerifier.expected.copy(knowledgeRevision = "new")) }
    @Test fun wrongSourceRevision() = rejected { verify(BundleVerifier.expected.copy(sourceRevision = "new")) }
    @Test fun changedManifest() = rejected { verify(replacement = mapOf("manifest.txt" to (read("manifest.txt") + 32.toByte()))) }
    @Test fun changedKnowledge() = rejected { verify(replacement = mapOf("knowledge.txt" to "other".toByteArray())) }
    @Test fun changedSource() = rejected { verify(replacement = mapOf("source.txt" to "other".toByteArray())) }
    @Test fun swappedEntries() = rejected { verify(replacement = mapOf("knowledge.txt" to read("source.txt"))) }
    @Test fun oversizedAsset() = rejected { verify(replacement = mapOf("knowledge.txt" to ByteArray(4097))) }
    @Test fun emptyAsset() = rejected { verify(replacement = mapOf("source.txt" to ByteArray(0))) }
    @Test fun identityFailureBeforeRead() {
        var reads = 0
        rejected { BundleVerifier.verify(BundleVerifier.expected.copy(build=0)) { reads++; error("unexpected") } }
        assertEquals(0, reads)
    }
    @Test fun fixedAssetNames() {
        val names = mutableListOf<String>()
        assertTrue(BundleVerifier.verify(BundleVerifier.expected) { names.add(it); ByteArrayInputStream(read(it)) })
        assertEquals(listOf("manifest.txt", "knowledge.txt", "source.txt"), names)
    }
    @Test fun missingAssetFailsClosed() {
        try {
            BundleVerifier.verify(BundleVerifier.expected) { if (it == "source.txt") throw java.io.FileNotFoundException(it); ByteArrayInputStream(read(it)) }
            fail("missing asset accepted")
        } catch (_: java.io.FileNotFoundException) { }
    }
}
