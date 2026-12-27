package kettle.consumer.ktypeinlineobject

import kettle.sample.{Codec, Host, describe, kotlinDirect}

object Consumer {
  def run: String = {
    val fromScala = Codec.encode[String]("s") + "|" + Host.kind[Long](2L) + "|" + describe[Int](3)
    fromScala + "#" + kotlinDirect()
  }
}
