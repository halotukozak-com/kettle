package kettle.consumer.reifiedvarargstring

import kettle.sample.{kindOf, refEq}

object Consumer {
  def run: String = List(refEq("a", "x", "y"), refEq(1), kindOf(2L)).mkString("|")
}
