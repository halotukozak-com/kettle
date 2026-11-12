package kettle.consumer.pick

import kettle.sample.{Box, pick}

object PickUse:
  def run: String =
    List(pick(new Box[String]("a")), pick(new Box[Int](1))).mkString("|")
