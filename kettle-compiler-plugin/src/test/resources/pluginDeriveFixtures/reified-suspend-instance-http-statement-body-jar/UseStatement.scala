package kettle.consumer.statement

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.statement.{Statement, appending, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseStatement {
  def run: String = {
    val plain = new Statement(false)
    val first = Future.fromSuspend(plain.body[String]())
    release(1)
    release(2)
    val engine = new Statement(true)
    val second = Future.fromSuspend(engine.body[String, String](appending()))
    release(3)
    release(4)
    release(5)
    s"${Await.result(first, 10.seconds)}:${plain.completed}:${Await.result(second, 10.seconds)}:${engine.completed}"
  }
}
