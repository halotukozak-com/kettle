package kettle.consumer

import kettle.sample.label

object UseLabel {
  def run: String = label[String]("x", 2)
}
