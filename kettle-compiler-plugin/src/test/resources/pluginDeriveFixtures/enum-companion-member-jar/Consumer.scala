package kettle.consumer.enumcompanion

import kettle.sample.Op

object Consumer {
  def run(): String = Op.parse("+").toString + "|" + Op.parse("-").toString
}
