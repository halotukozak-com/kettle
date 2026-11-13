package kettle.consumer

import kettle.sample.viaIsInstance

object UseDeleg {
  def run: Boolean = viaIsInstance[String]("s")
}
