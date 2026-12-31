package kettle.consumer.continuationparam

import kettle.sample.continuationparam.matches

object Consumer {
  def run: String = List(matches[String](null, "s"), matches[String](null, Int.box(1))).mkString(",")
}
