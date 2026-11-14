package kettle.consumer

import kettle.sample.viaIsInstance

object UseDeleg {
  def run: String = viaIsInstance[String]("s").toString + "-" + viaIsInstance[String](Integer.valueOf(1)).toString
}
