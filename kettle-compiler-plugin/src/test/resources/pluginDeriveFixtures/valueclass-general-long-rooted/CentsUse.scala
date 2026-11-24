package kettle.consumer.vcgenlong

import kettle.sample.{Cents, Ledger, +, amount, describe, negated, price, twice}

object CentsUse:
  def run: String =
    val c = price()
    val ledger = new Ledger(1000L)
    List(
      amount(twice(c)),
      describe(c),
      describe(7L),
      amount(negated(c)()),
      (ledger + c).total,
      (ledger + 3L).total,
      amount(Cents(5L)),
    ).mkString("|")
