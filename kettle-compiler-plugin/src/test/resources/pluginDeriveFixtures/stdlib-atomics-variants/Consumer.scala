package kettle.consumer.atomics

import kettle.sample.*
import kotlin.concurrent.atomics.*

object Consumer:
  def run: String =
    val t = total()
    val l = label()
    val s = slots()
    val a = t.incrementAndFetch()
    l.set("b")
    s.set(1, 4)
    scala.List(a, l.get(), s.get(1), s.length()).mkString("|")
