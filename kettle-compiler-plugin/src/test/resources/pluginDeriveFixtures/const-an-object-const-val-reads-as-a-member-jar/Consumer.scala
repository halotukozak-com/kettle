package kettle.consumer.const2

import kettle.const2.*

object Consumer {
  def run: String = s"${Config.LIMIT}|${Config.LABEL}|${Config.WIDE}"
}
