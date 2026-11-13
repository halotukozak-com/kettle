package kettle.consumer.acceptance

import kettle.sample.warehouse.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object SuspendResume {
  def run: String = {
    val ledger = new StockLedger(12)
    val dock = new LoadingDock()
    val f = Future.fromSuspend(ledger.restock("WIDGET-7", 30, dock))
    val completedOnReturn = f.isCompleted
    dock.signalArrival()
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
