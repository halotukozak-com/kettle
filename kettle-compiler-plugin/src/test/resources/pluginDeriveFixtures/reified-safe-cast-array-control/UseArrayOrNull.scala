package kettle.consumer

import kettle.sample.arrayOrNull

object UseArrayOrNull {
  def run: String = String.valueOf(arrayOrNull[String]("a"))
}
