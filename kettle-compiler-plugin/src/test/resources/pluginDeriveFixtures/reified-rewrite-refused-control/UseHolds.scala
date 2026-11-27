package kettle.consumer.boxes

import kettle.sample.boxes.{Box, holds}

object UseHolds {
  def run: Boolean = holds[String](new Box("x"))
}
