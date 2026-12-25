package kettle.consumer.sam

import kettle.sample.sam.{expectedMatches, matcher}

object Consumer {
  def run: String = {
    val long = matcher[String](s => s.length > 2)
    val ours = List(long.test("abc"), long.test("a"), long.test(Integer.valueOf(5)), long.test(null)).mkString(",")
    s"$ours|${expectedMatches()}"
  }
}
