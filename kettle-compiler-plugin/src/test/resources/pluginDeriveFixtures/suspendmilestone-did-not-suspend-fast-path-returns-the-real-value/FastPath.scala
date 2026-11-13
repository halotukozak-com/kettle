package kettle.consumer.acceptance

import kettle.sample.warehouse.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object FastPath {
  def run: String = {
    val ledger = new StockLedger(12)
    val label = Future.fromSuspend(binLabel("WIDGET-7", 3))
    val count = Future.fromSuspend(ledger.unitsOnHand("WIDGET-7"))
    s"${label.isCompleted}:${Await.result(label, 10.seconds)}|${count.isCompleted}:${Await.result(count, 10.seconds) + 1}"
  }
}
