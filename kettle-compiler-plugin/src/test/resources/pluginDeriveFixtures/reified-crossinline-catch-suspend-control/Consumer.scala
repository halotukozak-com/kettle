package kettle.consumer.crossinlinecatchsuspend

import kettle.sample.suspendcatch.catchOnly

object Consumer {
  def run: String = catchOnly.toString
}
