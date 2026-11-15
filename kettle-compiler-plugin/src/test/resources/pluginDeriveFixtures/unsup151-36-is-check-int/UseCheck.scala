package kettle.consumer

import kettle.sample.isA

object UseCheck {
  def run: String = isA[Int](Integer.valueOf(5)).toString + "-" + isA[Int](java.lang.Long.valueOf(5L)).toString + "-" + isA[Int]("s").toString
}
