package kettle.consumer.concrete

import kettle.sample.concrete.{expectedConcrete, fixedOnly, stringOrT}

object Consumer {
  def run: String = {
    val ours = List(
      stringOrT[Integer]("a"),
      stringOrT[Integer](Integer.valueOf(1)),
      stringOrT[Integer](java.lang.Double.valueOf(1.5)),
      fixedOnly[java.lang.Long](Integer.valueOf(3))
    ).mkString(",")
    s"$ours|${expectedConcrete()}"
  }
}
