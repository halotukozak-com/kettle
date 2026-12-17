package kettle.consumer.codepoints

import kettle.sample.*

object Consumer:
  def run: String =
    val a = first()
    val e = last()
    scala.List(e - a, e.minus(a), (e - 2).code, e.minus(1).code).mkString(" ")
