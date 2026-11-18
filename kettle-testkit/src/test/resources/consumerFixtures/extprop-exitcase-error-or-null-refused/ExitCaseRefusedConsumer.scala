package kettle.consumer.extprop

import arrow.fx.coroutines.*

object ExitCaseRefusedConsumer {
  def run(): String = {
    val completed: ExitCase = ExitCase.Completed
    String.valueOf(completed.errorOrNull)
  }
}
