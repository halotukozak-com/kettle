package kettle.consumer.flows

import kettle.sample.flows.{collectAll, filterIsInstance, kotlinDirect, mixedSource}

object Consumer {
  def run: String = collectAll(filterIsInstance(mixedSource())[String]()) + "|" + kotlinDirect()
}
