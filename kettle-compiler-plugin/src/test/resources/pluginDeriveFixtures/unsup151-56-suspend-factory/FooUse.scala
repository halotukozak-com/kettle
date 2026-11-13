package kettle.consumer.foosuspend

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.Foo
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object FooUse {
  def run: String =
    Await.result(Future.fromSuspend(Foo(5)), Duration.Inf).v
}
