package kettle.consumer

import kettle.sample.{Box, Logger2, counter, counter_=}

object ExtPropUse:
  def run: Int =
    given Logger2 = new Logger2()
    val b = new Box(5)
    b.counter = 7
    b.stored
