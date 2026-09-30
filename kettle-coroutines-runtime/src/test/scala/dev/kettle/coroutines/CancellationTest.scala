package dev.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import dev.kettle.runtime.*
import dev.kettle.coroutines.TestCoroutines.*
import kotlinx.coroutines.{BuildersKt, Dispatchers}

import java.util.concurrent.atomic.AtomicReference
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.concurrent.duration.*
import scala.util.{Failure, Success}
import scala.util.control.NonFatal

private given ExecutionContext = ExecutionContext.global

class CancellationTest:

  @Test
  def `a real cancellation delivers JobCancellationException extending java-util-concurrent CancellationException`()
      : Unit =
    val captured = new AtomicReference[Throwable]()
    val job = freshScope().launch() {
      delay(5000) match
        case CoroutineSuspended() => CoroutineSuspended.instance
        case _                    => ()
    }
    job.invokeOnCompletion(cause => captured.set(cause))
    job.cancel()
    awaitCompletion(job)
    val thrown = captured.get()
    assertNotNull(thrown)
    assertEquals("kotlinx.coroutines.JobCancellationException", thrown.getClass.getName)
    assertTrue(thrown.isInstanceOf[java.util.concurrent.CancellationException])

  @Test
  def `SC1 -- cancelling a Job through the project's own launch wrapper stops a running child fast`(): Unit =
    val job = freshScope().launch() {
      delay(30000) match
        case CoroutineSuspended() => CoroutineSuspended.instance
        case _                    => ()
    }
    val start = System.nanoTime()
    job.cancel()
    awaitCompletion(job)
    val elapsedMillis = (System.nanoTime() - start) / 1000000L
    assertTrue(job.isCancelled)
    assertTrue(elapsedMillis < 5000L, s"expected a fast cancellation, took ${elapsedMillis}ms")

  @Test
  def `SC2 forward bridge -- recover and transform see the real cancellation distinctly from an ordinary failure`()
      : Unit =
    val deferred = freshScope().async[Integer]() {
      delay(30000) match
        case CoroutineSuspended() => CoroutineSuspended.instance
        case _                    => Integer.valueOf(1)
    }
    val future = Future.fromSuspend[Integer](deferred.await())
    val recovered = future.map(_ => "SUCCESS").recover {
      case e: java.util.concurrent.CancellationException => s"RECOVERED-DISTINCT:${e.getClass.getSimpleName}"
    }
    val transformed = future.transform {
      case Success(v) => Success(s"TRANSFORM-SUCCESS:$v")
      case Failure(e) => Success(s"TRANSFORM-FAILURE:${e.getClass.getSimpleName}")
    }
    deferred.cancel()
    assertEquals("RECOVERED-DISTINCT:JobCancellationException", Await.result(recovered, 5.seconds))
    assertEquals("TRANSFORM-FAILURE:JobCancellationException", Await.result(transformed, 5.seconds))

  @Test
  def `SC2 reverse bridge -- suspendThen mid-chain cancellation is not swallowed by Try`(): Unit =
    val deferred = freshScope().async[Integer]() {
      suspendThen[Unit, Integer](delay(30000))(_ => Integer.valueOf(99))
    }
    deferred.cancel()
    val thrown = assertThrows(classOf[java.util.concurrent.CancellationException], () => awaitValue(deferred))
    assertEquals("kotlinx.coroutines.JobCancellationException", thrown.getClass.getName)

  @Test
  def `disclosed non-bug -- a generic NonFatal recover genuinely absorbs a real cancellation, inherent to Future`()
      : Unit =
    val deferred = freshScope().async[Integer]() {
      delay(30000) match
        case CoroutineSuspended() => CoroutineSuspended.instance
        case _                    => Integer.valueOf(1)
    }
    val future = Future.fromSuspend[Integer](deferred.await())
    val genericRecover = future.recover { case NonFatal(_) => Integer.valueOf(-1) }
    deferred.cancel()
    assertEquals(Integer.valueOf(-1), Await.result(genericRecover, 5.seconds))

  @Test
  def `SC3 -- withContext Dispatchers-Default resumes the continuation on a real different named thread`(): Unit =
    val callerThread = Thread.currentThread.getName
    val threadBefore = new AtomicReference[String]()
    val threadInside = new AtomicReference[String]()
    val job = freshScope().launch(Dispatchers.Unconfined) { outer ?=>
      threadBefore.set(Thread.currentThread.getName)
      val innerBlock = ReverseSuspendBlock[String] {
        val name = Thread.currentThread.getName
        threadInside.set(name)
        name
      }
      val raw: AnyRef =
        BuildersKt.withContext(Dispatchers.Default, innerBlock, outer.asInstanceOf[kotlin.coroutines.Continuation[Any]])
      raw match
        case CoroutineSuspended() => CoroutineSuspended.instance
        case _                    => ()
    }
    awaitCompletion(job)
    assertEquals(callerThread, threadBefore.get())
    assertTrue(
      threadInside.get().startsWith("DefaultDispatcher-worker-"),
      s"expected a DefaultDispatcher worker thread, got ${threadInside.get()}",
    )
    assertNotEquals(threadBefore.get(), threadInside.get())
