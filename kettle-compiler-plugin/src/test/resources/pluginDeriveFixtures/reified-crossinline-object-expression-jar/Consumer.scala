package kettle.consumer.crossinlineobject

import kettle.sample.{IntDecoder, kotlinDirect, map}

object Consumer {
  def run: String = {
    val decoder = map[Int, String](new IntDecoder)(i => i.toString + "!")
    val fromScala = decoder.supports(classOf[String]).toString + "," + decoder.supports(classOf[Integer]) + "," +
      decoder.decode("41")
    fromScala + "|" + kotlinDirect()
  }
}
