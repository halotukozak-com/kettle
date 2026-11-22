package kettle.consumer.declaredwinsgeneric

import kettle.sample.combine

object Consumer {
  def run: String = List(
    combine(7, "a", 2.5, 'c', "L"),
    combine(3L, 7, "a", 2.5, 'c', "L")
  ).mkString("|")
}
