package kettle.consumer.flowdebounce

import kettle.sample.{Flow, debounce}
import kotlin.time.{DurationUnit, toDuration}

object DebounceUse:
  def run: String =
    val flow = new Flow[Int]("flow")
    val timeout = 250L.toDuration(DurationUnit.MILLISECONDS)
    List(
      flow.debounce(100L),
      flow.debounce(timeout),
      flow.debounce((_: Int) => 5L),
      flow.debounce((_: Int) => timeout),
    ).mkString("|")
