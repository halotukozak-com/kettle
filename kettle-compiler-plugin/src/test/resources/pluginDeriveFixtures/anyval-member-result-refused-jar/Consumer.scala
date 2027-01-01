package kettle.consumer.anyvalresultrefused

import kettle.anyvalresultrefused.*

object Consumer:
  def run(): String =
    val m = Meters(2.5)
    s"${m.outcome}"
