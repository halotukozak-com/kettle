package kettle.consumer.vcmdefault

import kettle.sample.Meters

object Consumer {
  def run: String = {
    val m = Meters(2.0)
    List(m.withDef(), m.withDef(5), m.withDef(5, 6)).mkString("|")
  }
}
