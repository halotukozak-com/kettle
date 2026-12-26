package kettle.consumer.platform

import kettle.sample.platform.{castTo, expectedFailure, expectedText}

object Consumer {
  def run: String = {
    val failure =
      try {
        castTo[String](Integer.valueOf(7))
        "no failure"
      } catch {
        case _: ClassCastException => "ClassCastException"
      }
    List(castTo[String]("kettle") == expectedText(), failure == expectedFailure(), failure).mkString("|")
  }
}
