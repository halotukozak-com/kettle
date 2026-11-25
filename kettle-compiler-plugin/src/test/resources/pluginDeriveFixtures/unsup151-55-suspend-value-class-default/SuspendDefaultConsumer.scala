package kettle.consumer.suspend

import kettle.sample.Gate
import kettle.sample.Meters
import kettle.sample.Scaler
import kettle.sample.scaled
import kettle.sample.scaledLater
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object SuspendDefaultConsumer {
  private def get[A](future: Future[A]): A = Await.result(future, 10.seconds)

  private def later(by: Option[Int]): String = {
    val gate = new Gate()
    val f = by match {
      case Some(n) => Future.fromSuspend(scaledLater(Meters(3.0), gate, n))
      case None    => Future.fromSuspend(scaledLater(Meters(3.0), gate))
    }
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${get(f)}"
  }

  def run: String = {
    val s = new Scaler(2)
    List(
      get(Future.fromSuspend(scaled(Meters(3.0)))),
      get(Future.fromSuspend(scaled(Meters(3.0), 4))),
      get(Future.fromSuspend(s.scale(Meters(3.0)))),
      get(Future.fromSuspend(s.scale(Meters(3.0), 5))),
      later(None),
      later(Some(5))
    ).mkString("|")
  }
}
