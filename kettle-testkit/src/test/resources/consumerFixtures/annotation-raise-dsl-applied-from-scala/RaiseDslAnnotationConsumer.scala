package kettle.consumer.arrow

import arrow.core.raise.{DelicateRaiseApi, RaiseDSL}

@RaiseDSL
class RaiseMarked

@DelicateRaiseApi
class DelicateMarked

object RaiseDslAnnotationConsumer {
  def run(): String =
    classOf[RaiseMarked].isAnnotationPresent(classOf[RaiseDSL]).toString + "|" + (new DelicateMarked).getClass.getSimpleName
}
