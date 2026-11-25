package kettle.consumer.suspend

import kettle.sample.Meters
import kettle.sample.mixed
import kettle.sample.timesBy
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object ReceiverDefaultConsumer {
  private def get[A](future: Future[A]): A = Await.result(future, Duration.Inf)

  def run: String =
    List(
      get(Future.fromSuspend(timesBy(Meters(3.0))())),
      get(Future.fromSuspend(timesBy(Meters(3.0))(4))),
      get(Future.fromSuspend(mixed(Meters(2.0))("a"))),
      get(Future.fromSuspend(mixed(Meters(2.0))("b", 5)))
    ).mkString("|")
}
