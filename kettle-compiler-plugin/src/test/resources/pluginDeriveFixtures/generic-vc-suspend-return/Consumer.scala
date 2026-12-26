package kettle.consumer.gvcsuspendreturn

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Box, Producer, Source, drain, produce, stringSource}
import kotlin.coroutines.Continuation
import halotukozak.kettle.runtime.CoroutineSuspended
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

final class ScalaSource extends Source[String] {
  def next()(using completion: Continuation[Box[String]]): Box[String] | CoroutineSuspended = Box("scala")
}

object Consumer {
  def run: String = {
    def await[A](f: Future[A]): A = Await.result(f, Duration.Inf)
    List(
      await(Future.fromSuspend(produce("a"))).v,
      await(Future.fromSuspend(new Producer().produce("b"))).v,
      await(Future.fromSuspend(stringSource().next())).v,
      await(Future.fromSuspend(new ScalaSource().next())).v,
      drain(stringSource()),
      drain(new ScalaSource())
    ).mkString("|")
  }
}
