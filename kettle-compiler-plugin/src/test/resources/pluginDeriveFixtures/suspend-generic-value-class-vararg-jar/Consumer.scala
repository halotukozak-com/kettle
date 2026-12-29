package kettle.consumer.suspendgenericvalueclassvararg

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Box, Host}
import scala.concurrent.duration.Duration
import scala.concurrent.{Await, Future}

object Consumer {
  private def get[A](future: Future[A]): A = Await.result(future, Duration.Inf)

  def run: String = {
    val host = new Host()
    val positional = get(Future.fromSuspend(host.total(Box[Int](7), 1, 2))).value
    val empty = get(Future.fromSuspend(host.total(Box[Int](7)))).value
    s"$positional|$empty"
  }
}
