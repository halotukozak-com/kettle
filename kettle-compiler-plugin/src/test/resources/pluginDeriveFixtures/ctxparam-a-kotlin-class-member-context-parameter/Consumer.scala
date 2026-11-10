package kettle.consumer.ctx

import kettle.sample.{Logger2, Service}

object MemberConsumer {
  def run: String = {
    val l = new Logger2()
    given Logger2 = l
    val s = new Service("id-")
    val r = s.handle(7)
    "LOG:" + l.seen.toString + "|" + r
  }
}
