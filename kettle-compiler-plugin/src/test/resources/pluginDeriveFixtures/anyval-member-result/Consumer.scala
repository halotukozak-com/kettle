package kettle.consumer.anyvalresult

import kettle.anyvalresult.*

object Consumer:
  def run(): String =
    val m = Meters(2.5)
    val first = m.check(ok(5))
    val parsed = m.parse("40")
    val failed = m.parse("x")
    s"$first|${m.check(parsed)}|${m.check(failed)}|${Plain().check(parsed)}"
