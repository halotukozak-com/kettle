package kettle.consumer.inlineonly

import kettle.sample.*
import kotlin.collections.*

object Consumer:
  def run: String =
    val list = words()
    kotlin.require(list.isNotEmpty())
    kotlin.io.println(list.orEmpty())
    val sum = list.sumOf((s: String) => new java.math.BigDecimal(s.length))
    val longest = list.maxOf((s: String) => Integer.valueOf(s.length))
    scala.List(list.isNotEmpty(), sum, longest).mkString(",")
