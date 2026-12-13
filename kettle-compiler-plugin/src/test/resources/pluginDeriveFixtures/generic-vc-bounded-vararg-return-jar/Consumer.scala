package kettle.consumer.boundedvarargreturn

import kettle.sample.{Outcome, combine, gather, countAll, single}

object Consumer {
  def run: String = {
    val first: Outcome[Int] = Outcome.apply[Int](Int.box(1))
    val second: Outcome[Int] = Outcome.apply[Int](Int.box(2))
    val combined: Outcome[java.util.List[Outcome[Int]]] = combine[Int, Outcome[Int]](first, second)
    val gathered: Outcome[java.util.List[String]] = gather[String]("a", "b")
    s"${combined.value}|${gathered.value}|${combine[Int, Outcome[Int]]().value}|${countAll[Int, Outcome[Int]](first, second)}|${single[Integer](Integer.valueOf(7)).value}"
  }
}
