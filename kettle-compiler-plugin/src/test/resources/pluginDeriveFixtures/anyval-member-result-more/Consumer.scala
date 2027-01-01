package kettle.consumer.anyvalresultmore

import halotukozak.kettle.runtime.fromSuspend
import kettle.anyvalresultmore.*
import kotlin.Result
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer:
  def run(): String =
    val m = Meters(2.5)
    val ok: Result[Int] = m.outcome
    m.stored = ok
    val afterStored = lastStored
    m.storedOrNull = null
    val afterNull = lastStored
    val loaded = Await.result(Future.fromSuspend(m.load()), 10.seconds)
    val later = Await.result(Future.fromSuspend(m.loadLater()), 10.seconds)
    val failed = Await.result(Future.fromSuspend(m.loadFailed()), 10.seconds)
    val none = Await.result(Future.fromSuspend(m.loadOrNull(false)), 10.seconds)
    val some = Await.result(Future.fromSuspend(m.loadOrNull(true)), 10.seconds)
    val taken = Await.result(Future.fromSuspend(m.take(ok)), 10.seconds)
    s"${m.maybe(null)}|${m.maybe(ok)}|${m.maybeReturn(false)}|${m.maybeReturn(true)}|${m.outcomeOrNull}|${m.stored}|$afterStored|$afterNull|$loaded|$later|${failed.toString.startsWith("Failure")}|$none|$some|$taken"
