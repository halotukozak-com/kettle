package kettle.consumer.tailrec4

import kettle.tailrec4.*

object Consumer {
  def run: String = {
    val doubled = iterateUntil[Int](1, x => x * 2, x => x > 1000)
    val grown = iterateUntil[String]("a", s => s + "a", s => s.length >= 5)
    s"$doubled|$grown"
  }
}
