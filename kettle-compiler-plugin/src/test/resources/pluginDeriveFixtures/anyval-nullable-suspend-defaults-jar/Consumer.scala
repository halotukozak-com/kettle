package kettle.consumer.anyvalnullsuspend

import halotukozak.kettle.runtime.fromSuspend
import kettle.anyvalnullsuspend.*
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object Consumer:
  private def get[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String =
    List(
      withDefault(Meters(1.0)).nn.v,
      withDefault(Meters(1.0), 4).nn.v,
      withDefault() == null,
      get(Future.fromSuspend(suspendPass(Meters(2.0)))).nn.v,
      get(Future.fromSuspend(suspendDescribe(null))),
      get(Future.fromSuspend(suspendDescribe(Meters(4.0)))),
      get(Future.fromSuspend(suspendDefault(Meters(1.0), 2))).nn.v,
    ).mkString("|")
