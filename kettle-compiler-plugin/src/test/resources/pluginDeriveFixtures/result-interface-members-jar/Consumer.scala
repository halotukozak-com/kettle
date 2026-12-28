package kettle.consumer.resultinterface

import halotukozak.kettle.runtime.CoroutineSuspended
import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Source, drain, kotlinSource}
import kotlin.Result
import kotlin.coroutines.Continuation
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

final class ScalaSource extends Source {
  def pending(): Result[Int] = kotlinSource(true).pending()
  def load()(using completion: Continuation[Result[Int]]): Result[Int] | CoroutineSuspended =
    kotlinSource(true).load()
}

object Consumer {
  def run: String = {
    val ready = kotlinSource(true)
    val scala = ScalaSource()
    List(
      ready.pending(),
      kotlinSource(false).pending(),
      Await.result(Future.fromSuspend(ready.fetch()), 10.seconds),
      Await.result(Future.fromSuspend(ready.load()), 10.seconds),
      drain(ready),
      scala.pending(),
      Await.result(Future.fromSuspend(scala.fetch()), 10.seconds),
      Await.result(Future.fromSuspend(scala.load()), 10.seconds),
      drain(scala)
    ).mkString("|")
  }
}
