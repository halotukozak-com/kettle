package kettle.consumer.suspend

import kettle.sample.{Logger, greetSuspend}
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object ContextSuspend {
  def run: String = {
    val l = new Logger { def log(msg: String): Unit = () }
    given Logger = l
    Await.result(Future.fromSuspend(greetSuspend("bob")), Duration.Inf)
  }
}
