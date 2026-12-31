package kettle.consumer.corohost

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.corohost.{Registry, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val registry = new Registry("reg")
    val first = Future.fromSuspend(registry.probe[String, Integer]("a", Integer.valueOf(1), 1))
    release(10)
    val second = Future.fromSuspend(registry.probe[String, String]("a", Integer.valueOf(1), 2))
    release(20)
    s"${await(first)}|${await(second)}"
  }
}
