package kettle.consumer.nullable

import kettle.sample.findEven

object NullableReturnConsumer {
  def run: String = {
    val odd = findEven(3)
    val even = findEven(4)
    (if odd == null then "null" else odd.toString) + "," + (if even == null then "null" else even.toString)
  }
}
