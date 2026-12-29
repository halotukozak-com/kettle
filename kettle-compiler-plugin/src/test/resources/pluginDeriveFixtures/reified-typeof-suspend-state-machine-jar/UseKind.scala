package kettle.consumer.typeofstate

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.typeofstate.{release, typeName}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseKind {
  def run: String = {
    val future = Future.fromSuspend(typeName[String]("of ", 5000000000L))
    val waited = !future.isCompleted
    release(3)
    s"$waited|${Await.result(future, 10.seconds)}"
  }
}
