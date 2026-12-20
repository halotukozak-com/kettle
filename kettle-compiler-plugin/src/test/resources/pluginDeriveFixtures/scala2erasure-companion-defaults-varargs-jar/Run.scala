package kettle.consumer

import kettle.sample.*

object Run {
  def run: String = {
    val r = Ranked.of("b")
    val d = new Ranked[String]("c")
    s"${r.joined("+", "x", "y")}|${r.prefixed()}|${r.prefixed("q")}|${d.label}|${Ranked.DEFAULT_LABEL}|${r.above("a")}|${r.copies(2).length}"
  }
}
