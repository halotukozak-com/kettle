package dev.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import dev.kettle.runtime.*
import dev.kettle.coroutines.TestCoroutines.*
import kotlinx.coroutines.{CoroutineStart, Dispatchers}

import java.util.concurrent.atomic.AtomicBoolean
import scala.concurrent.Await
import scala.concurrent.duration.*

class ReverseBridgeTest:

  @Test
  def `the bridge is the erased Function2 Kotlin calls into`(): Unit =
    val block = ReverseSuspendBlock[Int](42)
    assertTrue(block.isInstanceOf[kotlin.jvm.functions.Function2[?, ?, ?]])
    assertEquals(java.lang.Integer.valueOf(42), block.invoke(null, FutureContinuation[Int]()))

  @Test
  def `invoke hands back the suspension sentinel and the forwarded continuation resumes later`(): Unit =
    val continuation = FutureContinuation[Unit]()
    val block = ReverseSuspendBlock[Unit] {
      delay(10) match
        case CoroutineSuspended() => CoroutineSuspended.instance
        case _                    => ()
    }
    assertSame(CoroutineSuspended.instance, block.invoke(null, continuation))
    Await.result(continuation.future, 5.seconds)

  @Test
  def `launch runs a Scala block that suspends on a real delay`(): Unit =
    val job = freshScope().launch() {
      delay(10) match
        case CoroutineSuspended() => CoroutineSuspended.instance
        case _                    => ()
    }
    awaitCompletion(job)
    assertFalse(job.isCancelled)

  @Test
  def `launch runs the code after a real suspension`(): Unit =
    val ran = AtomicBoolean(false)
    val job = freshScope().launch() {
      val outer = summon[Continuation[Unit]]
      val afterDelay = new kotlin.coroutines.Continuation[Any]:
        override def getContext: kotlin.coroutines.CoroutineContext = outer.getContext
        override def resumeWith(result: Any): Unit = result match
          case failure: kotlin.Result.Failure => outer.resumeWith(failure)
          case _ =>
            ran.set(true)
            outer.resumeWith(())
      delay(10)(using afterDelay) match
        case CoroutineSuspended() => CoroutineSuspended.instance
        case _                    => ran.set(true)
    }
    awaitCompletion(job)
    assertTrue(ran.get)
    assertFalse(job.isCancelled)

  @Test
  def `async result is consumable through Deferred await`(): Unit =
    val deferred = freshScope().async[java.lang.Integer]() {
      val outer = summon[Continuation[java.lang.Integer]]
      val thenAnswer = new kotlin.coroutines.Continuation[Any]:
        override def getContext: kotlin.coroutines.CoroutineContext = outer.getContext
        override def resumeWith(result: Any): Unit = result match
          case failure: kotlin.Result.Failure => outer.resumeWith(failure)
          case _                              => outer.resumeWith(java.lang.Integer.valueOf(42))
      delay(10)(using thenAnswer) match
        case CoroutineSuspended() => CoroutineSuspended.instance
        case _                    => java.lang.Integer.valueOf(42)
    }
    assertEquals(java.lang.Integer.valueOf(42), awaitValue(deferred))

  @Test
  def `async without suspension completes with the block's value`(): Unit =
    assertEquals("done", awaitValue(freshScope().async[String]()("done")))

  @Test
  def `an explicit context reaches the coroutine`(): Unit =
    val caller = Thread.currentThread.getName
    assertEquals(caller, awaitValue(freshScope().async[String](Dispatchers.Unconfined)(Thread.currentThread.getName)))

  @Test
  def `a lazily started launch waits for start`(): Unit =
    val job = freshScope().launch(start = CoroutineStart.LAZY)(())
    assertFalse(job.isActive)
    assertFalse(job.isCompleted)
    assertTrue(job.start())
    awaitCompletion(job)
