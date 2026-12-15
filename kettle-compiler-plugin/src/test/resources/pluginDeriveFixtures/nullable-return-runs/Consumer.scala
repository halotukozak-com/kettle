package kettle.consumer.nullablereturn

import kettle.sample.*

object Consumer:
  def run: String =
    val words = java.util.Arrays.asList("a", "bb")
    val empty = java.util.Collections.emptyList[String]()
    val first: String = firstOrNull(words)
    val none = firstOrNull(empty)
    val box: Box[String] = new Box[String]("boxed")
    val boxed: String = box.get()
    val base: Base = new Impl(null)
    scala.List(first, none, boxed, base.label()).mkString(",")
