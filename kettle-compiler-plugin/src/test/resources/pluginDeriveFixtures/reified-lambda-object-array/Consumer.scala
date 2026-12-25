package kettle.consumer.reifiedlambdaobjectarray

import kettle.sample.{items, kindOf}

object Consumer {
  def run: String = List(items("a")(n => s"n$n")(), items(1)(n => s"n$n")(), kindOf(2L)).mkString("|")
}
