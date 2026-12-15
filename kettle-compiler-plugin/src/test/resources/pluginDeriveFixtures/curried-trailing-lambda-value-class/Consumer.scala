package kettle.consumer.curriedinline

import kettle.sample.{Id, f}

object Consumer {
  def run: String = List(
    f(Id(7), 5)((i: Int) => i).value,
    f(Id(7))((i: Int) => i).value,
    f(Id(7), 5, (i: Int) => i).value,
    f(Id(7), (i: Int) => i).value
  ).mkString("|")
}
