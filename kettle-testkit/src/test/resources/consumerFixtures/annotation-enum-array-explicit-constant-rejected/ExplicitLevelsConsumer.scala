package kettle.consumer

import kettle.annot.{Level, Levels}

@Levels(levels = Array(Level.HIGH))
class WithHigh

object ExplicitLevelsConsumer {
  def run(): String = "unreachable"
}
