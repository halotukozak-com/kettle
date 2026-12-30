package kettle.consumer.flows

import kettle.sample.flows.{collectAll, combineTransformAll, joiner, kotlinDirect, letters}

object Consumer {
  def run: String = collectAll(combineTransformAll[String, String](letters(), joiner())) + "|" + kotlinDirect()
}
