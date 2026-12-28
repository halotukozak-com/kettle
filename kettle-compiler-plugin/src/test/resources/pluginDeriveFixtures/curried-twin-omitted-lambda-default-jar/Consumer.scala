package kettle.consumer.curriedinline

import halotukozak.kettle.runtime.*
import kettle.sample.{apply2, f, g, twice, w22, w5}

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
    apply2(4, (i: Int) => i + 1),
    w5(1, block = (a: Int, b: Int, c: Int, d: Int, e: Int) => a + b + c + d + e),
    w22(1, block = (a1: Int, a2: Int, a3: Int, a4: Int, a5: Int, a6: Int, a7: Int, a8: Int, a9: Int, a10: Int, a11: Int, a12: Int, a13: Int, a14: Int, a15: Int, a16: Int, a17: Int, a18: Int, a19: Int, a20: Int, a21: Int, a22: Int) => a1 + a2 + a22)
  ).mkString("|")
}
