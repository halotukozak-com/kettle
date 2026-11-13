package kettle.consumer

import kettle.sample.isA

object UseCheck {
  def run: String = isA[String]("s", classOf[String]).toString + "-" + isA[String](Integer.valueOf(1), classOf[String]).toString
}
