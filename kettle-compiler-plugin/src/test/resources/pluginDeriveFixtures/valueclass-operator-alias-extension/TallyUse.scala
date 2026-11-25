package kettle.consumer.tallyalias

import kettle.sample.{+, plus, size, tallyOf}

object TallyUse:
  def run: String =
    val symbolic = size(tallyOf(1, 2) + tallyOf(3))()
    val plain = size(plus(tallyOf(1, 2))(tallyOf(3, 4)))()
    s"$symbolic|$plain"
