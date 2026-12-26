package kettle.consumer.ktypeinlinegeneric

import kettle.sample.{Box, kotlinDirect}

object Consumer {
  def run: String = {
    val fromScala = new Box[String]("e").show[Integer](Integer.valueOf(1)) + "|" + new Box[java.lang.Long](java.lang.Long.valueOf(2L)).show[String]("x")
    fromScala + "#" + kotlinDirect()
  }
}
