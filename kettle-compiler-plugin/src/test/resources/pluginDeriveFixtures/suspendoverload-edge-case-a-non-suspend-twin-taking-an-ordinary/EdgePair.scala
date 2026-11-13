package kettle.consumer.suspend
import kettle.sample.edge
import halotukozak.kettle.runtime.fromSuspend
import kotlin.coroutines.{Continuation, CoroutineContext, EmptyCoroutineContext}
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

private object DiscardContinuation extends Continuation[Int] {
  def getContext: CoroutineContext = EmptyCoroutineContext.INSTANCE
  def resumeWith(result: Any): Unit = ()
}

object EdgePair {
  def run: String = {
    val plain = edge(DiscardContinuation)
    val f = Future.fromSuspend(edge())
    s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
  }
}
