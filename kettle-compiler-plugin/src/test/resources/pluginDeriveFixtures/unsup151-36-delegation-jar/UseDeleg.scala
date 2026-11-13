package kettle.consumer

import kettle.sample.viaIsInstance

object UseDeleg {
  def run: String = viaIsInstance[String]("s", classOf[String]).toString + "-" + viaIsInstance[String](Integer.valueOf(1), classOf[String]).toString
}
