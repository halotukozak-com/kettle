package kettle.consumer.acceptance

import kettle.sample.warehouse.{LoadingDock, StockLedger}

object DeriveConsumer {
  def run: String = {
    val ledger = new StockLedger(12)
    val dock = new LoadingDock()
    s"${ledger.onHand}:${dock.getClass.getSimpleName}"
  }
}
