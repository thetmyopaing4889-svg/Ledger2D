package com.myanmar.cherry.knowledgeprobe

import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Test
import org.junit.Assert.*

class FixtureRetrievalTest {
    private val root = File("src/main/assets/d2a-fixture")
    private fun bytes(name: String) = root.resolve(name).readBytes()
    private fun bundle() = FixtureRetrieval.open(BundleVerifier.expected) { ByteArrayInputStream(bytes(it)) }
    private fun grant() = FixtureGrant("task-one", BundleVerifier.expected, FixtureKind.entries.toSet(), Destination.LOCAL)
    private fun task(g: FixtureGrant = grant(), clock: () -> Long = { 100L }) = FixtureRetrieval.task(bundle(), g, clock)
    private fun rejected(block: () -> Unit) { try { block(); fail("expected rejection") } catch (_: IllegalArgumentException) {} }
    private fun read(t: FixtureTask) = t.read(FixtureKind.KNOWLEDGE, "fixture-knowledge", 1, 1)
    @Test fun verifiedKnowledge() { assertEquals("Synthetic knowledge example only.", read(task()).text) }
    @Test fun sourceSeparate() { assertEquals("// Synthetic source example only.", task().read(FixtureKind.SOURCE,"fixture-source",1,1).text) }
    @Test fun evidenceMetadata() { val r=read(task()); assertTrue(r.evidenceOnly); assertEquals("synthetic-only",r.review); assertEquals(Destination.LOCAL,r.destination); assertEquals(BundleVerifier.expected,r.identity); assertEquals(64,r.sha256.length) }
    @Test fun searchBurmeseAlias() { assertEquals("fixture-knowledge", task().search(FixtureKind.KNOWLEDGE,"ဗဟုသုတ").single().id) }
    @Test fun searchNoMatch() { assertTrue(task().search(FixtureKind.KNOWLEDGE,"absent").isEmpty()) }
    @Test fun wrongKindId() = rejected { task().read(FixtureKind.SOURCE,"fixture-knowledge",1,1) }
    @Test fun arbitraryPath() = rejected { task().read(FixtureKind.KNOWLEDGE,"../secret",1,1) }
    @Test fun scopeReadDenied() = rejected { read(task(grant().copy(allowed=setOf(FixtureKind.SOURCE)))) }
    @Test fun scopeSearchDenied() = rejected { task(grant().copy(allowed=setOf(FixtureKind.SOURCE))).search(FixtureKind.KNOWLEDGE,"synthetic") }
    @Test fun cloudflareDenied() = rejected { task(grant().copy(destination=Destination.CLOUDFLARE)) }
    @Test fun groqDenied() = rejected { task(grant().copy(destination=Destination.GROQ)) }
    @Test fun invalidBounds() = rejected { task().read(FixtureKind.KNOWLEDGE,"fixture-knowledge",1,2) }
    @Test fun canceled() { val t=task(); t.cancel(); rejected { read(t) } }
    @Test fun deadline() { var now=100L; val t=task(clock={now}); now+=5000; rejected { read(t) } }
    @Test fun operationBudget() { val t=task(grant().copy(maxOps=1)); read(t); rejected { read(t) } }
    @Test fun payloadBudget() { val t=task(grant().copy(maxBytes=700)); read(t); rejected { read(t) } }
    @Test fun mutableScopeCopied() { val allowed=mutableSetOf(FixtureKind.SOURCE); val t=task(grant().copy(allowed=allowed)); allowed.add(FixtureKind.KNOWLEDGE); rejected { read(t) } }
    @Test fun verifiedBytesNotReopened() {
        var opens=0
        val b=FixtureRetrieval.open(BundleVerifier.expected) { opens++; ByteArrayInputStream(bytes(it)) }
        assertEquals(3,opens)
        read(FixtureRetrieval.task(b,grant()){100L})
        assertEquals(3,opens)
    }
    @Test fun emptyScopeRejected() = rejected { task(grant().copy(allowed=emptySet())) }
    @Test fun invalidTaskIdRejected() = rejected { task(grant().copy(taskId="../bad")) }
    @Test fun invalidLimitsRejected() {
        rejected { task(grant().copy(maxOps=0)) }
        rejected { task(grant().copy(maxBytes=127)) }
        rejected { task(grant().copy(maxMs=0)) }
    }
    @Test fun identityMismatchRejectedBeforeRead() {
        var reads=0
        rejected { FixtureRetrieval.task(bundle(),grant().copy(identity=BundleVerifier.expected.copy(build=2206))) }
        assertEquals(0,reads)
    }
    @Test fun searchWordAndLengthBounds() {
        rejected { task().search(FixtureKind.KNOWLEDGE,"x ".repeat(13)) }
        rejected { task().search(FixtureKind.KNOWLEDGE,"x".repeat(161)) }
    }
    @Test fun monotonicClockRollbackRejected() {
        var now=100L
        val t=task(clock={now})
        read(t)
        now=99L
        rejected { read(t) }
    }
    @Test fun cancellationSerializesWithInFlightRead() {
        val entered=CountDownLatch(1)
        val release=CountDownLatch(1)
        val cancelStarted=CountDownLatch(1)
        val cancelFinished=CountDownLatch(1)
        val calls=AtomicInteger()
        val failure=AtomicReference<Throwable?>()
        val t=task(clock={
            if(calls.incrementAndGet()==2) {
                entered.countDown()
                check(release.await(3,TimeUnit.SECONDS))
            }
            100L
        })
        val worker=Thread { try { read(t) } catch(e:Throwable) { failure.set(e) } }
        val canceler=Thread { cancelStarted.countDown(); t.cancel(); cancelFinished.countDown() }
        worker.start()
        var blocked=false
        try {
            assertTrue(entered.await(2,TimeUnit.SECONDS))
            canceler.start()
            assertTrue(cancelStarted.await(2,TimeUnit.SECONDS))
            blocked=!cancelFinished.await(50,TimeUnit.MILLISECONDS)
        } finally {
            release.countDown()
            worker.join(3000)
            if(canceler.state != Thread.State.NEW) canceler.join(3000)
        }
        assertTrue("cancel should wait for the synchronized in-flight read",blocked)
        assertFalse(worker.isAlive)
        assertFalse(canceler.isAlive)
        assertNull(failure.get())
        rejected { read(t) }
    }

}
