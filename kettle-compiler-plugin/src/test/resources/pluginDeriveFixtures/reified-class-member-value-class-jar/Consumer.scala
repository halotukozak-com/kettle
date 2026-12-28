package kettle.consumer.reifiedclassmembervalueclass

import kettle.sample.{Cents, Ledger, Wrapped}

object Consumer {
  def run: String = {
    val ledger = new Ledger()
    val credited = ledger.credit[String](Cents(5)).amount
    val described = ledger.describe[String](Cents(7))
    val kind = ledger.kindOf[String]("a").amount
    val wrapped = ledger.wrap[Integer](Wrapped("w")).value
    val maybe = ledger.maybe[String](Cents(3))
    s"$credited|$described|$kind|$wrapped|$maybe"
  }
}
