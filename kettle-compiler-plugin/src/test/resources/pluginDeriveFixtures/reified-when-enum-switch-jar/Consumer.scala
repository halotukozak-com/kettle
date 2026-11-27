package kettle.consumer.enumswitch

import kettle.sample.{Color, shade}

object Consumer {
  def run: String = List(
    shade[String]("x", Color.RED),
    shade[String]("x", Color.GREEN),
    shade[String]("x", Color.BLUE),
    shade[String](Integer.valueOf(1), Color.RED)
  ).mkString(",")
}
