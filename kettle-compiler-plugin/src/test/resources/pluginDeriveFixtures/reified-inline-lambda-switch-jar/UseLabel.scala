package kettle.consumer

import kettle.sample.{kotlinDirect, label}

object UseLabel {
  def run: String =
    List(label[String]("x", 1), label[String]("x", 3), label[String]("x", 9), label[Int]("x", 2)).mkString(",") +
      "|" + kotlinDirect()
}
