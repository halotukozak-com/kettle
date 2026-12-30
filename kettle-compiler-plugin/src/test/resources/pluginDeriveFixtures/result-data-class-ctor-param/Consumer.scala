package kettle.consumer.resultdata

import kettle.sample.{Box, describe, kotlinBox}
import halotukozak.kettle.runtime.{Result as KResult}

object Consumer {
  def run: String = {
    val a = new Box(KResult.box(KResult.success(1)))
    val b = Box(KResult.box(KResult.success(2)))
    val c = b.copy(result = KResult.box(KResult.success(3)))
    val unapplied = c match { case Box(x) => x.toString }
    val product = c.productElement(0).toString
    List(describe(a), describe(c), a.result, b._1, c.result, unapplied, product, c.copy() == c, a == b, kotlinBox().result, kotlinBox() == kotlinBox()).mkString("|")
  }
}
