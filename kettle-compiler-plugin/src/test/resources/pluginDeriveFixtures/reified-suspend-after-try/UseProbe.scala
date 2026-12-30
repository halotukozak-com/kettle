package kettle.consumer.aftertry

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.aftertry.{afterTry, fail, inHandler, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await(future: Future[String]): String = Await.result(future, 10.seconds)

  def run: String = {
    val plain = Future.fromSuspend(afterTry[String]("a", 1))
    release(10)
    release(100)
    val recovered = Future.fromSuspend(afterTry[String]("a", 2))
    fail("boom")
    release(7)
    val handled = Future.fromSuspend(inHandler[String]("a", 3))
    fail("boom")
    release(20)
    val untouched = Future.fromSuspend(inHandler[String]("a", 4))
    release(30)
    s"${await(plain)}|${await(recovered)}|${await(handled)}|${await(untouched)}"
  }
}
