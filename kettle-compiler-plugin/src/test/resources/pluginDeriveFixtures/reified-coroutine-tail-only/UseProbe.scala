package kettle.consumer.corotail

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.corotail.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  private def viaScala[A](future: => Future[A], releases: Int*): A = {
    val started = future
    releases.foreach(release)
    await(started)
  }

  def run: String = {
    val matching = viaScala(Future.fromSuspend(route[String]("a")), 10)
    val other = viaScala(Future.fromSuspend(route[String](Integer.valueOf(2))), 10)
    s"${matching == kotlinRoute("a")}|${other == kotlinRoute(Integer.valueOf(2))}|$matching|$other"
  }
}
