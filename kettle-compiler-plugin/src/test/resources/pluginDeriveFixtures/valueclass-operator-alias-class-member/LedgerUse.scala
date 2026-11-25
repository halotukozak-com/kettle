package kettle.consumer.ledgeralias

import kettle.sample.{Ledger, tallyOf}

object LedgerUse:
  def run: String =
    val symbolic = (new Ledger(1) + tallyOf("a", "b")).total()
    val plain = new Ledger(1).plus(tallyOf("a", "b", "c")).total()
    s"$symbolic|$plain"
