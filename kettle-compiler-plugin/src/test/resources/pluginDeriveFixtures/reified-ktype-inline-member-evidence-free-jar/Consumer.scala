package kettle.consumer.ktypeinline

import kettle.sample.{Format, kotlinDirect}

object Consumer {
  def run: String = {
    val format = new Format()
    format.encode("plain", Integer.valueOf(1)) + "#" + kotlinDirect()
  }
}
