package kettle.consumer.extprop

import kettle.sample.*

object Consumer {
  def run: String = {
    val missing: String | Null = null
    s"${missing.lengthOrMinusOne},${"hello".lengthOrMinusOne}"
  }
}
