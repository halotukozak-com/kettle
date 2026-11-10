package kettle.consumer.ctx

import kettle.sample.{Box, Logger2, described}

object DescribedConsumer {
  def run: String = {
    val l = new Logger2()
    given Logger2 = l
    val box = new Box(5)
    val r = box.described()
    "LOG:" + l.seen.toString + "|" + r
  }
}
