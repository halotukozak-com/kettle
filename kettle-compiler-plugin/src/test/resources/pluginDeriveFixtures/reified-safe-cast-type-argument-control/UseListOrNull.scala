package kettle.consumer

import kettle.sample.listOrNull

object UseListOrNull {
  def run: String = String.valueOf(listOrNull[String]("a"))
}
