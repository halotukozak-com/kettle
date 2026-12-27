package kettle.consumer.nestedmember

import kettle.sample.{Registry, kotlinDirect}

object Consumer {
  def run: String = {
    val builder = new Registry.Builder()
    builder.extension("plain", Integer.valueOf(1)).extension[String]("s").extension[Long](2L)
    val fromScala = builder.build() + "|" + builder.countOf[String](java.util.List.of("a", Integer.valueOf(1), "b"))
    fromScala + "#" + kotlinDirect()
  }
}
