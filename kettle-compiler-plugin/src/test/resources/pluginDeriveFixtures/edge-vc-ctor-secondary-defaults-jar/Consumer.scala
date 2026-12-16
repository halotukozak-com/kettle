package kettle.consumer.edgevc

import kettle.sample.*

object Consumer {
  def run: String = List(new Holder(Box("p"), 7).show(), new Holder("s", 4).show(), new Holder("t").show()).mkString("|")
}
