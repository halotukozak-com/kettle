package kettle.consumer.kotlinretry

import com.github.michaelbull.retry.RetryKt
import com.github.michaelbull.retry.policy.*
import halotukozak.kettle.runtime.*
import kotlin.coroutines.Continuation

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

object CombinedPolicyProbe:
  def run: String =
    var attempts = 0
    val policy = plus(stopAtAttempts[Throwable](4))(constantDelay[Throwable](1L))
    val future = Future.fromSuspend[String]:
      val continuation = summon[Continuation[String]]
      RetryKt
        .retry[String](
          policy,
          () =>
            attempts += 1
            if attempts < 4 then throw new IllegalStateException("not yet")
            "done",
          continuation,
        )
        .asInstanceOf[String | CoroutineSuspended]
    val result = Await.result(future, 5.seconds)
    s"result=$result attempts=$attempts"
