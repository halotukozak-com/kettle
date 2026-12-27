package kettle.consumer.nullabletypeargument

import kettle.sample.sse.*

object Consumer {
  def run: String = {
    val session = echo()
    List(
      deserialize(session)[String](new Event[String]("abc")),
      deserialize(session)[java.lang.Integer](new Event[String]("abc")),
      deserialize(session)[java.lang.Integer](new Event[String](null))
    ).mkString(",") + "|" + kotlinDirect()
  }
}
