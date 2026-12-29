package kettle.consumer.boxes

import kettle.sample.boxes.{Box, holds}

object UseHolds {
  def run: String = s"${holds[String](new Box("x"))},${holds[String](new Box(Integer.valueOf(1)))},${holds[Integer](new Box(Integer.valueOf(1)))}"
}
