package kettle.consumer

import kettle.sample.{Box, Logger2, counter, counter_=, described}

object ExtPropUse:
  def run: String =
    val l = new Logger2()
    given Logger2 = l
    val b = new Box(5)
    val before = b.counter
    b.counter_=(7)
    val described = b.described
    val after = b.counter
    s"LOG:${l.seen}|$described|$before|$after"
