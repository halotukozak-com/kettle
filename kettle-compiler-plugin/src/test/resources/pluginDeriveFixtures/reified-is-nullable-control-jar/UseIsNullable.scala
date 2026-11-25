package kettle.consumer

import kettle.sample.isNullable

object UseIsNullable {
  def run: String = isNullable[String](null).toString
}
