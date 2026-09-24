package dev.kettle.runtime

import dev.kettle.runtime.support.SuspendFixture
import dev.kettle.runtime.support.classOf
import dev.kettle.runtime.support.primitiveClassOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.invoke.MethodHandle
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext

// SC3: each real CPS outcome gets its own dedicated test, against the compiled fixtures from 50-02.
class FutureContinuationOutcomesTest {
    private fun <T> await(future: scala.concurrent.Future<T>): T =
        scala.concurrent.Await.result(future, scala.concurrent.duration.Duration.apply(5, "s"))

    private fun <T> callFixture(
        handle: MethodHandle,
        vararg args: Any?,
    ): scala.concurrent.Future<T> = FutureContinuation.callSuspend<T> { c: Continuation<T> -> handle.invokeWithArguments(*args, c) }

    @Test
    fun `implements the real kotlin Continuation interface`() {
        assertTrue(classOf<Continuation<*>>().isAssignableFrom(classOf<FutureContinuation<*>>()))
        assertSame(EmptyCoroutineContext, FutureContinuation<Int>().context)
    }

    @Test
    fun `synchronous success completes before callSuspend returns`() {
        val handle = SuspendFixture.handle("syncSuccess", primitiveClassOf<Int>())
        val future = callFixture<Int>(handle, 41)
        assertTrue(future.isCompleted())
        val result: Int = await(future)
        assertEquals(42, result)
    }

    @Test
    fun `synchronous throw fails the future with the original exception`() {
        val handle = SuspendFixture.handle("syncThrow")
        val future = callFixture<Int>(handle)
        assertTrue(future.isCompleted())
        val thrown = assertThrows(classOf<IllegalStateException>()) { await(future) }
        assertEquals("boom", thrown.message)
    }

    @Test
    fun `suspension then success on another thread`() {
        val gate = CountDownLatch(1)
        val resumer = AtomicReference<Thread>()
        val handle =
            SuspendFixture.handle(
                "asyncSuccess",
                primitiveClassOf<Int>(),
                classOf<CountDownLatch>(),
                classOf<AtomicReference<*>>(),
            )
        val future = callFixture<Int>(handle, 42, gate, resumer)
        assertFalse(future.isCompleted())
        gate.countDown()
        val result = await(future)
        assertEquals(84, result)
        assertNotSame(Thread.currentThread(), resumer.get())
    }

    @Test
    fun `suspension then failure on another thread`() {
        val gate = CountDownLatch(1)
        val resumer = AtomicReference<Thread>()
        val handle =
            SuspendFixture.handle(
                "asyncFailure",
                classOf<CountDownLatch>(),
                classOf<AtomicReference<*>>(),
            )
        val future = callFixture<Int>(handle, gate, resumer)
        assertFalse(future.isCompleted())
        gate.countDown()
        val thrown = assertThrows(classOf<RuntimeException>()) { await(future) }
        assertEquals("async boom", thrown.message)
        assertNotSame(Thread.currentThread(), resumer.get())
    }
}
