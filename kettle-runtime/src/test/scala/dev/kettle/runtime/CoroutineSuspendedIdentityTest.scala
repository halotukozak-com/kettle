package dev.kettle.runtime

import dev.kettle.runtime.fixture.SuspendFixtureKt
import dev.kettle.runtime.support.DiscardingContinuation
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference

// SC2's reference-identity regression: the bound sentinel must be the REAL singleton, reached the real
// way, and matched by identity only.
class CoroutineSuspendedIdentityTest:
    @Test
    def `sentinel is stable across reads`(): Unit =
        val first = CoroutineSuspended.instance
        val second = CoroutineSuspended.instance
        assertSame(first, second)

    @Test
    def `a genuinely suspending compiled function returns the bound sentinel`(): Unit =
        val gate = new CountDownLatch(1)
        val resumer = new AtomicReference[Thread]()
        val result = SuspendFixtureKt.asyncSuccess(1, gate, resumer, DiscardingContinuation)
        assertSame(CoroutineSuspended.instance, result)
        assertTrue(CoroutineSuspended.unapply(result))
        gate.countDown()

    @Test
    def `a synchronously completing compiled function does not return the sentinel`(): Unit =
        val result = SuspendFixtureKt.syncSuccess(41, DiscardingContinuation)
        // Boxed Int equality, not reference identity: the compiled call's own boxing is not guaranteed to
        // reuse the same Integer instance as a Kotlin-side literal.
        assertEquals(42, result)
        assertFalse(CoroutineSuspended.unapply(result))

    @Test
    def `matching uses reference identity, not equals`(): Unit =
        object alwaysEqual:
            override def equals(other: Any): Boolean = true
            override def hashCode(): Int = 0
        assertFalse(CoroutineSuspended.unapply(alwaysEqual))
        assertFalse(CoroutineSuspended.unapply("COROUTINE_SUSPENDED"))
        assertFalse(CoroutineSuspended.unapply(null))
