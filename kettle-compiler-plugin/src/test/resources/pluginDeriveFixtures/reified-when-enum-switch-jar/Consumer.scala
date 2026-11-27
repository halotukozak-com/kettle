package kettle.consumer.enumswitch

import kettle.sample.{Color, kotlinDirect, painter, shade}

object Consumer {
  def run: String = List(
    shade[String]("x", Color.RED),
    shade[String]("x", Color.GREEN),
    shade[String]("x", Color.BLUE),
    shade[String](Integer.valueOf(1), Color.RED),
    painter[String]().paint("x", Color.RED),
    painter[String]().paint("x", Color.BLUE),
    painter[String]().paint(Integer.valueOf(1), Color.GREEN)
  ).mkString(",") + "|" + kotlinDirect()
}
