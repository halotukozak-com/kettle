package kettle.consumer

import kettle.sample.*

object Run {
  def run: String = {
    val r = new Ranked[String]("b")
    s"${r.above("a")}|${Ranked.larger("a", "b")}|${smaller("a", "b")}"
  }
}
