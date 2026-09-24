package dev.kettle.runtime

import dev.kettle.runtime.support.SuspendFixture
import dev.kettle.runtime.support.WarningCapture
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.invoke.MethodHandle
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicReference
import java.util.logging.Level
import kotlin.coroutines.Continuation

// SC4: the locked log-and-drop double-resumeWith policy, exercised deliberately.
class DoubleResumeWithTest {
    private fun <T> await(future: scala.concurrent.Future<T>): T =
        scala.concurrent.Await.result(future, scala.concurrent.duration.Duration.apply(5, "s"))

    private fun <T> callFixture(
        handle: MethodHandle,
        vararg args: Any?,
    ): scala.concurrent.Future<T> = FutureContinuation.callSuspend<T> { c: Continuation<T> -> handle.invokeWithArguments(*args, c) }

    @Test
    fun `a compiled callee resuming twice keeps the first outcome and logs once`() {
        WarningCapture().use { capture ->
            val done = CountDownLatch(1)
            val escaped = AtomicReference<Throwable?>()
            val handle =
                SuspendFixture.handle(
                    "resumesTwice",
                    CountDownLatch::class.java,
                    AtomicReference::class.java,
                )
            val future = callFixture<Int>(handle, done, escaped)
            assertTrue(done.await(5, SECONDS))
            assertNull(escaped.get())
            assertEquals(1, await(future))
            assertEquals(1, capture.records.size)
            assertEquals(Level.WARNING, capture.records[0].level)
            assertTrue(capture.records[0].message.contains("already completed"))
        }
    }

    @Test
    fun `success then failure from a background thread`() {
        WarningCapture().use { capture ->
            val futureContinuation = FutureContinuation<Int>()
            val continuation: Continuation<Int> = futureContinuation
            val uncaught = AtomicReference<Throwable?>()
            val thread =
                Thread {
                    continuation.resumeWith(Result.success(1))
                    continuation.resumeWith(Result.failure(RuntimeException("second")))
                }
            thread.setUncaughtExceptionHandler { _, e -> uncaught.set(e) }
            thread.start()
            thread.join()
            assertNull(uncaught.get())
            assertEquals(1, await(futureContinuation.future()))
            assertEquals(1, capture.records.size)
        }
    }

    @Test
    fun `failure then success keeps the failure`() {
        WarningCapture().use { capture ->
            val futureContinuation = FutureContinuation<Int>()
            val continuation: Continuation<Int> = futureContinuation
            val uncaught = AtomicReference<Throwable?>()
            val thread =
                Thread {
                    continuation.resumeWith(Result.failure(RuntimeException("first")))
                    continuation.resumeWith(Result.success(1))
                }
            thread.setUncaughtExceptionHandler { _, e -> uncaught.set(e) }
            thread.start()
            thread.join()
            assertNull(uncaught.get())
            val thrown = assertThrows(RuntimeException::class.java) { await(futureContinuation.future()) }
            assertEquals("first", thrown.message)
            assertEquals(1, capture.records.size)
        }
    }

    @Test
    fun `resuming and also returning a value keeps the resumed value`() {
        WarningCapture().use { capture ->
            val future =
                assertDoesNotThrow {
                    FutureContinuation.callSuspend<Int> { c: Continuation<Int> ->
                        c.resumeWith(Result.success(1))
                        2
                    }
                }
            assertEquals(1, await(future))
            assertEquals(1, capture.records.size)
        }
    }

    @Test
    fun `a single resume logs nothing`() {
        WarningCapture().use { capture ->
            val futureContinuation = FutureContinuation<Int>()
            val continuation: Continuation<Int> = futureContinuation
            continuation.resumeWith(Result.success(1))
            assertEquals(1, await(futureContinuation.future()))
            assertEquals(0, capture.records.size)
        }
    }
}
