package kettle.consumer.tailrec2

import kettle.tailrec2.*

object Consumer {
  def run: String = s"${Counter(100000).triangle()}|${Counter(4).triangle(2, 0L)}"
}
