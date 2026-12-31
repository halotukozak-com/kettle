package kettle.consumer.statement

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.statement.{Statement, appending, fail, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseStatement {
  def run: String = {
    val statement = new Statement(true)
    val future = Future.fromSuspend(statement.body[String](appending()))
    release(1)
    fail("boom")
    val message = try Await.result(future, 10.seconds) catch { case e: IllegalStateException => "failed:" + e.getMessage }
    s"$message:${statement.completed}"
  }
}
