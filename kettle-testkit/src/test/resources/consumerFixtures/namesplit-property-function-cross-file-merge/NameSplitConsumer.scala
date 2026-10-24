package kettle.consumer

import kettle.namesplit.*

object NameSplitConsumer {
  def run(): String = {
    val a: Int = tag
    val b: Boolean = tag("x")
    val c: Int = counter
    val d: Int = counter(2)
    val e: String = stamp
    val f: Int = level
    val g: Int = level(4)
    s"$a|$b|$c|$d|$e|$f|$g"
  }
}
