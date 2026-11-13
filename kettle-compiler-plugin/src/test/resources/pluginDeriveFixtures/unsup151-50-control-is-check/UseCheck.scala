package kettle.consumer

import kettle.sample.isA

object UseCheck {
  def run: Boolean = isA[String]("s")
}
