package kettle.consumer.statement

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.statement.{Statement, appending, fail, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseStatement {
  def run: String = {
    val statement = new Statement(false)
    val future = Future.fromSuspend(statement.body[String](appending()))
    release(1)
    release(2)
    release(3)
    s"${Await.result(future, 10.seconds)}:${statement.completed}"
  }
}
