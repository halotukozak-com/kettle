package kettle.consumer.suspend

import kettle.sample.Meters
import kettle.sample.plusOne
import kettle.sample.plusOneSuspend
import kettle.sample.plusSuspend
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object ReceiverConsumer {
  private def get[A](future: Future[A]): A = Await.result(future, Duration.Inf)

  def run: String =
    List(
      plusOne(Meters(5.0))(),
      get(Future.fromSuspend(Meters(5.0).plusOneSuspend())),
      get(Future.fromSuspend(Meters(5.0).plusSuspend(4)))
    ).mkString("|")
}
