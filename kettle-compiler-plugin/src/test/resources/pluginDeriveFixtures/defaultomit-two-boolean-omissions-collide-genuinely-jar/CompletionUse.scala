package kettle.consumer.completion

import kettle.sample.*

object CompletionUse:
  def run: String =
    val seen = StringBuilder()
    invokeOnCompletion(true, false, s => seen.append(s).append(';'))
    invokeOnCompletion(true, s => seen.append(s).append(';'))
    seen.toString
