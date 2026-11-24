package kettle.consumer.const1

import kettle.const1.*

object Consumer {
  def run: String = s"$MAX|$NAME|$BIG|$FLAG|${MAX * 2}"
}
