package kettle.consumer.anyvalsuspmember

import kettle.anyvalsuspmember.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object Consumer:
  def run: String =
    val m = Meters(2.5)
    val d = Await.result(Future.fromSuspend(m.delayed()), 10.seconds)
    val p = Await.result(Future.fromSuspend(m.plus(2)), 10.seconds)
    s"${d.value}|$p|${Await.result(Future.fromSuspend(viaKotlin(m)), 10.seconds)}"
