package kettle.consumer.suspend

import kettle.sample.greetString
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object ReferenceReturn {
  def run: String = Await.result(Future.fromSuspend(greetString()), Duration.Inf)
}
