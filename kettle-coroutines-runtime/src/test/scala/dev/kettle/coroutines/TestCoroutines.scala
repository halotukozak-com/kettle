package dev.kettle.coroutines

import dev.kettle.runtime.*
import kotlinx.coroutines.{CoroutineScopeKt, DelayKt, JobKt}

import scala.annotation.tailrec
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

object TestCoroutines:
  def freshScope(): CoroutineScope = CoroutineScopeKt.CoroutineScope(JobKt.Job(null))

  // DelayKt is not a derived facade, so the continuation is passed explicitly.
  def delay[A](millis: Long)(using continuation: Continuation[A]): AnyRef =
    DelayKt.delay(millis, continuation.asInstanceOf[kotlin.coroutines.Continuation[Any]])

  def awaitValue[T](deferred: Deferred[T]): T = Await.result(Future.fromSuspend[T](deferred.await()), 5.seconds)

  @tailrec
  def awaitCompletion(job: Job, deadlineNanos: Long = System.nanoTime() + 5_000_000_000L): Unit =
    if !job.isCompleted then
      if System.nanoTime() > deadlineNanos then throw AssertionError("job did not complete within 5s")
      Thread.sleep(5)
      awaitCompletion(job, deadlineNanos)
