package kettle.consumer.multifile

import kettle.sample.greet
import kettle.sample.isA

object Consumer {
  def run: String = greet(isA[String]("x").toString)
}
