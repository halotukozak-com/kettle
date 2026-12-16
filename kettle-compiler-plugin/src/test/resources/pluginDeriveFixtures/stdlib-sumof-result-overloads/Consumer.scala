package kettle.consumer.sumof

import kettle.sample.*
import kotlin.collections.*

object Consumer:
  def run: String =
    val list = words()
    val ints = list.sumOf((s: String) => s.length)
    val longs = list.sumOf((s: String) => s.length.toLong * 10L)
    val doubles = list.sumOf((s: String) => s.length * 0.5)
    val decimals = list.sumOf((s: String) => new java.math.BigDecimal(s.length))
    scala.List(ints, longs, doubles, decimals).mkString("|")
