package kettle.consumer.kotlinretry

import com.github.michaelbull.retry.RetryKt
import com.github.michaelbull.retry.policy.StopKt
import halotukozak.kettle.runtime.*
import kotlin.coroutines.Continuation

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

object RetryProbe:
  def run: String =
    var attempts = 0
    val policy = StopKt.stopAtAttempts[Throwable](3)
    val future = Future.fromSuspend[Int]:
      val continuation = summon[Continuation[Int]]
      RetryKt
        .retry[Int](
          policy,
          () =>
            attempts += 1
            if attempts < 3 then throw new IllegalStateException("not yet")
            attempts * 10,
          continuation,
        )
        .asInstanceOf[Int | CoroutineSuspended]
    val result = Await.result(future, 5.seconds)
    s"result=$result attempts=$attempts"
