package kettle.consumer.reifiedoverload

import kettle.sample.tagged

object Consumer {
  def run: String = {
    val a = tagged[String]("x")
    val b = tagged[String]("y", "custom")
    List(a.label, a.value, b.label, b.value).mkString(",")
  }
}
