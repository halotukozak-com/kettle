package kettle.consumer

import kettle.sample.{Box, Host, Logger2}

object MemberExtPropUse:
  def run: String =
    val l = new Logger2()
    given Logger2 = l
    val h = new Host()
    import h.*
    val b = new Box(5)
    val before = b.counter
    b.counter_=(7)
    val described = b.described
    val after = b.counter
    s"LOG:${l.seen}|$described|$before|$after"
