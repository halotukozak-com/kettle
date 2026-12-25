package kettle.consumer.reifiedlambdaobjectarray

import kettle.sample.{items, kindOf}

object Consumer {
  def run: String = List(items("a", n => s"n$n").invoke(), items(1, n => s"n$n").invoke(), kindOf(2L)).mkString("|")
}
