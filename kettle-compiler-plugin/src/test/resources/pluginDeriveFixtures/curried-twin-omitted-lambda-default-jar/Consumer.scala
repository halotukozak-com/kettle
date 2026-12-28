package kettle.consumer.curriedinline

import halotukozak.kettle.runtime.*
import kettle.sample.{apply2, f, g, twice}

object Consumer {
  def run: String = List(
    f(7, block = (i: Int) => i),
    f(7, 1, (i: Int) => i),
    f(7, (i: Int) => i * 3),
    f(7, 1)((i: Int) => i),
    f(7)((i: Int) => i),
    f(7, block = twice()),
    g(3, block = (a: Int, b: Int) => a * b),
    g(3, 2)((a, b) => a + b),
    apply2(4, (i: Int) => i + 1)
  ).mkString("|")
}
