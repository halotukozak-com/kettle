package kettle.consumer.reifiedlambdaobjectarray

import kettle.sample.{items, kindOf}

object Consumer {
  def run: String = List(items("a"), items(1), kindOf(2L)).mkString("|")
}
