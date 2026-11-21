package kettle.consumer.overridereturn

import kettle.sample.NelDeserializer

object Consumer {
  def run: String = {
    val d = new NelDeserializer
    val viaOwner = d.deserialize("a, b, c")
    List(viaOwner.all.size(), viaOwner.all.get(1)).mkString("|")
  }
}
