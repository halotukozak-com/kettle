package kettle.consumer.opext

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{DefaultScope, Snippet}
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.Duration

object Consumer:
  def run: String =
    val scope = new DefaultScope
    import scope.*
    val snippet = new Snippet("ab")
    val viaCall = Await.result(Future.fromSuspend(snippet(2)), Duration.Inf)
    val viaDot = Await.result(Future.fromSuspend(snippet.invoke(3)), Duration.Inf)
    List(viaCall, viaDot).mkString("|")
