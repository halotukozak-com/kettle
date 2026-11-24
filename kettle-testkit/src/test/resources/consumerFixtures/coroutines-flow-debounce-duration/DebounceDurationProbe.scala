package kettle.consumer.coroutines

import kotlin.time.{Duration, DurationUnit, toDuration}
import kotlinx.coroutines.flow.{debounce, debounceDuration, flowOf}

object DebounceDurationProbe:
  def run: String =
    val flow = flowOf(1)
    val timeout: Duration = 250L.toDuration(DurationUnit.MILLISECONDS)
    List(
      debounce(flow)(100L),
      debounce(flow)(timeout),
      debounce(flow)((_: Int) => 5L),
      debounceDuration(flow)((_: Int) => timeout),
    ).map(_ != null).mkString("|")
