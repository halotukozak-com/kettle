package kettle.consumer.retrying

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.retrying.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt
import scala.reflect.ClassTag

object Consumer {
  private def attempt[E <: Throwable: ClassTag](failures: Int, error: Throwable): String = {
    val attempts = new Attempts()
    val outcome =
      try
        Await.result(
          Future.fromSuspend(retry[E](new Policy(3))(attempts, failures, error, "ok")),
          10.seconds
        )
      catch case t: Exception => t.getClass.getSimpleName + ":" + t.getMessage
    String.valueOf(outcome) + "/" + attempts.count
  }

  def run: String = List(
    attempt[IllegalStateException](0, new IllegalStateException("boom")),
    attempt[IllegalStateException](2, new IllegalStateException("boom")),
    attempt[IllegalStateException](2, new IllegalArgumentException("other")),
    attempt[IllegalStateException](9, new IllegalStateException("boom"))
  ).mkString(",")
}
