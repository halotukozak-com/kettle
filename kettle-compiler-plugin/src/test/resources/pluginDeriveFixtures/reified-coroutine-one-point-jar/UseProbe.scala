package kettle.consumer.coroone

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.coroone.{probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val matching = Future.fromSuspend(probe[String]("a"))
    val waiting = !matching.isCompleted
    release(10)
    val other = Future.fromSuspend(probe[String](Integer.valueOf(2)))
    release(20)
    s"$waiting|${await(matching)}|${await(other)}"
  }
}
