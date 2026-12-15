package kettle.consumer.atomics

import kettle.sample.*
import kotlin.concurrent.atomics.*

object Consumer:
  def run: String =
    val c = counter()
    val a = c.incrementAndFetch()
    val b = c.updateAndFetch(_ * 10)
    val d = c.fetchAndUpdate(_ + 1)
    scala.List(a, b, d, c.get()).mkString("|")
