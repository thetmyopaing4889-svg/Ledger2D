package com.myanmar.cherry.knowledgeprobe

import android.content.res.AssetManager
import java.io.InputStream
import java.security.MessageDigest

/** Synthetic-only compatibility identity, never an attestation of installed product APK. */
internal data class FixtureIdentity(val build: Int, val commit: String, val variant: String,
    val knowledgeRevision: String, val sourceRevision: String)

internal object BundleVerifier {
    val expected = FixtureIdentity(2205, "4d17d85097f3f14f0f2f368e1b1e9076797b3255",
        "synthetic", "fixture-k1", "fixture-s1")
    private const val MANIFEST = "cc5d545e47870b2626349c433b79a12325d346167937a3dea6963e664ee0bf17"
    private const val MAX = 4096
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun bounded(input: InputStream): ByteArray = input.use {
        val buffer = ByteArray(MAX + 1)
        var n = 0
        while (n < buffer.size) {
            val count = it.read(buffer, n, buffer.size - n)
            if (count < 0) break
            require(count > 0) { "invalid_stream" }
            n += count
        }
        require(n in 1..MAX) { "asset_size" }
        buffer.copyOf(n)
    }

    /** Internal, fixed fixture paths only. No model-supplied path, data or network. */
    fun verify(assets: AssetManager, identity: FixtureIdentity): Boolean =
        verify(identity) { name -> assets.open("d2a-fixture/" + name) }

    internal fun verify(identity: FixtureIdentity, open: (String) -> InputStream): Boolean {
        load(identity, open)
        return true
    }

    // Capture the verified bytes in one pass; never verify then reopen mutable assets.
    internal fun load(identity: FixtureIdentity, open: (String) -> InputStream): VerifiedFixture {
        require(identity == expected) { "identity_mismatch" }
        val manifest = bounded(open("manifest.txt"))
        require(sha(manifest) == MANIFEST) { "manifest_mismatch" }
        val lines = manifest.toString(Charsets.UTF_8).split('\n')
        require(lines.size == 9 && lines.last().isEmpty()) { "manifest_shape" }
        require(lines.take(6) == listOf("schema=d2a-android-fixture-v1",
            "build=${identity.build}", "commit=${identity.commit}", "variant=${identity.variant}",
            "knowledgeRevision=${identity.knowledgeRevision}", "sourceRevision=${identity.sourceRevision}")) { "manifest_identity" }
        // Fixed fields at indexes 6 and 7; final newline at index 8.
        return VerifiedFixture(identity, verifyEntries(lines, open))
    }

    private fun verifyEntries(lines: List<String>, open: (String) -> InputStream): Map<FixtureKind, String> {
        val result = mutableMapOf<FixtureKind, String>()
        for ((index, name) in listOf("knowledge", "source").withIndex()) {
            val line = lines[6 + index]
            require(line.startsWith("$name=")) { "entry_shape" }
            val hash = line.substringAfter('=')
            require(hash.matches(Regex("[a-f0-9]{64}"))) { "entry_hash_shape" }
            val bytes = bounded(open("$name.txt"))
            require(sha(bytes) == hash) { "entry_mismatch" }
            val text = bytes.toString(Charsets.UTF_8)
            require(text.toByteArray(Charsets.UTF_8).contentEquals(bytes)) { "invalid_utf8" }
            result[FixtureKind.entries[index]] = text
        }
        return result.toMap()
    }
}
