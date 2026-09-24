package dev.kettle.runtime

import dev.kettle.runtime.fixture.SuspendFixtureKt
import dev.kettle.runtime.support.WarningCapture
import kotlin.Result
import kotlin.coroutines.Continuation
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicReference
import java.util.logging.Level
import scala.concurrent.duration.DurationInt

// SC4: the locked log-and-drop double-resumeWith policy, exercised deliberately.
class DoubleResumeWithTest:
    private def await[T](future: scala.concurrent.Future[T]): T =
        scala.concurrent.Await.result(future, 5.seconds)

    private def loggerName: String = classOf[FutureContinuation[?]].getName

    @Test
    def `a compiled callee resuming twice keeps the first outcome and logs once`(): Unit =
        val capture = new WarningCapture(loggerName)
        try
            val done = new CountDownLatch(1)
            val escaped = new AtomicReference[Throwable]()
            val future =
                FutureContinuation.callSuspend[Int] { c ?=>
                    SuspendFixtureKt
                        .resumesTwice(done, escaped, c.asInstanceOf[Continuation[Any]])
                        .asInstanceOf[Int | CoroutineSuspended]
                }
            assertTrue(done.await(5, SECONDS))
            assertNull(escaped.get())
            assertEquals(1, await(future))
            assertEquals(1, capture.records.size)
            assertEquals(Level.WARNING, capture.records(0).getLevel)
            assertTrue(capture.records(0).getMessage.contains("already completed"))
        finally capture.close()

    @Test
    def `success then failure from a background thread`(): Unit =
        val capture = new WarningCapture(loggerName)
        try
            val futureContinuation = new FutureContinuation[Int]()
            val continuation: Continuation[Int] = futureContinuation
            val uncaught = new AtomicReference[Throwable]()
            val thread = new Thread(() => {
                continuation.resumeWith(1)
                continuation.resumeWith(new Result.Failure(new RuntimeException("second")))
            })
            thread.setUncaughtExceptionHandler((_, e) => uncaught.set(e))
            thread.start()
            thread.join()
            assertNull(uncaught.get())
            assertEquals(1, await(futureContinuation.future))
            assertEquals(1, capture.records.size)
        finally capture.close()

    @Test
    def `failure then success keeps the failure`(): Unit =
        val capture = new WarningCapture(loggerName)
        try
            val futureContinuation = new FutureContinuation[Int]()
            val continuation: Continuation[Int] = futureContinuation
            val uncaught = new AtomicReference[Throwable]()
            val thread = new Thread(() => {
                continuation.resumeWith(new Result.Failure(new RuntimeException("first")))
                continuation.resumeWith(1)
            })
            thread.setUncaughtExceptionHandler((_, e) => uncaught.set(e))
            thread.start()
            thread.join()
            assertNull(uncaught.get())
            val thrown = assertThrows(classOf[RuntimeException], () => await(futureContinuation.future))
            assertEquals("first", thrown.getMessage)
            assertEquals(1, capture.records.size)
        finally capture.close()

    @Test
    def `resuming and also returning a value keeps the resumed value`(): Unit =
        val capture = new WarningCapture(loggerName)
        try
            val future =
                FutureContinuation.callSuspend[Int] { c ?=>
                    c.resumeWith(1)
                    2
                }
            assertEquals(1, await(future))
            assertEquals(1, capture.records.size)
        finally capture.close()

    @Test
    def `a single resume logs nothing`(): Unit =
        val capture = new WarningCapture(loggerName)
        try
            val futureContinuation = new FutureContinuation[Int]()
            val continuation: Continuation[Int] = futureContinuation
            continuation.resumeWith(1)
            assertEquals(1, await(futureContinuation.future))
            assertEquals(0, capture.records.size)
        finally capture.close()
