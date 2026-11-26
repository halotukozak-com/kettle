package kettle.consumer.whenchain

import kettle.sample.sizeOf

object Consumer {
  def run: String = List(
    sizeOf[String]("x", -1),
    sizeOf[String]("x", 0),
    sizeOf[String]("x", 5),
    sizeOf[String]("x", 50),
    sizeOf[String](Integer.valueOf(1), 5)
  ).mkString(",")
}
