package kettle.consumer.tallyplus

import kettle.sample.{Tally, plus, size, tallyOf}

object TallyUse:
  def run: Int = size(plus(tallyOf(1, 2))(tallyOf(3)))()
