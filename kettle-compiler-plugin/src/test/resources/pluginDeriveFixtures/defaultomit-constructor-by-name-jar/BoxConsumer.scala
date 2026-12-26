package kettle.consumer.boxes

import kettle.sample.*

object BoxConsumer:
  def run: String =
    List(
      new Box(label = "L").show(),
      new Box(7, label = "M").show(),
      new Box(second = 5, label = "N").show(),
      new Box(first = 3, label = "O").show(),
      new Box(3, 4, "P").show(),
      new Pair2(tag = "t").text,
      new Pair2(9, tag = "u").text,
      new Pair2(right = 8, tag = "v").text,
    ).mkString("\n")
