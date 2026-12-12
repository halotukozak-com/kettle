package kettle.consumer.cmpbound

import kettle.sample.*

object Consumer {
  def run: String = greater(IntColumn())(5)
}
