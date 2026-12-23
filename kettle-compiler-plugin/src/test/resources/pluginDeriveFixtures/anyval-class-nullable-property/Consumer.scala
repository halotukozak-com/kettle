package kettle.consumer.anyvalnullable

import kettle.anyvalnullable.*

object Consumer:
  def run: String =
    val some = new Holder(Meters(3.0))
    val none = new Holder(null)
    List(some.om.nn.value, none.om == null, makePlain(4).n).mkString("|")
