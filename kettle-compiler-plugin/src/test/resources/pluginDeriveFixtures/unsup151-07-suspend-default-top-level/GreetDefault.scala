package kettle.consumer.suspend

import kettle.sample.greetDefault
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object GreetDefault {
  def run: String = {
    val one = Await.result(Future.fromSuspend(greetDefault("bob")), Duration.Inf)
    val two = Await.result(Future.fromSuspend(greetDefault("bob", "yo")), Duration.Inf)
    one + "|" + two
  }
}
