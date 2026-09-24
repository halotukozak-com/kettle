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
import scala.util.Using

// SC4: the locked log-and-drop double-resumeWith policy, exercised deliberately.
class DoubleResumeWithTest:
    private def await[T](future: scala.concurrent.Future[T]): T =
        scala.concurrent.Await.result(future, 5.seconds)

    private def loggerName: String = classOf[FutureContinuation[?]].getName

    @Test
    def `a compiled callee resuming twice keeps the first outcome and logs once`(): Unit = Using.resource(new WarningCapture(loggerName)) { capture =>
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
            assertEquals(Level.WARNING, capture.records.head.getLevel)
            assertTrue(capture.records.head.getMessage.contains("already completed"))
        }

    @Test
    def `success then failure from a background thread`(): Unit = Using.resource(new WarningCapture(loggerName)) { capture =>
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
        }

    @Test
    def `failure then success keeps the failure`(): Unit = Using.resource(new WarningCapture(loggerName)) { capture =>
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
        }

    @Test
    def `resuming and also returning a value keeps the resumed value`(): Unit = Using.resource(new WarningCapture(loggerName)) { capture =>
            val future =
                FutureContinuation.callSuspend[Int] { c ?=>
                    c.resumeWith(1)
                    2
                }
            assertEquals(1, await(future))
            assertEquals(1, capture.records.size)
        }

    @Test
    def `a single resume logs nothing`(): Unit = Using.resource(new WarningCapture(loggerName)) { capture =>
            val futureContinuation = new FutureContinuation[Int]()
            val continuation: Continuation[Int] = futureContinuation
            continuation.resumeWith(1)
            assertEquals(1, await(futureContinuation.future))
            assertEquals(0, capture.records.size)
        }
