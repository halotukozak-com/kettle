package kettle.consumer.reverse

import halotukozak.kettle.runtime.*
import kettle.sample.{adder, handler, seen, sink, twice}

object Consumer {
  private def applyScala(f: Int => Int, x: Int): Int = f(x)

  def run: String = {
    val f: Int => Int = twice()
    val g: (Int, Int) => Int = kettle.sample.combine()
    val mapped = List(1, 2).map(handler)
    val viaApi = applyScala(adder(5), 1)
    val h: Int => Unit = sink
    h(3)
    sink(4)
    List(f(4), g(6, 7), mapped.sum, viaApi, seen()).mkString("|")
  }
}
