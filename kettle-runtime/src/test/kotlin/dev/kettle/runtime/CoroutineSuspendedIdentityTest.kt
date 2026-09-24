package dev.kettle.runtime

// Kotlin compiles this property read to `invokestatic IntrinsicsKt.getCOROUTINE_SUSPENDED`, the literal
// accessor 49-VERDICT.md's SC2 names -- Task 2 proves this from this test's own bytecode.
import dev.kettle.runtime.support.DiscardingContinuation
import dev.kettle.runtime.support.ScalaSentinel
import dev.kettle.runtime.support.SuspendFixture
import dev.kettle.runtime.support.classOf
import dev.kettle.runtime.support.primitiveClassOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED

// SC2's reference-identity regression: the bound sentinel must be the REAL singleton, reached the real
// way, and matched by identity only.
class CoroutineSuspendedIdentityTest {
    @Test
    fun `sentinel is the object IntrinsicsKt getCOROUTINE_SUSPENDED returns`() {
        assertSame(COROUTINE_SUSPENDED, ScalaSentinel.instance)
    }

    @Test
    fun `sentinel is stable across reads`() {
        val first = ScalaSentinel.instance
        val second = ScalaSentinel.instance
        assertSame(first, second)
    }

    @Test
    fun `a genuinely suspending compiled function returns the bound sentinel`() {
        val gate = CountDownLatch(1)
        val resumer = AtomicReference<Thread>()
        val result =
            SuspendFixture
                .handle(
                    "asyncSuccess",
                    primitiveClassOf<Int>(),
                    classOf<CountDownLatch>(),
                    classOf<AtomicReference<*>>(),
                ).invokeWithArguments(1, gate, resumer, DiscardingContinuation)
        assertSame(ScalaSentinel.instance, result)
        assertTrue(ScalaSentinel.matches(result))
        gate.countDown()
    }

    @Test
    fun `a synchronously completing compiled function does not return the sentinel`() {
        val result =
            SuspendFixture
                .handle("syncSuccess", primitiveClassOf<Int>())
                .invokeWithArguments(41, DiscardingContinuation)
        // Boxed Int equality, not reference identity: the MethodHandle's own boxing is not guaranteed to
        // reuse the same Integer instance as a Kotlin-side literal.
        assertEquals(42, result)
        assertFalse(ScalaSentinel.matches(result))
    }

    @Test
    fun `matching uses reference identity, not equals`() {
        val alwaysEqual = object {
            override fun equals(other: Any?) = true

            override fun hashCode() = 0
        }
        assertFalse(ScalaSentinel.matches(alwaysEqual))
        assertFalse(ScalaSentinel.matches("COROUTINE_SUSPENDED"))
        assertFalse(ScalaSentinel.matches(null))
    }
}
