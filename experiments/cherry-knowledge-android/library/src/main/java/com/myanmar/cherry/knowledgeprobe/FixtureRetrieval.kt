package com.myanmar.cherry.knowledgeprobe

import android.content.res.AssetManager
import java.io.InputStream
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

internal enum class FixtureKind { KNOWLEDGE, SOURCE }
internal enum class Destination { LOCAL, CLOUDFLARE, GROQ }
internal data class FixtureGrant(val taskId: String, val identity: FixtureIdentity,
    val allowed: Set<FixtureKind>, val destination: Destination,
    val maxOps: Int = 6, val maxBytes: Int = 4096, val maxMs: Long = 5000)
internal data class FixtureMatch(val id: String, val kind: FixtureKind, val review: String = "synthetic-only")
internal data class FixtureEvidence(val taskId: String, val identity: FixtureIdentity,
    val id: String, val kind: FixtureKind, val startLine: Int, val endLine: Int,
    val text: String, val sha256: String, val evidenceOnly: Boolean = true,
    val review: String = "synthetic-only", val destination: Destination = Destination.LOCAL)

/** Not real corpus or installed APK attestation. The same verified bytes are retained for the task. */
internal class VerifiedFixture internal constructor(val identity: FixtureIdentity, texts: Map<FixtureKind, String>) {
    private val data = texts.toMap()
    internal fun text(kind: FixtureKind): String = data.getValue(kind)
}

internal object FixtureRetrieval {
    fun open(assets: AssetManager, identity: FixtureIdentity): VerifiedFixture =
        open(identity) { name -> assets.open("d2a-fixture/" + name) }
    internal fun open(identity: FixtureIdentity, reader: (String) -> InputStream): VerifiedFixture =
        BundleVerifier.load(identity, reader)
    // Only the trusted local caller constructs grants. Cloud is deliberately unavailable.
    fun task(bundle: VerifiedFixture, grant: FixtureGrant,
        clock: () -> Long = { android.os.SystemClock.elapsedRealtime() }): FixtureTask {
        require(grant.identity == bundle.identity && grant.identity == BundleVerifier.expected) { "identity_mismatch" }
        require(grant.taskId.matches(Regex("[a-z][a-z0-9-]{0,63}"))) { "task_id" }
        require(grant.destination == Destination.LOCAL) { "egress_denied" }
        require(grant.allowed.isNotEmpty()) { "scope_empty" }
        require(grant.maxOps in 1..20 && grant.maxBytes in 128..8192 && grant.maxMs in 1..90000) { "limits" }
        return FixtureTask(bundle, grant.copy(allowed = grant.allowed.toSet()), clock)
    }
}
internal class FixtureTask internal constructor(private val bundle: VerifiedFixture,
    private val grant: FixtureGrant, private val clock: () -> Long) {
    private val started = clock()
    private var last = started
    private var closed = false
    private var ops = 0
    private var used = 0
    private fun live() {
        require(!closed) { "canceled" }
        val now = clock()
        require(started >= 0 && now >= last) { "clock" }
        last = now
        require(now - started < grant.maxMs) { "deadline" }
    }
    private fun begin() { live(); require(ops < grant.maxOps) { "operation_limit" }; ops++ }
    // Conservative response accounting: UTF-8 text plus metadata allowance, not token billing.
    private fun consume(bytes: Int) { live(); require(bytes <= grant.maxBytes - used) { "payload_limit" }; used += bytes }
    private fun id(kind: FixtureKind) = when(kind) {
        FixtureKind.KNOWLEDGE -> "fixture-knowledge"
        FixtureKind.SOURCE -> "fixture-source"
    }
    private fun normalized(s: String) = Normalizer.normalize(s, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
    @Synchronized fun search(kind: FixtureKind, query: String): List<FixtureMatch> {
        begin()
        require(query.isNotBlank() && query.length <= 160) { "query" }
        val words = normalized(query).trim().split(Regex("\\s+"))
        require(words.size <= 12) { "query" }
        require(kind in grant.allowed) { "unavailable" }
        val alias = if(kind == FixtureKind.KNOWLEDGE) "ဗဟုသုတ" else "မူရင်းစာသား"
        val haystack = normalized(id(kind) + " " + alias + " " + bundle.text(kind))
        val matches = if(words.all { it in haystack }) listOf(FixtureMatch(id(kind), kind)) else emptyList()
        consume(128 + matches.size * 128)
        return matches
    }
    @Synchronized fun read(kind: FixtureKind, id: String, startLine: Int, lineCount: Int): FixtureEvidence {
        begin()
        require(kind in grant.allowed && id == id(kind)) { "unavailable" }
        require(startLine in 1..100000 && lineCount in 1..40) { "bounds" }
        val lines = bundle.text(kind).removeSuffix("\n").split('\n')
        val end = startLine + lineCount - 1
        require(end <= lines.size) { "bounds" }
        val text = lines.subList(startLine - 1, end).joinToString("\n")
        val bytes = text.toByteArray(Charsets.UTF_8)
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
        consume(512 + bytes.size)
        return FixtureEvidence(grant.taskId, bundle.identity, id, kind, startLine, end, text, hash)
    }
    @Synchronized fun cancel() { closed = true }
}
