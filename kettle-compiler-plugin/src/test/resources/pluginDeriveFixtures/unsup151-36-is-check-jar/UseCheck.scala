package kettle.consumer

import kettle.sample.isA

object UseCheck {
  def run: String = isA[String]("s").toString + "-" + isA[String](Integer.valueOf(1)).toString
}
