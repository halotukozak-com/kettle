package kettle.consumer.boxes

import kettle.sample.boxes.{Box, countIfHolds, holds, kotlinDirect}

object UseHolds {
  def run: String = {
    val fromScala = List(
      String.valueOf(holds[String](new Box("x", 0))),
      String.valueOf(holds[Integer](new Box("x", 0))),
      String.valueOf(countIfHolds[String](new Box("x", 4))),
      String.valueOf(countIfHolds[Integer](new Box("x", 4)))
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
