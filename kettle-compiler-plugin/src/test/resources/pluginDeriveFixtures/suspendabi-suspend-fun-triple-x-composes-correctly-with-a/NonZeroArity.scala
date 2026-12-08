package kettle.consumer.suspend

import kettle.sample.triple
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object NonZeroArity {
  def run: Unit = {
    val answer: Future[Int] = Future.fromSuspend(triple(7))
    println(Await.result(answer, Duration.Inf))
  }
}
