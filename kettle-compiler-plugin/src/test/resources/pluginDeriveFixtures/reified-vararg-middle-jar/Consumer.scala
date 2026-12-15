package kettle.consumer.reifiedvarargmiddle

import kettle.sample.make

object Consumer {
  def run: String = {
    val plain = make[String]()
    val named = make[java.lang.Integer]("n", true)
    val extra = make[String](null, false, "a", "b")
    List(plain.value, plain.extra.toString, named.value, named.name, named.relaxed.toString, extra.extra.toString).mkString(",")
  }
}
