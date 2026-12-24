package kettle.consumer.digester

import kettle.sample.*

object Consumer:
  def run: String =
    List(Digester.plain("a").value(), Digester.suffixed("b").value()).mkString(",")
