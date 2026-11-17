package kettle.consumer.reifieddefaults

import kettle.sample.describe
import kettle.sample.isA

object Consumer {
  def run: String = List(
    isA[String]("x"),
    isA[String](Integer.valueOf(1)),
    isA[String](Integer.valueOf(1), true),
    isA[Int](Integer.valueOf(5), fallback = false)
  ).mkString(",") + "|" + List(
    describe[String]("x"),
    describe[String](Integer.valueOf(1), "got"),
    describe[String]("x", "got", "?"),
    describe[String](Integer.valueOf(1), suffix = "?")
  ).mkString(",")
}
