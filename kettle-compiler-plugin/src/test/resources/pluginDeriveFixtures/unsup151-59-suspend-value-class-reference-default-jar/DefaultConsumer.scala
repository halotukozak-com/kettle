package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object DefaultConsumer {
  private def get[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val dropped = get(Future.fromSuspend(userWithSuffix("a"))).raw
    val supplied = get(Future.fromSuspend(userWithSuffix("a", "?"))).raw
    val registry = new Registry("r:")
    val memberDropped = get(Future.fromSuspend(registry.userOf("b"))).raw
    val memberGiven = get(Future.fromSuspend(registry.userOf("b", "?"))).raw
    s"$dropped|$supplied|$memberDropped|$memberGiven"
  }
}
