package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object NullableConsumer {
  private def get[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val some: Meters | Null = get(Future.fromSuspend(maybe(4)))
    val none: Meters | Null = get(Future.fromSuspend(maybe(0)))
    val a = if (some == null) "null" else some.nn.value.toString
    val b = if (none == null) "null" else "present"
    s"$a|$b"
  }
}
