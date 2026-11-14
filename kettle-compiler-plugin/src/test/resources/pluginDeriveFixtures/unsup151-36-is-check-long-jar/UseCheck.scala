package kettle.consumer

import kettle.sample.isA

object UseCheck {
  def run: String = isA[Long](java.lang.Long.valueOf(5L)).toString + "-" + isA[Long](Integer.valueOf(5)).toString + "-" + isA[Long]("s").toString
}
