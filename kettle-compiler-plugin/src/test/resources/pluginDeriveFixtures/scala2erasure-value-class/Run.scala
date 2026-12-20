package kettle.consumer

import kettle.sample.*

object Run {
  def run: String = {
    val t = new Tagged[String]("b")
    s"${t.idPlus(Id(3), Id(4))}|${t.next(Id(8))}|${t.above("a")}"
  }
}
