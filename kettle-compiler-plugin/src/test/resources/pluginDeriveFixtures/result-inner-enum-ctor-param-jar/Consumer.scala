package kettle.consumer.resultinner

import kettle.sample.{Mode, Outer}
import halotukozak.kettle.runtime.{Result as KResult}

object Consumer {
  def run: String = {
    val outer = new Outer()
    val inner = new Outer.Inner(outer, 1, KResult.box(KResult.success(2)))
    List(inner.n, inner.result, outer.makeInner().result, Mode.A.result, Mode.values.length).mkString("|")
  }
}
