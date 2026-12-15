package kettle.consumer.reifiedvarargmiddle

import kettle.sample.make

object Consumer {
  def run: String = {
    val none = Array.empty[String]
    val plain = make[String](none)
    val named = make[java.lang.Integer]("n", true, none)
    val extra = make[String](Array("a", "b"))
    List(plain.value, plain.extra.toString, named.value, named.name, named.relaxed.toString, extra.extra.toString).mkString(",")
  }
}
