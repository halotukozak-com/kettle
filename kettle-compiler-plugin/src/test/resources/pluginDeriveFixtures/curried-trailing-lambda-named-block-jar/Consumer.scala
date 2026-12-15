package kettle.consumer.curriedinline

import kettle.sample.f

object Consumer {
  def run: String = List(
    f(7, block = i => i),
    f(7, 5)((i: Int) => i),
    f(7)((i: Int) => i),
    f(7, (i: Int) => i),
    f(7, 5, (i: Int) => i)
  ).mkString("|")
}
