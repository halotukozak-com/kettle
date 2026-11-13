package kettle.consumer.acceptance

import kettle.sample.warehouse.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object CrossThreadFailure {
  def run: String = {
    val ledger = new StockLedger(12)
    val dock = new LoadingDock()
    val f = Future.fromSuspend(ledger.rejectShipment("WIDGET-7", dock))
    val completedOnReturn = f.isCompleted
    dock.signalArrival()
    val e = Await.result(f.failed, 10.seconds)
    val caller = Thread.currentThread().getName
    val failed = f.value.exists(_.isFailure)
    val crossThread = !e.getMessage.endsWith("@" + caller)
    s"$completedOnReturn:$failed:${e.getClass.getName}:${e.getMessage}|cause=${e.getCause}|crossThread=$crossThread"
  }
}
