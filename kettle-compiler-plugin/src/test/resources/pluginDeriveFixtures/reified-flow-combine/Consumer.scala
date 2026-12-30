package kettle.consumer.flows

import kettle.sample.flows.{collectAll, combineAll, joiner, kotlinDirect, letters}

object Consumer {
  def run: String = collectAll(combineAll[String, String](letters(), joiner())) + "|" + kotlinDirect()
}
