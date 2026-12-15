package kettle.consumer.defaultargs

import kettle.sample.*
import kotlin.collections.*

object Consumer:
  def run: String =
    val list = words()
    val joined = list.joinToString()
    val custom = list.joinToString("-")
    val boxed = ints().toTypedArray()
    val sum = ints().sum()
    val avg = ints().average()
    scala.List(joined, custom, boxed.length, sum, avg).mkString("|")
