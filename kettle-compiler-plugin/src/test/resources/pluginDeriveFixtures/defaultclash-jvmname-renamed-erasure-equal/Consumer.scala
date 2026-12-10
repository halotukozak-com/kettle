package kettle.consumer.defaultclashrenamed

import kettle.sample.{Box, pick}

object Consumer {
  def run: String =
    List(pick(new Box[Int](1)), pick(new Box[String]("ab")), pick(new Box[String]("ab"), 3)).mkString("|")
}
