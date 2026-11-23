package kettle.consumer.coroutines

import kotlin.time.{Duration, DurationUnit, toDuration}
import kotlinx.coroutines.flow.{debounce, flowOf}

object DebounceDurationProbe:
  def run: String =
    val flow = flowOf(1)
    val timeout: Duration = 250L.toDuration(DurationUnit.MILLISECONDS)
    List(debounce(flow)(100L), debounce(flow)(timeout)).map(_ != null).mkString("|")
