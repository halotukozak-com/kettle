package kettle.consumer.whenchain

import kettle.sample.kindOf
import kettle.sample.sizeOf

object Consumer {
  def run: String = List(
    sizeOf[String]("x", -1),
    sizeOf[String]("x", 0),
    sizeOf[String]("x", 5),
    sizeOf[String]("x", 50),
    sizeOf[String](Integer.valueOf(1), 5),
    kindOf[String]("x", "s"),
    kindOf[String]("x", Integer.valueOf(1)),
    kindOf[String]("x", java.lang.Long.valueOf(1L)),
    kindOf[String]("x", Double.box(1.0)),
    kindOf[String](Integer.valueOf(1), "s")
  ).mkString(",")
}
