package kettle.consumer.suspend

import kettle.sample.answer
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object PrimitiveReturn {
  def run: Int = Await.result(Future.fromSuspend(answer()), Duration.Inf)
}
