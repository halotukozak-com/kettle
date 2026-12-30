package kettle.consumer.resultnested

import kettle.sample.{Outer, kotlinNested}
import halotukozak.kettle.runtime.{Result as KResult}

object Consumer {
  def run: String = {
    val nested = new Outer.Nested(KResult.box(KResult.success(1)))
    List(nested.result, kotlinNested().result).mkString("|")
  }
}
