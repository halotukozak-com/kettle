package kettle.consumer.callableref
import kettle.sample.applyFn

object ApplyFnConsumer:
  def run: Int = applyFn(5, x => x * x)
