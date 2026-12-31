package kettle.consumer.coroenum

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.coroenum.*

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
    val listed = viaScala(Future.fromSuspend(names[java.time.DayOfWeek]()), 10)
    val found = viaScala(Future.fromSuspend(byName[java.time.DayOfWeek]("FRIDAY")), 10)
    s"${listed == kotlinNames()}|${found == kotlinByName("FRIDAY")}|$found"
  }
}
