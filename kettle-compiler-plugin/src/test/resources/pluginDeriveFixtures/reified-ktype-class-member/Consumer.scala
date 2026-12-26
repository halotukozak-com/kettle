package kettle.consumer.ktypemember

import kettle.sample.{Format, kotlinDirect}

object Consumer {
  def run: String = {
    val format = new Format()
    val fromScala = format.encode("plain", Integer.valueOf(1)) + "|" + format.encode[String]("s") + "|" + format.kindOf[Long](1L)
    fromScala + "#" + kotlinDirect()
  }
}
