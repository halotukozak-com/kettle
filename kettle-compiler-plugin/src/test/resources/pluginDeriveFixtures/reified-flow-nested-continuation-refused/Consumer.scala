package kettle.consumer.flows

import kettle.sample.flows.Source
import kettle.sample.flows.filterIsInstance

object Consumer {
  def run(source: Source[Object]): Source[String] = filterIsInstance[String](source)()
}
