package kettle.consumer.extprop

import kettle.sample.*

object Consumer {
  def run: String = {
    val c = Counter(1)
    c.doubledN = 10
    s"${c.doubledN}/${c.n}"
  }
}
