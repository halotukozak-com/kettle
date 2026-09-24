package dev.kettle.runtime

import dev.kettle.runtime.fixture.SuspendFixtureKt
import kotlin.coroutines.{Continuation, EmptyCoroutineContext}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import scala.concurrent.duration.DurationInt

// SC3: each real CPS outcome gets its own dedicated test, against the compiled fixtures from 50-02.
class FutureContinuationOutcomesTest:
    private def await[T](future: scala.concurrent.Future[T]): T =
        scala.concurrent.Await.result(future, 5.seconds)

    @Test
    def `implements the real kotlin Continuation interface`(): Unit =
        assertTrue(classOf[Continuation[?]].isAssignableFrom(classOf[FutureContinuation[?]]))
        assertSame(EmptyCoroutineContext.INSTANCE, new FutureContinuation[Int]().getContext)

    @Test
    def `synchronous success completes before callSuspend returns`(): Unit =
        val future =
            FutureContinuation.callSuspend[Int] { c ?=>
                SuspendFixtureKt.syncSuccess(41, c.asInstanceOf[Continuation[Any]]).asInstanceOf[Int | CoroutineSuspended]
            }
        assertTrue(future.isCompleted)
        val result: Int = await(future)
        assertEquals(42, result)

    @Test
    def `synchronous throw fails the future with the original exception`(): Unit =
        val future =
            FutureContinuation.callSuspend[Int] { c ?=>
                SuspendFixtureKt.syncThrow(c.asInstanceOf[Continuation[Any]]).asInstanceOf[Int | CoroutineSuspended]
            }
        assertTrue(future.isCompleted)
        val thrown = assertThrows(classOf[IllegalStateException], () => await(future))
        assertEquals("boom", thrown.getMessage)

    @Test
    def `suspension then success on another thread`(): Unit =
        val gate = new CountDownLatch(1)
        val resumer = new AtomicReference[Thread]()
        val future =
            FutureContinuation.callSuspend[Int] { c ?=>
                SuspendFixtureKt
                    .asyncSuccess(42, gate, resumer, c.asInstanceOf[Continuation[Any]])
                    .asInstanceOf[Int | CoroutineSuspended]
            }
        assertFalse(future.isCompleted)
        gate.countDown()
        val result = await(future)
        assertEquals(84, result)
        assertNotSame(Thread.currentThread(), resumer.get())

    @Test
    def `suspension then failure on another thread`(): Unit =
        val gate = new CountDownLatch(1)
        val resumer = new AtomicReference[Thread]()
        val future =
            FutureContinuation.callSuspend[Int] { c ?=>
                SuspendFixtureKt
                    .asyncFailure(gate, resumer, c.asInstanceOf[Continuation[Any]])
                    .asInstanceOf[Int | CoroutineSuspended]
            }
        assertFalse(future.isCompleted)
        gate.countDown()
        val thrown = assertThrows(classOf[RuntimeException], () => await(future))
        assertEquals("async boom", thrown.getMessage)
        assertNotSame(Thread.currentThread(), resumer.get())
