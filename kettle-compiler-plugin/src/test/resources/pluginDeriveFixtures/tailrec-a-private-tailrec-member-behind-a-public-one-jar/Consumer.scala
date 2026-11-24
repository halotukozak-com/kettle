package kettle.consumer.tailrec3

import kettle.tailrec3.*

object Consumer {
  def run: String = {
    val w = Walk()
    s"${w.depth(0)}|${w.depth(500000)}"
  }
}
